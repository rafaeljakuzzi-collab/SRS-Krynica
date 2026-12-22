package app.nexus.core.knowledge

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import kotlin.time.Instant

data class SubjectOutline(val id: String, val name: String, val topics: List<TopicOutline>)

/** [depth] is 0 for a topic directly under its subject. */
data class TopicOutline(val id: String, val name: String, val depth: Int)

data class NoteSummary(
    val id: String,
    val topicId: String?,
    val title: String,
    val preview: String,
    val tags: List<String>,
    val updatedAt: Instant,
)

data class Note(val id: String, val topicId: String?, val title: String, val body: String, val tags: List<String>)

data class TagUsage(val id: String, val name: String, val noteCount: Long)

sealed interface NoteFilter {
    data object All : NoteFilter
    data object Unfiled : NoteFilter
    data class InSubject(val subjectId: String) : NoteFilter
    data class InTopic(val topicId: String) : NoteFilter
    data class WithTag(val tagId: String) : NoteFilter
}

class TagNameTakenException(name: String) : ProblemException(Problem.TAG_NAME_TAKEN, name)

/**
 * Subjects, topics, notes and tags. Names must not be blank.
 * Changing an item that does not exist throws [NoSuchElementException].
 */
interface KnowledgeRepository {
    /** Subjects by name. Each lists its topics in display order, subtopics directly after their parent. */
    suspend fun outline(): List<SubjectOutline>

    suspend fun createSubject(name: String): String
    suspend fun renameSubject(id: String, name: String)

    /** Also deletes the topics of the subject. Their notes, documents, flashcards and lessons are kept without a topic. */
    suspend fun deleteSubject(id: String)

    suspend fun createTopic(subjectId: String, parentTopicId: String?, name: String): String
    suspend fun renameTopic(id: String, name: String)

    /** Also deletes the subtopics. The notes, documents, flashcards and lessons are kept without a topic. */
    suspend fun deleteTopic(id: String)

    /** Most recently changed first. */
    suspend fun notes(filter: NoteFilter): List<NoteSummary>
    suspend fun note(id: String): Note?
    suspend fun createNote(topicId: String?): Note
    suspend fun updateNote(id: String, title: String, body: String)
    suspend fun moveNote(id: String, topicId: String?)
    suspend fun deleteNote(id: String)

    /** Replaces the tags of the note. A name that differs from an existing tag only in case uses that tag. */
    suspend fun setNoteTags(noteId: String, names: List<String>)

    suspend fun tags(): List<TagUsage>

    /** Throws [TagNameTakenException] when another tag has this name. */
    suspend fun renameTag(id: String, name: String)
    suspend fun deleteTag(id: String)
}
