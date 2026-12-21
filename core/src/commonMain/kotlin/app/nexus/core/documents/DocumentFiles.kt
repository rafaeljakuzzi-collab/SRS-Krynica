package app.nexus.core.documents

import app.nexus.core.ProblemException

/** Reads and stores document files. Each platform that can import has its own implementation. */
internal interface DocumentFiles {
    /** Throws [ProblemException] when the file cannot be imported. */
    fun read(path: String): LoadedDocument

    /** Returns the location of the copy, relative to the app's folder. */
    fun store(documentId: String, document: LoadedDocument): String
    fun absolutePath(storagePath: String): String
    fun delete(storagePath: String)
}

internal class LoadedDocument(
    val fileName: String,
    val mediaType: String,
    val bytes: ByteArray,
    val sha256: String,
    val content: DocumentContent,
)

internal data class DocumentContent(
    val title: String?,
    val author: String?,
    val pageCount: Int?,
    val sections: List<Section>,
) {
    /** [pageNumber] is null for formats without fixed pages. */
    data class Section(val pageNumber: Int?, val text: String)
}
