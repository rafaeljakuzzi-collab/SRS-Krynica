package app.nexus.ui

import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import app.nexus.core.flashcards.FlashcardRepository
import app.nexus.core.flashcards.Rating
import app.nexus.ui.review.StudyStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

class StudyStoreTest {
    private val temporary = TemporaryCore()
    private val cards = temporary.core.flashcards
    private var now = Clock.System.now() + 1.minutes

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `records a rating with the time it took and moves on`() = runBlocking {
        val id = cards.create(basic("one"), null)
        val store = store()
        store.refresh().join()

        now += 7.seconds
        store.reveal()
        assertNotNull(store.rate(Rating.EASY)).join()

        assertEquals(Rating.EASY to 7.seconds, cards.reviews(id).single().run { rating to duration })
        assertNull(store.session?.card)
        assertEquals(1, store.reviewedCount)
    }

    @Test
    fun `ignores ratings before the answer is shown and repeated key presses`() = runBlocking {
        val id = cards.create(basic("one"), null)
        val store = store()
        store.refresh().join()

        assertNull(store.rate(Rating.GOOD))
        store.reveal()
        val first = store.rate(Rating.GOOD)
        assertNull(store.rate(Rating.GOOD))
        assertNotNull(first).join()

        assertEquals(1, cards.reviews(id).size)
    }

    @Test
    fun `hides the answer again when the same card comes back`() = runBlocking {
        val id = cards.create(CardContent(CardType.SHORT_ANSWER, "one", "x"), null)
        val store = store()
        store.refresh().join()
        store.type("guess")
        store.reveal()

        assertNotNull(store.rate(Rating.AGAIN)).join()

        assertEquals(id, store.session?.card?.card?.id)
        assertFalse(store.revealed)
        assertEquals("", store.typedAnswer)
    }

    @Test
    fun `reloading keeps an answer in progress`() = runBlocking {
        cards.create(CardContent(CardType.SHORT_ANSWER, "one", "x"), null)
        val store = store()
        store.refresh().join()
        store.type("guess")
        store.reveal()

        store.refresh().join()

        assertTrue(store.revealed)
        assertEquals("guess", store.typedAnswer)
    }

    @Test
    fun `choosing reveals the answer unless several choices are correct`() = runBlocking {
        val single = cards.create(CardContent(CardType.TRUE_FALSE, "one", "false"), null)
        val store = store()
        store.refresh().join()
        assertEquals(listOf(Choice("true", false), Choice("false", true)), store.choices)
        store.choose(1)
        assertTrue(store.revealed)
        cards.delete(single)

        val choices = listOf(Choice("a", true), Choice("b", true), Choice("c", false))
        cards.create(CardContent(CardType.MULTIPLE_CHOICE, "two", choices = choices), null)
        store.refresh().join()
        assertEquals(choices.toSet(), store.choices.toSet())
        store.choose(0)
        store.choose(1)
        store.choose(0)
        assertFalse(store.revealed)
        assertEquals(setOf(1), store.chosen)
    }

    @Test
    fun `keeps the card when saving a rating fails`() = runBlocking {
        val id = cards.create(basic("one"), null)
        val broken = object : FlashcardRepository by cards {
            override suspend fun answer(
                id: String,
                rating: Rating,
                now: kotlin.time.Instant,
                duration: kotlin.time.Duration,
            ) = error("disk full")
        }
        val store = StudyStore(broken, CoroutineScope(coroutineContext)) { now }
        store.refresh().join()
        store.reveal()

        assertNotNull(store.rate(Rating.GOOD)).join()

        assertEquals("disk full", store.error?.message)
        assertEquals(id, store.session?.card?.card?.id)
        assertEquals(0, store.reviewedCount)
    }

    private fun basic(front: String) = CardContent(CardType.BASIC, front, "answer")
    private fun CoroutineScope.store() = StudyStore(cards, CoroutineScope(coroutineContext)) { now }
}
