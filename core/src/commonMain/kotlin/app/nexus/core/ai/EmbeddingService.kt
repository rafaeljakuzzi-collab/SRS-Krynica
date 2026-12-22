package app.nexus.core.ai

import app.nexus.core.database.NexusDatabase
import kotlin.math.sqrt
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private const val TEXTS_PER_REQUEST = 16

/** Turns parts of documents into vectors, so that parts with a similar meaning can be found. */
internal class EmbeddingService(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
    private val ai: AiManager,
) {
    private val queries = database.retrievalQueries

    /** Calculates the vectors that are still missing. What is done stays when the work is interrupted. */
    suspend fun prepare(model: String, onProgress: (done: Int, total: Int) -> Unit) {
        val missing = withContext(ioDispatcher) { queries.chunksWithoutEmbedding(model).executeAsList() }
        missing.chunked(TEXTS_PER_REQUEST).forEachIndexed { request, chunks ->
            onProgress(request * TEXTS_PER_REQUEST, missing.size)
            val vectors = ai.embed(model, chunks.map { Purpose.DOCUMENT.prefix(model) + it.content })
            withContext(ioDispatcher) {
                database.transaction {
                    val now = clock.now().toEpochMilliseconds()
                    chunks.forEachIndexed { i, chunk ->
                        queries.insertEmbedding(chunk.id, model, vectors[i].normalized().toBytes(), now)
                    }
                }
            }
        }
    }

    /** The ids of the parts closest to [question], the best first. */
    suspend fun closestParts(model: String, question: String, limit: Int): List<String> {
        val target = ai.embed(model, listOf(Purpose.QUESTION.prefix(model) + question)).single().normalized()
        return withContext(ioDispatcher) {
            queries.embeddings(model).executeAsList()
                .map { it.chunk_id to it.vector.toVector().similarityTo(target) }
                .sortedByDescending { it.second }
                .take(limit)
                .map { it.first }
        }
    }
}

/** Nomic's models were trained with these words in front of each text, and find much less without them. */
private enum class Purpose(private val nomicPrefix: String) {
    DOCUMENT("search_document: "),
    QUESTION("search_query: ");

    fun prefix(model: String): String = if (model.contains("nomic", ignoreCase = true)) nomicPrefix else ""
}

private fun FloatArray.normalized(): FloatArray {
    val length = sqrt(fold(0f) { sum, value -> sum + value * value })
    return if (length == 0f) this else FloatArray(size) { this[it] / length }
}

/** A model that was replaced under the same name can have vectors of another size. Those do not match anything. */
private fun FloatArray.similarityTo(other: FloatArray): Float {
    if (size != other.size) return -1f
    var sum = 0f
    for (i in indices) sum += this[i] * other[i]
    return sum
}

internal fun FloatArray.toBytes(): ByteArray = ByteArray(size * 4) { (this[it / 4].toRawBits() shr (it % 4 * 8)).toByte() }

internal fun ByteArray.toVector(): FloatArray = FloatArray(size / 4) { index ->
    Float.fromBits((0..3).fold(0) { bits, i -> bits or ((this[index * 4 + i].toInt() and 0xFF) shl (i * 8)) })
}
