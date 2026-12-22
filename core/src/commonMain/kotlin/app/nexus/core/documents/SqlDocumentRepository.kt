package app.nexus.core.documents

import app.cash.sqldelight.db.QueryResult
import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.database.NexusDatabase
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private const val MAX_PART_LENGTH = 2_000
private const val MAX_SEARCH_HITS = 100L

@OptIn(ExperimentalUuidApi::class)
internal class SqlDocumentRepository(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
    private val files: DocumentFiles?,
) : DocumentRepository {
    private val queries = database.documentsQueries

    override val canImport: Boolean get() = files != null

    override suspend fun documents(): List<DocumentSummary> = withContext(ioDispatcher) {
        queries.liveDocuments().executeAsList().map {
            DocumentSummary(
                id = it.id,
                topicId = it.topic_id,
                title = it.title,
                fileName = it.file_name,
                mediaType = it.media_type,
                sizeBytes = it.size_bytes,
                author = it.author,
                pageCount = it.page_count,
            )
        }
    }

    override suspend fun import(path: String): ImportResult = withContext(ioDispatcher) {
        val document = try {
            requireFiles().read(path)
        } catch (failure: ProblemException) {
            return@withContext ImportResult.Failed(failure)
        }
        queries.liveDocumentByHash(document.sha256).executeAsOneOrNull()
            ?.let { return@withContext ImportResult.AlreadyImported(it.title) }
        save(document)
    }

    private fun save(document: LoadedDocument): ImportResult.Imported {
        val id = Uuid.random().toString()
        val title = document.content.title?.trim()?.ifEmpty { null } ?: document.fileName.substringBeforeLast('.')
        val parts = document.content.sections.flatMap { section ->
            splitText(section.text, MAX_PART_LENGTH).map { section.pageNumber to it }
        }
        val storagePath = requireFiles().store(id, document)
        try {
            database.transaction {
                val now = clock.now().toEpochMilliseconds()
                queries.insertDocument(
                    id = id,
                    title = title,
                    fileName = document.fileName,
                    mediaType = document.mediaType,
                    storagePath = storagePath,
                    sizeBytes = document.bytes.size.toLong(),
                    sha256 = document.sha256,
                    author = document.content.author?.trim()?.ifEmpty { null },
                    pageCount = document.content.pageCount?.toLong(),
                    now = now,
                )
                parts.forEachIndexed { position, (pageNumber, text) ->
                    queries.insertChunk(
                        id = Uuid.random().toString(),
                        documentId = id,
                        position = position.toLong(),
                        pageNumber = pageNumber?.toLong(),
                        content = text,
                        now = now,
                    )
                }
            }
        } catch (failure: Exception) {
            requireFiles().delete(storagePath)
            throw failure
        }
        return ImportResult.Imported(title, hasText = parts.isNotEmpty())
    }

    override suspend fun parts(documentId: String): List<DocumentPart> = withContext(ioDispatcher) {
        queries.documentChunks(documentId).executeAsList()
            .map { DocumentPart(it.id, it.position, it.page_number, it.content) }
    }

    override suspend fun search(text: String): List<DocumentSearchHit> = withContext(ioDispatcher) {
        val query = searchQuery(text) ?: return@withContext emptyList()
        queries.searchDocuments(query, MAX_SEARCH_HITS).executeAsList().map {
            DocumentSearchHit(it.document_id, it.title, it.position, it.page_number, it.excerpt.orEmpty())
        }
    }

    override suspend fun filePath(id: String): String = withContext(ioDispatcher) {
        requireFiles().absolutePath(storagePathOf(id))
    }

    override suspend fun rename(id: String, title: String) = withContext(ioDispatcher) {
        val newTitle = title.trim().ifEmpty { throw ProblemException(Problem.NAME_MISSING) }
        queries.renameDocument(newTitle, clock.now().toEpochMilliseconds(), id).requireChanged(id)
    }

    override suspend fun move(id: String, topicId: String?) = withContext(ioDispatcher) {
        queries.moveDocument(topicId, clock.now().toEpochMilliseconds(), id).requireChanged(id)
    }

    override suspend fun delete(id: String) = withContext(ioDispatcher) {
        val storagePath = storagePathOf(id)
        database.transaction {
            queries.deleteDocument(clock.now().toEpochMilliseconds(), id).requireChanged(id)
            database.retrievalQueries.deleteEmbeddingsOfDocument(id)
        }
        files?.delete(storagePath)
        Unit
    }

    private fun storagePathOf(id: String): String =
        queries.liveDocumentStoragePath(id).executeAsOneOrNull() ?: throw NoSuchElementException(missing(id))

    private fun requireFiles(): DocumentFiles = checkNotNull(files) { "Document files are not available on this device." }

    private fun QueryResult<Long>.requireChanged(id: String) {
        if (value == 0L) throw NoSuchElementException(missing(id))
    }

    private fun missing(id: String) = "Document $id no longer exists."
}

/** Each word is quoted, so that SQLite does not read words such as OR as operators. */
private fun searchQuery(text: String): String? =
    text.split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.isNotEmpty() }
        .joinToString(" ") { "\"$it*\"" }
        .ifEmpty { null }
