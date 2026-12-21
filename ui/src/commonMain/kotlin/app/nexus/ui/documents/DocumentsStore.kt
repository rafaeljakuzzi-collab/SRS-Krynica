package app.nexus.ui.documents

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.documents.DocumentPart
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.documents.DocumentSearchHit
import app.nexus.core.documents.DocumentSummary
import app.nexus.core.documents.ImportResult
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.SubjectOutline
import app.nexus.ui.components.ActionQueue
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SEARCH_DELAY_MS = 250L

/** [startPosition] is the part to scroll to. */
data class OpenDocument(val summary: DocumentSummary, val parts: List<DocumentPart>, val startPosition: Long)

/** State of the Documents screen. [scope] must run on a single thread, normally the UI thread. */
class DocumentsStore(
    private val repository: DocumentRepository,
    private val knowledge: KnowledgeRepository,
    private val scope: CoroutineScope,
) {
    var documents by mutableStateOf<List<DocumentSummary>>(emptyList())
        private set
    var outline by mutableStateOf<List<SubjectOutline>>(emptyList())
        private set
    var openDocument by mutableStateOf<OpenDocument?>(null)
        private set
    var query by mutableStateOf("")
        private set

    /** Null while there is no search. */
    var hits by mutableStateOf<List<DocumentSearchHit>?>(null)
        private set
    var importing by mutableStateOf(false)
        private set

    /** What the last import did, one line for each thing to tell. */
    var importReport by mutableStateOf<List<String>>(emptyList())
        private set
    val error: String? get() = actions.error
    val canImport: Boolean get() = repository.canImport

    private val actions = ActionQueue(scope, ::reload)
    private var pendingSearch: Job? = null

    init {
        refresh()
    }

    fun refresh(): Job = actions.launch {}

    fun import(paths: List<String>): Job = actions.launch {
        if (paths.isEmpty()) return@launch
        importing = true
        importReport = emptyList()
        try {
            importReport = describe(paths.map { fileName(it) to importOne(it) })
        } finally {
            importing = false
        }
    }

    fun search(text: String) {
        query = text
        pendingSearch?.cancel()
        pendingSearch = scope.launch {
            delay(SEARCH_DELAY_MS)
            refresh()
        }
    }

    fun open(id: String, position: Long = 0): Job = actions.launch {
        val summary = repository.documents().find { it.id == id } ?: return@launch
        openDocument = OpenDocument(summary, repository.parts(id), position)
    }

    fun close() {
        openDocument = null
    }

    fun openOriginal(id: String, openFile: (path: String) -> Unit): Job =
        actions.launch { openFile(repository.filePath(id)) }

    fun rename(id: String, title: String): Job = actions.launch { repository.rename(id, title) }
    fun move(id: String, topicId: String?): Job = actions.launch { repository.move(id, topicId) }
    fun delete(id: String): Job = actions.launch { repository.delete(id) }

    fun dismissImportReport() {
        importReport = emptyList()
    }

    fun dismissError() = actions.dismissError()

    private suspend fun importOne(path: String): ImportResult = try {
        repository.import(path)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        ImportResult.Failed(failure.message ?: failure.toString())
    }

    private suspend fun reload() {
        documents = repository.documents()
        outline = knowledge.outline()
        hits = if (query.isBlank()) null else repository.search(query)
        openDocument = openDocument?.let { open ->
            documents.find { it.id == open.summary.id }?.let { open.copy(summary = it) }
        }
    }
}

private fun fileName(path: String): String = path.substringAfterLast('\\').substringAfterLast('/')

private fun describe(results: List<Pair<String, ImportResult>>): List<String> {
    val count = results.count { it.second is ImportResult.Imported }
    val total = if (count == 1) "Imported 1 document." else "Imported $count documents."
    return listOf(total) + results.mapNotNull { (name, result) ->
        when (result) {
            is ImportResult.Imported ->
                if (result.hasText) null else "$name has no text to search. If it is a scan, it needs OCR, which NEXUS cannot do yet."
            is ImportResult.AlreadyImported -> "$name was already imported as “${result.title}”."
            is ImportResult.Failed -> "$name was not imported. ${result.reason}"
        }
    }
}
