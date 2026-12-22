package app.nexus.core.flashcards

import app.nexus.core.ProblemException
import kotlin.time.Duration
import kotlin.time.Instant

data class FlashcardSummary(
    val id: String,
    val topicId: String?,
    val type: CardType,
    val front: String,
    val isSuspended: Boolean,
    val dueAt: Instant,
)

/** The place in a document that a card was made from. */
data class CardSource(val documentTitle: String, val pageNumber: Long?)

data class Flashcard(
    val id: String,
    val topicId: String?,
    val content: CardContent,
    val memory: CardMemory,
    val dueAt: Instant,
    val isSuspended: Boolean,
    val source: CardSource?,
)

data class CardReview(val rating: Rating, val reviewedAt: Instant, val duration: Duration?, val dueAfter: Instant?)

/** [nextDue] says for each rating when the card would come back. */
data class StudyCard(val card: Flashcard, val nextDue: Map<Rating, Instant>)

/** [card] is null when there is nothing to study now, and [nextDueAt] then says when there will be. */
data class StudySession(val card: StudyCard?, val dueCount: Long, val nextDueAt: Instant?)

/** Methods that change a card throw [NoSuchElementException] when it no longer exists. */
interface FlashcardRepository {
    val canAddImages: Boolean

    /** Newest first. A null [topicId] means the cards of every topic. */
    suspend fun cards(topicId: String?): List<FlashcardSummary>
    suspend fun card(id: String): Flashcard?

    /**
     * Returns the id of the new card. [alsoReversed] adds a second, independent card that asks for the front.
     * [sourcePartId] is the part of a document that the card was made from.
     * Throws [ProblemException] when [content] has a problem.
     */
    suspend fun create(
        content: CardContent,
        topicId: String?,
        alsoReversed: Boolean = false,
        sourcePartId: String? = null,
    ): String

    /** Keeps the learning progress. */
    suspend fun update(id: String, content: CardContent)
    suspend fun move(id: String, topicId: String?)
    suspend fun setSuspended(id: String, suspended: Boolean)
    suspend fun setDue(id: String, dueAt: Instant)
    suspend fun delete(id: String)

    suspend fun session(now: Instant): StudySession
    suspend fun answer(id: String, rating: Rating, now: Instant, duration: Duration)

    /** Newest first. */
    suspend fun reviews(cardId: String): List<CardReview>
}
