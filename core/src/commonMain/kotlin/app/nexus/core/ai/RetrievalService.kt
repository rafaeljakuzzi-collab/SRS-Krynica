package app.nexus.core.ai

import app.nexus.core.database.NexusDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private const val CANDIDATES = 20
private const val MAX_WORD_MATCHES = 500L

/** Damps the lead of the first places when two rankings are combined. 60 is the usual value. */
private const val RANK_OFFSET = 60.0

internal data class Passage(
    val id: String,
    val documentId: String,
    val documentTitle: String,
    val position: Long,
    val pageNumber: Long?,
    val text: String,
)

/** Finds the parts of the documents that can answer a question, by meaning and by word. */
internal class RetrievalService(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val ai: AiManager,
    private val embeddings: EmbeddingService,
) {
    private val queries = database.retrievalQueries

    suspend fun find(question: String, limit: Int, onProgress: (done: Int, total: Int) -> Unit): List<Passage> {
        val byMeaning = ai.settings().embeddingModel?.let { model ->
            embeddings.prepare(model, onProgress)
            embeddings.closestParts(model, question, CANDIDATES)
        }.orEmpty()
        return withContext(ioDispatcher) {
            val best = combine(byMeaning, partsByWord(question)).take(limit)
            val passages = queries.passages(best).executeAsList().associate {
                it.id to Passage(it.id, it.document_id, it.title, it.position, it.page_number, it.content)
            }
            best.mapNotNull(passages::get)
        }
    }

    /** Parts that share words with [question]. A word counts more the fewer parts contain it. */
    private fun partsByWord(question: String): List<String> {
        val stems = wordStems(question)
        if (stems.isEmpty()) return emptyList()
        val found = queries.chunksWithAnyWord(stems.joinToString(" OR ") { "\"$it*\"" }, MAX_WORD_MATCHES)
            .executeAsList()
            .map { chunk -> chunk.id to wordStarts(chunk.content).let { words -> stems.filter { stem -> words.any { it.startsWith(stem) } } } }
        val frequency = found.flatMap { it.second }.groupingBy { it }.eachCount()
        return found
            .sortedByDescending { (_, matches) -> matches.sumOf { 1.0 / frequency.getValue(it) } }
            .take(CANDIDATES)
            .map { it.first }
    }
}

/** Rewards parts that are near the top of either ranking, and most of all those near the top of both. */
internal fun combine(vararg rankings: List<String>): List<String> {
    val scores = mutableMapOf<String, Double>()
    rankings.forEach { ranking ->
        ranking.forEachIndexed { place, id -> scores[id] = (scores[id] ?: 0.0) + 1 / (RANK_OFFSET + place) }
    }
    return scores.entries.sortedByDescending { it.value }.map { it.key }
}

/**
 * The words of [question] without their endings, which change a lot in languages such as Polish.
 * Words of fewer than four letters say little about the subject.
 */
internal fun wordStems(question: String): List<String> =
    wordStarts(question).filter { it.length >= 4 }.map { it.take(maxOf(4, it.length - 2)) }.distinct()

internal fun wordStarts(text: String): List<String> =
    text.lowercase().split(NotInWord).filter { it.isNotEmpty() }

private val NotInWord = Regex("[^\\p{L}\\p{N}]+")
