package app.nexus.core.flashcards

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
    fun problem(): String? = when {
        front.isBlank() && type != CardType.IMAGE -> "Write the question."
        type in TypesWithWrittenAnswer && back.isBlank() -> "Write the answer."
        type == CardType.IMAGE && imagePath == null -> "Choose an image."
        type == CardType.TRUE_FALSE && back.toBooleanStrictOrNull() == null -> "Choose true or false."
        type == CardType.FILL_IN && !hasOnlyFilledGaps() -> "Mark at least one gap, like {{this}}."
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

    private fun choicesProblem(): String? = when {
        choices.size < 2 -> "Add at least two choices."
        choices.any { it.text.isBlank() } -> "Fill in every choice."
        choices.none { it.isCorrect } -> "Mark the correct choice."
        else -> null
    }
}

private val TypesWithWrittenAnswer = setOf(CardType.BASIC, CardType.SHORT_ANSWER, CardType.IMAGE)
private val Gap = Regex("\\{\\{([\\s\\S]*?)\\}\\}")
