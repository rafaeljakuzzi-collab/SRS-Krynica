package app.nexus.core.lessons

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice

/** What a question tests, from easy to hard. */
enum class Skill { MEMORIZATION, UNDERSTANDING, APPLICATION }

/** The app grades choices. The user compares an open answer with the right one. */
enum class QuestionType { CHOICE, OPEN }

/** [answer] belongs to open questions and [choices] to the others. */
data class QuestionContent(
    val type: QuestionType,
    val skill: Skill,
    val prompt: String,
    val answer: String = "",
    val explanation: String = "",
    val choices: List<Choice> = emptyList(),
) {
    /** Says what is missing, or returns null when the question can be saved. The rules are those of flashcards. */
    fun problem(): Problem? = when (type) {
        QuestionType.CHOICE -> CardContent(CardType.MULTIPLE_CHOICE, prompt, choices = choices)
        QuestionType.OPEN -> CardContent(CardType.SHORT_ANSWER, prompt, answer)
    }.problem()
}

/** [id] is null for a new question. [sourcePartId] is only used for new questions. */
data class LessonQuestion(val content: QuestionContent, val id: String? = null, val sourcePartId: String? = null)

data class LessonContent(val title: String, val body: String, val questions: List<LessonQuestion>)

/** [number] counts from 1. */
class QuestionProblemException(val number: Int, problem: Problem) : ProblemException(problem, "question $number")
