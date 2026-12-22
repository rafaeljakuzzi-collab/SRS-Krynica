package app.nexus.core.ai

/**
 * Compares statements with the texts they should come from. Small models answer well but often name the wrong text,
 * for example because they mix up the numbers of the texts with those of a list inside them.
 */
internal class Evidence(texts: List<String>) {
    private val words = texts.map { wordStarts(it).toSet() }

    /** How well each text supports [claim]. A word counts more the fewer texts contain it. */
    fun scores(claim: String): List<Double> {
        val scores = DoubleArray(words.size)
        for (stem in wordStems(claim)) {
            val matches = words.indices.filter { index -> words[index].any { it.startsWith(stem) } }
            matches.forEach { scores[it] += 1.0 / matches.size }
        }
        return scores.toList()
    }

    /** The position of the text that supports [claim] best, or null when none has any of its words. */
    fun best(claim: String): Int? {
        val scores = scores(claim)
        return scores.indices.maxByOrNull { scores[it] }?.takeIf { scores[it] > 0 }
    }
}

/** Such as [2] or [1, 3]. */
private val Citation = Regex("\\s*\\[(\\d{1,3}(?:\\s*,\\s*\\d{1,3})*)]")

/**
 * Points each citation in [answer] to the text that supports the words before it best.
 * Without better evidence, the model's choice stays, unless there is no such text.
 */
internal fun checkCitations(answer: String, texts: List<String>): String {
    val evidence = Evidence(texts)
    var claimStart = 0
    return Citation.replace(answer) { citation ->
        val claim = answer.substring(claimStart, citation.range.first)
        claimStart = citation.range.last + 1
        val scores = evidence.scores(claim)
        val cited = numbersIn(citation).filter { it in 1..texts.size }
        val best = evidence.best(claim)?.plus(1)
        val isSupported = best == null || cited.any { scores[it - 1] >= scores[best - 1] }
        val numbers = if (isSupported) cited else listOf(best)
        if (numbers.isEmpty()) "" else numbers.joinToString(prefix = " [", postfix = "]")
    }.trim()
}

/** The numbers of all texts that [answer] refers to. */
internal fun citedNumbers(answer: String): List<Int> =
    Citation.findAll(answer).flatMap(::numbersIn).distinct().sorted().toList()

private fun numbersIn(citation: MatchResult): List<Int> = citation.groupValues[1].split(',').map { it.trim().toInt() }
