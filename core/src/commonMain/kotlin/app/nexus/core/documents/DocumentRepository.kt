package app.nexus.core.documents

data class DocumentSummary(
    val id: String,
    val topicId: String?,
    val title: String,
    val fileName: String,
    val mediaType: String,
    val sizeBytes: Long?,
    val author: String?,
    val pageCount: Long?,
)

/** A piece of a document's text. The [id] is what flashcards and questions refer to as their source. */
data class DocumentPart(val id: String, val position: Long, val pageNumber: Long?, val text: String)

data class DocumentSearchHit(
    val documentId: String,
    val documentTitle: String,
    val position: Long,
    val pageNumber: Long?,
    val excerpt: String,
)

sealed interface ImportResult {
    /** [hasText] is false for scans, which would need OCR. */
    data class Imported(val title: String, val hasText: Boolean) : ImportResult
    data class AlreadyImported(val title: String) : ImportResult
    data class Failed(val cause: Throwable) : ImportResult
}

/** Imported files. Changing a document that does not exist throws [NoSuchElementException]. */
interface DocumentRepository {
    /** False where importing is not built yet. */
    val canImport: Boolean

    /** Newest first. */
    suspend fun documents(): List<DocumentSummary>

    /** Copies the file into the app's folder and stores its text. Nothing is stored when it fails. */
    suspend fun import(path: String): ImportResult

    suspend fun parts(documentId: String): List<DocumentPart>

    /** Finds parts that contain every word of [text]. A word also matches the beginning of a longer one. */
    suspend fun search(text: String): List<DocumentSearchHit>

    /** Where the app's copy of the file is. */
    suspend fun filePath(id: String): String
    suspend fun rename(id: String, title: String)
    suspend fun move(id: String, topicId: String?)

    /** Also deletes the app's copy of the file. */
    suspend fun delete(id: String)
}
