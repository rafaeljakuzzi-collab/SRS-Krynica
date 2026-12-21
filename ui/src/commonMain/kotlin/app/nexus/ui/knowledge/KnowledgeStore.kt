package app.nexus.ui.knowledge

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.Note
import app.nexus.core.knowledge.NoteFilter
import app.nexus.core.knowledge.NoteSummary
import app.nexus.core.knowledge.SubjectOutline
import app.nexus.core.knowledge.TagUsage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val AUTOSAVE_DELAY_MS = 400L

/**
 * State of the Knowledge base screen. It outlives the screen, so that leaving the section keeps the open note.
 * [scope] must run on a single thread, normally the UI thread. Actions run one after another.
 */
class KnowledgeStore(private val repository: KnowledgeRepository, private val scope: CoroutineScope) {
    var outline by mutableStateOf<List<SubjectOutline>>(emptyList())
        private set
    var tags by mutableStateOf<List<TagUsage>>(emptyList())
        private set
    var notes by mutableStateOf<List<NoteSummary>>(emptyList())
        private set
    var filter by mutableStateOf<NoteFilter>(NoteFilter.All)
        private set

    /** The note in the editor, including text that is not saved yet. */
    var openNote by mutableStateOf<Note?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private val actions = Mutex()
    private var savedText: Pair<String, String>? = null
    private var autosave: Job? = null

    init {
        refresh()
    }

    fun refresh(): Job = launchAction {}

    fun select(newFilter: NoteFilter): Job = launchAction { filter = newFilter }

    fun createSubject(name: String): Job = launchAction { repository.createSubject(name) }
    fun renameSubject(id: String, name: String): Job = launchAction { repository.renameSubject(id, name) }
    fun deleteSubject(id: String): Job = launchAction { repository.deleteSubject(id) }

    fun createTopic(subjectId: String, parentTopicId: String?, name: String): Job =
        launchAction { repository.createTopic(subjectId, parentTopicId, name) }
    fun renameTopic(id: String, name: String): Job = launchAction { repository.renameTopic(id, name) }
    fun deleteTopic(id: String): Job = launchAction { repository.deleteTopic(id) }

    fun renameTag(id: String, name: String): Job = launchAction { repository.renameTag(id, name) }
    fun deleteTag(id: String): Job = launchAction { repository.deleteTag(id) }

    fun createNote(): Job = launchAction {
        // Saved first, so that a failure does not leave an extra empty note behind.
        saveOpenNote()
        val note = repository.createNote((filter as? NoteFilter.InTopic)?.topicId)
        if (filter is NoteFilter.InSubject || filter is NoteFilter.WithTag) filter = NoteFilter.Unfiled
        replaceOpenNote(note)
    }

    fun openNote(id: String): Job = launchAction { replaceOpenNote(repository.note(id)) }

    fun closeNote(): Job = launchAction { replaceOpenNote(null) }

    fun deleteNote(id: String): Job = launchAction { repository.deleteNote(id) }

    fun moveOpenNote(topicId: String?): Job = launchAction { openNote?.let { repository.moveNote(it.id, topicId) } }

    fun setNoteTags(names: List<String>): Job = launchAction { openNote?.let { repository.setNoteTags(it.id, names) } }

    fun editNote(title: String, body: String) {
        openNote = openNote?.copy(title = title, body = body) ?: return
        autosave?.cancel()
        autosave = scope.launch {
            delay(AUTOSAVE_DELAY_MS)
            launchAction { saveOpenNote() }
        }
    }

    /** Saves pending text now. Returns false, and sets [error], when that fails. */
    suspend fun flush(): Boolean = actions.withLock { reportingErrors { saveOpenNote() } }

    fun dismissError() {
        error = null
    }

    private fun launchAction(action: suspend () -> Unit): Job = scope.launch {
        actions.withLock {
            reportingErrors(action)
            reportingErrors { reload() }
        }
    }

    private suspend fun reportingErrors(action: suspend () -> Unit): Boolean = try {
        action()
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        error = failure.message ?: failure.toString()
        false
    }

    /** Nothing can be typed between the last save and the switch, because neither suspends. */
    private suspend fun replaceOpenNote(note: Note?) {
        saveOpenNote()
        openNote = note
        savedText = note?.text
    }

    /** Repeats until no text is pending, because the user can keep typing during a save. */
    private suspend fun saveOpenNote() {
        while (true) {
            val note = openNote ?: return
            if (note.text == savedText) return
            repository.updateNote(note.id, note.title, note.body)
            savedText = note.text
        }
    }

    private suspend fun reload() {
        outline = repository.outline()
        tags = repository.tags()
        if (!filterTargetExists()) filter = NoteFilter.All
        notes = repository.notes(filter)
        val openId = openNote?.id ?: return
        val stored = repository.note(openId)
        openNote = stored?.let { openNote?.copy(topicId = it.topicId, tags = it.tags) }
    }

    private fun filterTargetExists(): Boolean = when (val current = filter) {
        NoteFilter.All, NoteFilter.Unfiled -> true
        is NoteFilter.InSubject -> outline.any { it.id == current.subjectId }
        is NoteFilter.InTopic -> outline.any { subject -> subject.topics.any { it.id == current.topicId } }
        is NoteFilter.WithTag -> tags.any { it.id == current.tagId }
    }
}

private val Note.text: Pair<String, String> get() = title to body
