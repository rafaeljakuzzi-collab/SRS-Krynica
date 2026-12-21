package app.nexus.core.flashcards

import app.nexus.core.Problem

enum class CardType { BASIC, MULTIPLE_CHOICE, TRUE_FALSE, FILL_IN, SHORT_ANSWER, IMAGE }

data class Choice(val text: String, val isCorrect: Boolean)

/**
 * What the user writes on a card. The meaning of [back] depends on [type]: "true" or "false" for a true/false card,
 * and an optional explanation for multiple choice and fill-in cards. A fill-in card marks its gaps in [front] as `{{answer}}`.
 */
data class CardContent(
    val type: CardType,
    val front: String,
    val back: String = "",
    val choices: List<Choice> = emptyList(),
    val imagePath: String? = null,
) {
    /** Says what is missing, or returns null when the card can be saved. */
    fun problem(): Problem? = when {
        front.isBlank() && type != CardType.IMAGE -> Problem.QUESTION_MISSING
        type in TypesWithWrittenAnswer && back.isBlank() -> Problem.ANSWER_MISSING
        type == CardType.IMAGE && imagePath == null -> Problem.IMAGE_MISSING
        type == CardType.TRUE_FALSE && back.toBooleanStrictOrNull() == null -> Problem.TRUE_OR_FALSE_MISSING
        type == CardType.FILL_IN && !hasOnlyFilledGaps() -> Problem.GAP_MISSING
        type == CardType.MULTIPLE_CHOICE -> choicesProblem()
        else -> null
    }

    /** The front of a fill-in card with its answers hidden. */
    fun frontWithHiddenGaps(): String = Gap.replace(front, "[…]")

    /** The front of a fill-in card with its answers shown. */
    fun frontWithFilledGaps(): String = Gap.replace(front) { it.groupValues[1].trim() }

    private fun hasOnlyFilledGaps(): Boolean {
        val gaps = Gap.findAll(front).map { it.groupValues[1] }.toList()
        return gaps.isNotEmpty() && gaps.none { it.isBlank() }
    }

    private fun choicesProblem(): Problem? = when {
        choices.size < 2 -> Problem.TOO_FEW_CHOICES
        choices.any { it.text.isBlank() } -> Problem.CHOICE_EMPTY
        choices.none { it.isCorrect } -> Problem.NO_CORRECT_CHOICE
        else -> null
    }
}

private val TypesWithWrittenAnswer = setOf(CardType.BASIC, CardType.SHORT_ANSWER, CardType.IMAGE)
private val Gap = Regex("\\{\\{([\\s\\S]*?)\\}\\}")
