package app.nexus.core.lessons

import app.nexus.core.flashcards.Choice

enum class AnswerResult(val points: Double) { RIGHT(1.0), PARTLY(0.5), WRONG(0.0) }

/** An answer that is being given. [choices] are in the order to show, and [chosen] are positions in it. */
data class Attempt(
    val question: Question,
    val choices: List<Choice>,
    val chosen: Set<Int> = emptySet(),
    val text: String = "",
) {
    /** With one correct choice, another click changes the mind. Otherwise it adds or removes a choice. */
    fun choose(position: Int): Attempt = copy(
        chosen = when {
            choices.count { it.isCorrect } == 1 -> setOf(position)
            position in chosen -> chosen - position
            else -> chosen + position
        },
    )

    /** Null for an open question, which the user has to judge. */
    fun autoGrade(): AnswerResult? = when (question.content.type) {
        QuestionType.OPEN -> null
        QuestionType.CHOICE -> {
            val correct = choices.indices.filter { choices[it].isCorrect }.toSet()
            if (chosen == correct) AnswerResult.RIGHT else AnswerResult.WRONG
        }
    }

    val answerText: String
        get() = when (question.content.type) {
            QuestionType.OPEN -> text.trim()
            QuestionType.CHOICE -> chosen.sorted().joinToString("; ") { choices[it].text }
        }

    companion object {
        /** Shuffles the choices, so that the user learns the answer and not its place. */
        fun start(question: Question) = Attempt(question, question.content.choices.shuffled())
    }
}
