package app.nexus.ui.review

import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Rating
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.DurationUnit
import kotlin.time.Instant

private const val DAYS_PER_MONTH = 30.44
private const val DAYS_PER_YEAR = 365.25

internal fun describe(duration: Duration): String {
    val inDays = duration.toDouble(DurationUnit.DAYS)
    return when {
        duration < 1.hours -> "${duration.toDouble(DurationUnit.MINUTES).roundToInt().coerceAtLeast(1)} min"
        inDays < 0.98 -> "${duration.toDouble(DurationUnit.HOURS).roundToInt()} h"
        inDays < 45 -> plural(inDays.roundToLong(), "day")
        inDays < DAYS_PER_YEAR -> plural((inDays / DAYS_PER_MONTH).roundToLong(), "month")
        else -> "${(inDays / DAYS_PER_YEAR * 10).roundToLong() / 10.0} years"
    }
}

internal fun describeDue(dueAt: Instant, now: Instant): String =
    if (dueAt <= now) "Due now" else "Due in ${describe(dueAt - now)}"

internal val CardType.label: String
    get() = when (this) {
        CardType.BASIC -> "Basic"
        CardType.MULTIPLE_CHOICE -> "Multiple choice"
        CardType.TRUE_FALSE -> "True or false"
        CardType.FILL_IN -> "Fill in the blanks"
        CardType.SHORT_ANSWER -> "Short answer"
        CardType.IMAGE -> "Image"
    }

internal val Rating.label: String
    get() = when (this) {
        Rating.AGAIN -> "Again"
        Rating.HARD -> "Hard"
        Rating.GOOD -> "Good"
        Rating.EASY -> "Easy"
    }

private fun plural(count: Long, unit: String) = if (count == 1L) "1 $unit" else "$count ${unit}s"
