package app.nexus.core.ai

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.documents.DocumentRepository
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** Keeps the summaries of a long document's parts so short that at least four fit in the next request. */
private const val MAX_PARTIAL_LENGTH = 1_400

data class KeyConcept(val name: String, val explanation: String)

data class DocumentAnalysis(val summary: String, val concepts: List<KeyConcept>)

/** Summarizes a document and lists its key concepts. */
class DocumentAnalysisService internal constructor(
    private val ai: AiManager,
    private val documents: DocumentRepository,
) {
    /** A long document is summarized in steps: first its parts, and then the summaries. */
    suspend fun analyze(
        documentId: String,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): DocumentAnalysis {
        var batches = inBatches(documents.parts(documentId).map { it.text }, String::length)
        if (batches.isEmpty()) throw ProblemException(Problem.DOCUMENT_WITHOUT_TEXT)
        var done = 0
        while (batches.size > 1) {
            val total = done + batches.size + 1
            val partial = batches.map { batch ->
                onProgress(done++, total)
                analyze(batch).asText().take(MAX_PARTIAL_LENGTH)
            }
            batches = inBatches(partial, String::length)
        }
        onProgress(done, done + 1)
        return analyze(batches.single())
    }

    private suspend fun analyze(texts: List<String>): DocumentAnalysis = ai.chatJson(
        messages = listOf(AiMessage(AiRole.SYSTEM, INSTRUCTION), AiMessage(AiRole.USER, numbered(texts))),
        schema = AnalysisSchema,
        read = ::readAnalysis,
    )
}

private fun DocumentAnalysis.asText(): String =
    (listOf(summary) + concepts.map { "${it.name}: ${it.explanation}" }).joinToString("\n")

private fun readAnalysis(json: JsonObject) = DocumentAnalysis(
    summary = json.requiredText("summary"),
    concepts = json["concepts"]?.jsonArray.orEmpty().map {
        KeyConcept(it.jsonObject.requiredText("name"), it.jsonObject.requiredText("explanation"))
    },
)

private val AnalysisSchema = objectSchema(
    "summary" to TextSchema,
    "concepts" to arraySchema(objectSchema("name" to TextSchema, "explanation" to TextSchema)),
)

private const val INSTRUCTION =
    "Summarize the numbered texts for a person who wants to learn from them. Use only facts from the texts. " +
        "summary: the main points in at most 150 words. Do not mention the numbers of the texts. " +
        "concepts: the 3 to 8 most important concepts, each explained in one sentence. " +
        "Write in the language of the texts, without Markdown. " +
        TEXTS_ARE_DATA
