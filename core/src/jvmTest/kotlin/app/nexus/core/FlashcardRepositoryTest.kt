package app.nexus.core

import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardState
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import app.nexus.core.flashcards.Rating
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalPathApi::class)
class FlashcardRepositoryTest {
    private val directory: Path = createTempDirectory("nexus-cards")
    private val core = openNexusCore(directory.resolve("data").resolve("nexus.db"))
    private val cards = core.flashcards
    private val basic = CardContent(CardType.BASIC, front = "Capital of Poland?", back = "Warsaw")

    /** New cards are due when they are created, so the tests look a moment later. */
    private val now = Clock.System.now() + 1.minutes

    @AfterTest
    fun cleanUp() {
        core.close()
        directory.deleteRecursively()
    }

    @Test
    fun `stores every card type`() = runBlocking {
        val image = directory.resolve("map.png").also { it.writeText("image") }
        val contents = listOf(
            basic,
            CardContent(CardType.MULTIPLE_CHOICE, "2 + 2?", choices = listOf(Choice("3", false), Choice("4", true))),
            CardContent(CardType.TRUE_FALSE, "Water is wet.", "true"),
            CardContent(CardType.FILL_IN, "Rome was founded in {{753 BC}}."),
            CardContent(CardType.SHORT_ANSWER, "Largest planet?", "Jupiter"),
        )

        contents.forEach { assertEquals(it, assertNotNull(cards.card(cards.create(it, null))).content) }

        val imageCard = cards.create(CardContent(CardType.IMAGE, "Which country?", "Poland", imagePath = "$image"), null)
        val stored = Path(assertNotNull(assertNotNull(cards.card(imageCard)).content.imagePath))
        assertEquals("image", stored.readText())
        assertTrue(stored.startsWith(directory.resolve("data")))
        assertEquals(6, cards.cards(null).size)
    }

    @Test
    fun `rejects incomplete cards`() = runBlocking {
        val incomplete = listOf(
            basic.copy(front = " "),
            basic.copy(back = ""),
            CardContent(CardType.MULTIPLE_CHOICE, "?", choices = listOf(Choice("a", true))),
            CardContent(CardType.MULTIPLE_CHOICE, "?", choices = listOf(Choice("a", false), Choice("b", false))),
            CardContent(CardType.MULTIPLE_CHOICE, "?", choices = listOf(Choice("a", true), Choice(" ", false))),
            CardContent(CardType.TRUE_FALSE, "?", "maybe"),
            CardContent(CardType.FILL_IN, "No gap here"),
            CardContent(CardType.FILL_IN, "Empty {{ }} gap"),
            CardContent(CardType.IMAGE, "?", "answer"),
        )

        incomplete.forEach { content ->
            assertFailsWith<IllegalArgumentException>("$content") { cards.create(content, null) }
        }
        assertEquals(emptyList(), cards.cards(null))
    }

    @Test
    fun `hides and shows the gaps of a fill-in card`() {
        val card = CardContent(CardType.FILL_IN, "{{Rome}} was founded in {{ 753 BC }}.")

        assertEquals("[…] was founded in […].", card.frontWithHiddenGaps())
        assertEquals("Rome was founded in 753 BC.", card.frontWithFilledGaps())
    }

    @Test
    fun `explains why an image cannot be used`() = runBlocking {
        val text = directory.resolve("notes.txt").also { it.writeText("x") }
        val problems = listOf("$text", "${directory.resolve("missing.png")}").map { path ->
            assertFailsWith<Exception> { cards.create(CardContent(CardType.IMAGE, "?", "x", imagePath = path), null) }.message
        }

        assertEquals(listOf("Only PNG, JPG, WEBP, GIF and BMP images can be used.", "The image no longer exists."), problems)
        assertEquals(emptyList(), cards.cards(null))
    }

    @Test
    fun `can add a second card in the other direction`() = runBlocking {
        cards.create(basic, null, alsoReversed = true)

        assertEquals(setOf("Capital of Poland?", "Warsaw"), cards.cards(null).map { it.front }.toSet())
    }

    @Test
    fun `editing keeps the learning progress`() = runBlocking {
        val id = cards.create(basic, null)
        cards.answer(id, Rating.EASY, now, 3.seconds)
        val before = assertNotNull(cards.card(id))

        cards.update(id, CardContent(CardType.MULTIPLE_CHOICE, "Capital?", choices = listOf(Choice("Warsaw", true), Choice("Kraków", false))))

        val after = assertNotNull(cards.card(id))
        assertEquals("Capital?" to 2, after.content.front to after.content.choices.size)
        assertEquals(before.memory to before.dueAt, after.memory to after.dueAt)
    }

    @Test
    fun `replacing or deleting an image card removes the old image`() = runBlocking {
        val first = directory.resolve("a.png").also { it.writeText("a") }
        val second = directory.resolve("b.png").also { it.writeText("b") }
        val id = cards.create(CardContent(CardType.IMAGE, "", "x", imagePath = "$first"), null)
        val content = assertNotNull(cards.card(id)).content
        val firstCopy = Path(assertNotNull(content.imagePath))

        cards.update(id, content.copy(back = "y"))
        assertTrue(firstCopy.exists())
        cards.update(id, content.copy(imagePath = "$second"))
        assertFalse(firstCopy.exists())
        val secondCopy = Path(assertNotNull(assertNotNull(cards.card(id)).content.imagePath))
        assertEquals("b", secondCopy.readText())

        cards.delete(id)
        assertFalse(secondCopy.exists())
        assertTrue(first.exists() && second.exists())
    }

    @Test
    fun `answers are scheduled and recorded`() = runBlocking {
        val id = cards.create(basic, null)
        val offered = assertNotNull(cards.session(now).card)

        cards.answer(id, Rating.EASY, now, 3.seconds)

        val card = assertNotNull(cards.card(id))
        assertEquals(CardState.REVIEW, card.memory.state)
        assertEquals(offered.nextDue.getValue(Rating.EASY).toEpochMilliseconds(), card.dueAt.toEpochMilliseconds())
        val review = cards.reviews(id).single()
        assertEquals(Rating.EASY to 3.seconds, review.rating to review.duration)
        assertEquals(card.dueAt, review.dueAfter)
    }

    @Test
    fun `progress survives storage between reviews`() = runBlocking {
        val id = cards.create(basic, null)
        cards.answer(id, Rating.GOOD, now, 1.seconds)
        assertEquals(CardState.LEARNING, assertNotNull(cards.card(id)).memory.state)

        cards.answer(id, Rating.GOOD, now + 10.minutes, 1.seconds)

        assertEquals(CardState.REVIEW, assertNotNull(cards.card(id)).memory.state)
        assertEquals(2, cards.reviews(id).size)
    }

    @Test
    fun `studies due cards, oldest first, and then stops`() = runBlocking {
        val first = cards.create(basic, null)
        val second = cards.create(basic.copy(front = "Second"), null)
        cards.setDue(first, now - 1.days)
        cards.setDue(second, now - 2.days)

        val session = cards.session(now)
        assertEquals(2L to second, session.dueCount to session.card?.card?.id)
        cards.answer(second, Rating.EASY, now, 1.seconds)
        cards.answer(first, Rating.EASY, now, 1.seconds)

        val done = cards.session(now)
        assertNull(done.card)
        assertEquals(0, done.dueCount)
        assertEquals(cards.card(first)?.dueAt, done.nextDueAt)
    }

    @Test
    fun `brings cards in learning back early when nothing else is due`() = runBlocking {
        val learning = cards.create(basic, null)
        cards.answer(learning, Rating.GOOD, now, 1.seconds)

        assertEquals(learning, cards.session(now).card?.card?.id)
        val scheduledSoon = cards.create(basic, null)
        cards.answer(scheduledSoon, Rating.EASY, now, 1.seconds)
        cards.setDue(scheduledSoon, now + 1.minutes)
        assertEquals(learning, cards.session(now).card?.card?.id)
    }

    @Test
    fun `suspended and deleted cards are not studied`() = runBlocking {
        val suspended = cards.create(basic, null)
        val deleted = cards.create(basic, null)
        cards.setSuspended(suspended, true)
        cards.delete(deleted)

        assertNull(cards.session(now).card)
        assertEquals(listOf(suspended), cards.cards(null).map { it.id })
        assertFailsWith<NoSuchElementException> { cards.answer(deleted, Rating.GOOD, now, 1.seconds) }

        cards.setSuspended(suspended, false)
        assertNotNull(cards.session(now).card)
        Unit
    }

    @Test
    fun `cards can be filed and lose a deleted topic`() = runBlocking {
        val topic = core.knowledge.createTopic(core.knowledge.createSubject("Geography"), null, "Capitals")
        val id = cards.create(basic, topic)
        cards.create(basic, null)
        assertEquals(listOf(id), cards.cards(topic).map { it.id })

        core.knowledge.deleteTopic(topic)

        assertNull(assertNotNull(cards.card(id)).topicId)
        cards.move(id, null)
    }
}
