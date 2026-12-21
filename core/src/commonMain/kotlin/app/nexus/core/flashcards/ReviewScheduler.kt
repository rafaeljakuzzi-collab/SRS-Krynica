package app.nexus.core.flashcards

import kotlin.time.Instant

/** From worst to best. */
enum class Rating { AGAIN, HARD, GOOD, EASY }

enum class CardState { LEARNING, REVIEW, RELEARNING }

/** What the scheduler knows about how well a card is remembered. */
data class CardMemory(
    val state: CardState,
    val step: Int?,
    val stability: Double?,
    val difficulty: Double?,
    val lastReviewedAt: Instant?,
) {
    companion object {
        val New = CardMemory(CardState.LEARNING, step = 0, stability = null, difficulty = null, lastReviewedAt = null)
    }
}

data class ScheduledReview(val memory: CardMemory, val dueAt: Instant)

/** Must give the same result for the same input, because the user sees the dates before choosing a rating. */
internal interface ReviewScheduler {
    fun schedule(memory: CardMemory, rating: Rating, reviewedAt: Instant): ScheduledReview
}
