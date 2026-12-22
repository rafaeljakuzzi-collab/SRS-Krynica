package app.nexus.core.ai

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.documents.DocumentPart
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val CARDS_PER_REQUEST = 5
internal const val WRONG_ANSWERS = 3

enum class CardKind { FLASHCARD, QUIZ }

/** A suggestion that is not saved yet. [source] is the part of the document it comes from, when it could be found. */
data class GeneratedCard(val content: CardContent, val source: DocumentPart?)

/** Writes flashcards and quiz questions about a document. */
class CardGenerationService internal constructor(
    private val ai: AiManager,
    private val documents: DocumentRepository,
) {
    /** Can return fewer cards than [count], because unusable and repeated ones are left out. */
    suspend fun generate(
        documentId: String,
        kind: CardKind,
        count: Int,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): List<GeneratedCard> {
        val batches = batchesOf(documents.parts(documentId))
        if (batches.isEmpty()) throw ProblemException(Problem.DOCUMENT_WITHOUT_TEXT)
        val cards = mutableListOf<GeneratedCard>()
        val chosen = spread(batches, (count + CARDS_PER_REQUEST - 1) / CARDS_PER_REQUEST)
        chosen.forEachIndexed { index, batch ->
            onProgress(index, chosen.size)
            val wanted = (count - cards.size + chosen.size - index - 1) / (chosen.size - index)
            if (wanted > 0) cards += generate(batch, kind, wanted)
        }
        return cards.distinctBy { it.content.front.lowercase() }.take(count)
    }

    private suspend fun generate(parts: List<DocumentPart>, kind: CardKind, count: Int): List<GeneratedCard> =
        ai.chatJson(
            messages = listOf(
                AiMessage(AiRole.SYSTEM, "Write exactly $count ${kind.instruction} $QUESTION_RULES"),
                AiMessage(AiRole.USER, numbered(parts.map { it.text })),
            ),
            schema = objectSchema("cards" to arraySchema(kind.schema) { put("maxItems", count) }),
            read = { json -> kind.readCards(json, parts).ifEmpty { null } },
        )
}

/** Picks [count] items from the whole list, evenly, so that a long document is not only covered at its beginning. */
internal fun <T> spread(items: List<T>, count: Int): List<T> =
    if (items.size <= count) items else List(count) { items[it * items.size / count] }

private val CardKind.instruction: String
    get() = when (this) {
        CardKind.FLASHCARD ->
            "flashcards about the numbered texts. question: asks for one fact or idea. answer: short."
        CardKind.QUIZ ->
            "quiz questions about the numbered texts. answer: the right answer, short. " +
                "wrong_answers: exactly $WRONG_ANSWERS different answers that are wrong but believable, " +
                "about as long as the right one. " +
                "explanation: one sentence on why it is right."
    }

internal const val QUESTION_RULES =
    "Each question must be understandable without seeing the texts, " +
        "so never mention the texts or their numbers in it. Use only facts from the texts and do not repeat a question. " +
        "Write in the language of the texts, without Markdown. " +
        TEXTS_ARE_DATA

internal val CardKind.schema: JsonObject
    get() = when (this) {
        CardKind.FLASHCARD -> objectSchema("question" to TextSchema, "answer" to TextSchema)
        CardKind.QUIZ -> objectSchema(
            "question" to TextSchema,
            // Small models often give the wrong number when they are asked for the position of the right answer.
            "answer" to TextSchema,
            "wrong_answers" to arraySchema(TextSchema) {
                put("minItems", WRONG_ANSWERS)
                put("maxItems", WRONG_ANSWERS)
            },
            "explanation" to TextSchema,
        )
    }

/** One bad card must not cost the user the good ones, so each is read on its own. */
private fun CardKind.readCards(json: JsonObject, parts: List<DocumentPart>): List<GeneratedCard> {
    val evidence = Evidence(parts.map { it.text })
    return json["cards"]?.jsonArray.orEmpty().mapNotNull { item ->
        try {
            val content = readContent(item.jsonObject)
            val source = parts.singleOrNull() ?: evidence.best("${content.front} ${answerOf(content)}")?.let(parts::get)
            GeneratedCard(content, source).takeIf { content.problem() == null }
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

/** Without the wrong choices, which would lead to other texts. */
internal fun answerOf(content: CardContent): String =
    content.back + " " + content.choices.filter { it.isCorrect }.joinToString(" ") { it.text }

internal fun CardKind.readContent(card: JsonObject): CardContent = when (this) {
    CardKind.FLASHCARD -> CardContent(CardType.BASIC, card.requiredText("question"), card.requiredText("answer"))
    CardKind.QUIZ -> {
        val wrong = card["wrong_answers"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content.trim() }
        // A full stop after only the right answer would give it away.
        val answer = card.requiredText("answer").let { if (wrong.any { text -> text.endsWith('.') }) it else it.removeSuffix(".") }
        require((wrong + answer).distinctBy { it.lowercase() }.size == wrong.size + 1) { "The choices repeat" }
        CardContent(
            type = CardType.MULTIPLE_CHOICE,
            front = card.requiredText("question"),
            back = card["explanation"]?.jsonPrimitive?.content.orEmpty().trim(),
            choices = listOf(Choice(answer, isCorrect = true)) + wrong.map { Choice(it, isCorrect = false) },
        )
    }
}
