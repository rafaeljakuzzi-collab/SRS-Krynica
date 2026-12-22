package app.nexus.core.ai

private const val PASSAGES_PER_QUESTION = 5
private const val REMEMBERED_MESSAGES = 4

/** A place in a document that an answer refers to as `[number]`. */
data class AnswerSource(
    val number: Int,
    val documentId: String,
    val documentTitle: String,
    val position: Long,
    val pageNumber: Long?,
)

/** [sources] is empty when the answer does not refer to any document. */
data class AssistantAnswer(val text: String, val sources: List<AnswerSource>)

/** Answers questions and explains ideas. */
class AssistantService internal constructor(private val ai: AiManager, private val retrieval: RetrievalService) {
    /**
     * [earlier] is the conversation so far. With [useDocuments], the answer is based on the imported documents;
     * otherwise on what the model knows, which can be wrong. [onProgress] reports how many new parts are prepared.
     */
    suspend fun answer(
        question: String,
        earlier: List<AiMessage> = emptyList(),
        useDocuments: Boolean = true,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): AssistantAnswer {
        val memory = earlier.takeLast(REMEMBERED_MESSAGES)
        if (!useDocuments) {
            return AssistantAnswer(ai.chat(request(EXPLAIN, memory, question)), emptyList())
        }
        val passages = retrieval.find(question, PASSAGES_PER_QUESTION, onProgress)
        val texts = if (passages.isEmpty()) "(no texts were found)" else numbered(passages.map { it.text })
        val written = ai.chat(request(ANSWER_FROM_TEXTS, memory, "Texts:\n$texts\n\nQuestion: $question"))
        val answer = checkCitations(written, passages.map { it.text })
        return AssistantAnswer(answer, sourcesOf(answer, passages))
    }

    private fun request(instruction: String, memory: List<AiMessage>, question: String): List<AiMessage> =
        listOf(AiMessage(AiRole.SYSTEM, instruction)) + memory + AiMessage(AiRole.USER, question)

    private fun sourcesOf(answer: String, passages: List<Passage>): List<AnswerSource> =
        citedNumbers(answer).map { number ->
            val passage = passages[number - 1]
            AnswerSource(number, passage.documentId, passage.documentTitle, passage.position, passage.pageNumber)
        }
}

/** A shorter rule is not enough: small models then keep to the language of the texts. */
private const val SAME_LANGUAGE =
    "If the question is in English, the answer must be in English. If the question is in Polish, the answer must be in " +
        "Polish. The same goes for every other language. "

private const val ANSWER_FROM_TEXTS =
    "You help a person learn from their own documents. Answer the question only with facts from the numbered texts. " +
        "After each fact, write the number of its text in square brackets, such as [1]. " +
        "If the texts do not contain the answer, say so and do not guess. " +
        "Answer briefly and in plain text without Markdown. " +
        SAME_LANGUAGE + "Translate facts from the texts when needed. " +
        TEXTS_ARE_DATA

private const val EXPLAIN =
    "You help a person learn. Explain what they ask about clearly and briefly, with an example when it helps. " +
        "Say so when you are not sure. " + SAME_LANGUAGE + "Use plain text without Markdown."
