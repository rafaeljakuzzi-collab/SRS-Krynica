package app.nexus.core.flashcards

import io.github.openspacedrepetition.Card
import io.github.openspacedrepetition.Rating as FsrsRating
import io.github.openspacedrepetition.Scheduler
import io.github.openspacedrepetition.State
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

/** FSRS-6 from the Open Spaced Repetition project, with its default parameters and 90% target retention. */
internal class FsrsScheduler : ReviewScheduler {
    // Fuzzing would move the date at random, away from the one shown on the rating button.
    private val scheduler = Scheduler.builder().enableFuzzing(false).build()

    override fun schedule(memory: CardMemory, rating: Rating, reviewedAt: Instant): ScheduledReview {
        val card = Card.builder()
            .cardId(0) // Only used in the library's own log, which NEXUS does not keep.
            .state(State.valueOf(memory.state.name))
            .step(memory.step)
            .stability(memory.stability)
            .difficulty(memory.difficulty)
            .lastReview(memory.lastReviewedAt?.toJavaInstant())
            .build()
        val next = scheduler.reviewCard(card, FsrsRating.valueOf(rating.name), reviewedAt.toJavaInstant()).card()
        return ScheduledReview(
            memory = CardMemory(
                state = CardState.valueOf(next.state.name),
                step = next.step,
                stability = next.stability,
                difficulty = next.difficulty,
                lastReviewedAt = reviewedAt,
            ),
            dueAt = next.due.toKotlinInstant(),
        )
    }
}
