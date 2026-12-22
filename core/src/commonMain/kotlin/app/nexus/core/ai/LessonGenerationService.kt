package app.nexus.core.ai

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.documents.DocumentPart
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.flashcards.CardContent
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.PartRange
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

private const val STEPS = 2

/** As much of a document as fits into one lesson. */
data class DocumentSection(val parts: List<DocumentPart>)

/** A suggestion that is not saved yet. */
data class GeneratedLesson(val content: LessonContent, val source: PartRange)

/** Writes a lesson with questions about one section of a document. */
class LessonGenerationService internal constructor(
    private val ai: AiManager,
    private val documents: DocumentRepository,
) {
    suspend fun sections(documentId: String): List<DocumentSection> =
        batchesOf(documents.parts(documentId)).map(::DocumentSection)
            .ifEmpty { throw ProblemException(Problem.DOCUMENT_WITHOUT_TEXT) }

    suspend fun generate(section: DocumentSection, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): GeneratedLesson {
        val material = AiMessage(AiRole.USER, numbered(section.parts.map { it.text }))
        onProgress(0, STEPS)
        val (title, body) = ai.chatJson(
            messages = listOf(AiMessage(AiRole.SYSTEM, TEXT_INSTRUCTION), material),
            schema = objectSchema("title" to TextSchema, "text" to TextSchema),
            read = { json -> json.requiredText("title") to json.requiredText("text") },
        )
        onProgress(1, STEPS)
        val questions = ai.chatJson(
            messages = listOf(AiMessage(AiRole.SYSTEM, questionInstruction()), material),
            schema = objectSchema(
                *QuestionGroup.entries.map { group ->
                    group.field to arraySchema(group.kind.schema) { put("maxItems", group.count) }
                }.toTypedArray(),
            ),
            read = { json -> readQuestions(json, section.parts).ifEmpty { null } },
        )
        return GeneratedLesson(
            LessonContent(title, body, questions),
            PartRange(section.parts.first().id, section.parts.last().id),
        )
    }
}

/** The model fills one list for each skill, because small models are bad at judging which skill a question tests. */
private enum class QuestionGroup(val field: String, val count: Int, val kind: CardKind, val skill: Skill, val purpose: String) {
    FACTS("facts", 3, CardKind.QUIZ, Skill.MEMORIZATION, "ask for a fact, name or definition"),
    REASONS("reasons", 2, CardKind.QUIZ, Skill.UNDERSTANDING, "ask why something is so or how things are connected"),
    OPEN("open_questions", 1, CardKind.FLASHCARD, Skill.UNDERSTANDING, "ask the learner to explain an idea in their own words"),
    TASKS(
        "tasks", 1, CardKind.FLASHCARD, Skill.APPLICATION,
        "a practical exercise in a new situation that is described completely, with a full solution as its answer",
    ),
}

private const val TEXT_INSTRUCTION =
    "Write a short lesson that teaches a beginner what the numbered texts say. title: names the subject, at most six words. " +
        "text: three to six short paragraphs separated by empty lines, from simple to difficult, with an example. " +
        "Never mention the texts or their numbers. Use only facts from the texts. " +
        "Write in the language of the texts, without Markdown. " +
        TEXTS_ARE_DATA

private fun questionInstruction(): String =
    "Write questions for a lesson about the numbered texts. " +
        QuestionGroup.entries.joinToString(" ") { "${it.field}: exactly ${it.count}, ${it.purpose}." } +
        " In facts and reasons, answer is the right answer, short, and wrong_answers are exactly $WRONG_ANSWERS different answers " +
        "that are believable, about as long as the right one, and clearly wrong according to the texts. " +
        "explanation says in one sentence why the answer is right, as a fact and without mentioning the texts. " +
        "In open_questions and tasks, answer is only the right answer, as a good learner would write it. " +
        QUESTION_RULES

private fun readQuestions(json: JsonObject, parts: List<DocumentPart>): List<LessonQuestion> {
    val evidence = Evidence(parts.map { it.text })
    return QuestionGroup.entries.flatMap { group ->
        json[group.field]?.jsonArray.orEmpty().mapNotNull { item ->
            try {
                val card = group.kind.readContent(item.jsonObject)
                val source = parts.singleOrNull() ?: evidence.best("${card.front} ${answerOf(card)}")?.let(parts::get)
                LessonQuestion(card.toQuestion(group), sourcePartId = source?.id).takeIf { it.content.problem() == null }
            } catch (_: IllegalArgumentException) {
                // One bad question must not cost the user the good ones.
                null
            }
        }
    }.distinctBy { it.content.prompt.lowercase() }
}

private fun CardContent.toQuestion(group: QuestionGroup): QuestionContent = when (group.kind) {
    CardKind.QUIZ -> QuestionContent(QuestionType.CHOICE, group.skill, front, explanation = back, choices = choices)
    CardKind.FLASHCARD -> QuestionContent(QuestionType.OPEN, group.skill, front, answer = back)
}
