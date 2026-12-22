package app.nexus.core.knowledge

import app.cash.sqldelight.db.QueryResult
import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.database.LiveTopics
import app.nexus.core.database.NexusDatabase
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@OptIn(ExperimentalUuidApi::class)
internal class SqlKnowledgeRepository(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
) : KnowledgeRepository {
    private val queries = database.knowledgeQueries

    override suspend fun outline(): List<SubjectOutline> = read {
        val topicsBySubject = queries.liveTopics().executeAsList().groupBy { it.subject_id }
        queries.liveSubjects().executeAsList()
            .map { SubjectOutline(it.id, it.name, topicsBySubject[it.id].orEmpty().inDisplayOrder()) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    override suspend fun createSubject(name: String): String = write { now ->
        newId().also { queries.insertSubject(it, validName(name), now) }
    }

    override suspend fun renameSubject(id: String, name: String) = write { now ->
        queries.renameSubject(validName(name), now, id).requireChanged(id)
    }

    override suspend fun deleteSubject(id: String) = write { now ->
        queries.deleteSubject(now, id).requireChanged(id)
        queries.liveTopics().executeAsList().filter { it.subject_id == id }.forEach { removeTopic(it.id, now) }
    }

    override suspend fun createTopic(subjectId: String, parentTopicId: String?, name: String): String = write { now ->
        newId().also { queries.insertTopic(it, subjectId, parentTopicId, validName(name), now) }
    }

    override suspend fun renameTopic(id: String, name: String) = write { now ->
        queries.renameTopic(validName(name), now, id).requireChanged(id)
    }

    override suspend fun deleteTopic(id: String) = write { now ->
        val childrenByParent = queries.liveTopics().executeAsList().groupBy { it.parent_topic_id }
        fun removeWithSubtopics(topicId: String) {
            childrenByParent[topicId].orEmpty().forEach { removeWithSubtopics(it.id) }
            removeTopic(topicId, now)
        }
        removeWithSubtopics(id)
    }

    override suspend fun notes(filter: NoteFilter): List<NoteSummary> = read {
        val noteTags = queries.liveNoteTags().executeAsList().groupBy { it.note_id }
        val subjectTopicIds = (filter as? NoteFilter.InSubject)?.let { subject ->
            queries.liveTopics().executeAsList().filter { it.subject_id == subject.subjectId }.map { it.id }.toSet()
        }.orEmpty()
        queries.liveNotes().executeAsList()
            .filter { note ->
                when (filter) {
                    NoteFilter.All -> true
                    NoteFilter.Unfiled -> note.topic_id == null
                    is NoteFilter.InSubject -> note.topic_id in subjectTopicIds
                    is NoteFilter.InTopic -> note.topic_id == filter.topicId
                    is NoteFilter.WithTag -> noteTags[note.id].orEmpty().any { it.tag_id == filter.tagId }
                }
            }
            .map { note ->
                NoteSummary(
                    id = note.id,
                    topicId = note.topic_id,
                    title = note.title,
                    preview = note.preview,
                    tags = noteTags[note.id].orEmpty().map { it.name }.sortedIgnoringCase(),
                    updatedAt = Instant.fromEpochMilliseconds(note.updated_at),
                )
            }
    }

    override suspend fun note(id: String): Note? = read {
        queries.liveNote(id).executeAsOneOrNull()?.let { note ->
            Note(note.id, note.topic_id, note.title, note.body, tagsOf(id).map { it.name }.sortedIgnoringCase())
        }
    }

    override suspend fun createNote(topicId: String?): Note = write { now ->
        val id = newId()
        queries.insertNote(id, topicId, now)
        Note(id, topicId, title = "", body = "", tags = emptyList())
    }

    override suspend fun updateNote(id: String, title: String, body: String) = write { now ->
        queries.updateNote(title, body, now, id).requireChanged(id)
    }

    override suspend fun moveNote(id: String, topicId: String?) = write { now ->
        queries.moveNote(topicId, now, id).requireChanged(id)
    }

    override suspend fun deleteNote(id: String) = write { now ->
        queries.deleteNote(now, id).requireChanged(id)
    }

    override suspend fun setNoteTags(noteId: String, names: List<String>) = write { now ->
        val wantedNames = names.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        val existingTags = queries.liveTags().executeAsList()
        val wantedIds = wantedNames.map { name ->
            existingTags.find { it.name.equals(name, ignoreCase = true) }?.id
                ?: newId().also { queries.insertTag(it, name, now) }
        }.toSet()
        val currentIds = tagsOf(noteId).map { it.tag_id }.toSet()

        (currentIds - wantedIds).forEach { queries.deleteNoteTag(now, noteId, it) }
        (wantedIds - currentIds).forEach { tagId ->
            // A tag that the note had before still has its row, marked as deleted.
            val restored = queries.restoreNoteTag(now, noteId, tagId).value
            if (restored == 0L) queries.insertNoteTag(noteId, tagId, now)
        }
    }

    override suspend fun tags(): List<TagUsage> = read {
        queries.liveTags().executeAsList()
            .map { TagUsage(it.id, it.name, it.note_count) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    override suspend fun renameTag(id: String, name: String) = write { now ->
        val newName = validName(name)
        if (queries.liveTags().executeAsList().any { it.id != id && it.name.equals(newName, ignoreCase = true) }) {
            throw TagNameTakenException(newName)
        }
        queries.renameTag(newName, now, id).requireChanged(id)
    }

    override suspend fun deleteTag(id: String) = write { now ->
        queries.deleteTag(now, id).requireChanged(id)
    }

    private fun removeTopic(id: String, now: Long) {
        queries.unfileNotesOfTopic(now, id)
        database.documentsQueries.unfileDocumentsOfTopic(now, id)
        database.flashcardsQueries.unfileCardsOfTopic(now, id)
        database.lessonsQueries.unfileLessonsOfTopic(now, id)
        queries.deleteTopic(now, id).requireChanged(id)
    }

    private fun tagsOf(noteId: String) = queries.liveNoteTags().executeAsList().filter { it.note_id == noteId }

    private suspend fun <T> read(block: () -> T): T =
        withContext(ioDispatcher) { database.transactionWithResult { block() } }

    private suspend fun <T> write(block: (now: Long) -> T): T =
        withContext(ioDispatcher) { database.transactionWithResult { block(clock.now().toEpochMilliseconds()) } }

    private fun newId(): String = Uuid.random().toString()

    private fun validName(name: String): String =
        name.trim().ifEmpty { throw ProblemException(Problem.NAME_MISSING) }

    private fun QueryResult<Long>.requireChanged(id: String) {
        if (value == 0L) throw NoSuchElementException("Item $id no longer exists.")
    }
}

private fun List<LiveTopics>.inDisplayOrder(): List<TopicOutline> {
    val childrenByParent = groupBy { it.parent_topic_id }
    fun below(parentId: String?, depth: Int): List<TopicOutline> =
        childrenByParent[parentId].orEmpty()
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            .flatMap { listOf(TopicOutline(it.id, it.name, depth)) + below(it.id, depth + 1) }
    return below(parentId = null, depth = 0)
}

private fun List<String>.sortedIgnoringCase() = sortedWith(String.CASE_INSENSITIVE_ORDER)
