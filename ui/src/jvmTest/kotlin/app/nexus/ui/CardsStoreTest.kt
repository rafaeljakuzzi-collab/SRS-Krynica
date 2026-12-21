package app.nexus.ui

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import app.nexus.ui.review.CardsStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

class CardsStoreTest {
    private val temporary = TemporaryCore()

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `adds several cards to one topic`() = runBlocking {
        val knowledge = temporary.core.knowledge
        val topic = knowledge.createTopic(knowledge.createSubject("Geography"), null, "Capitals")
        val store = store()
        store.filterBy(topic).join()

        store.startNew()
        store.edit { copy(front = "Poland", back = "Warsaw", alsoReversed = true) }
        store.save(addAnother = true).join()
        val next = assertNotNull(store.draft)
        assertEquals(listOf("", "", topic), listOf(next.front, next.back, next.topicId))
        assertEquals(true, next.alsoReversed)
        store.edit { copy(front = "France", back = "Paris") }
        store.save(addAnother = false).join()

        assertNull(store.draft)
        assertEquals(setOf("Poland", "Warsaw", "France", "Paris"), store.cards.map { it.front }.toSet())
    }

    @Test
    fun `an incomplete card stays open with the reason`() = runBlocking {
        val store = store()
        store.startNew()
        store.edit { copy(front = "Question") }

        store.save(addAnother = false).join()

        assertEquals(Problem.ANSWER_MISSING, assertIs<ProblemException>(store.error).problem)
        assertEquals("Question", store.draft?.front)
        assertEquals(emptyList(), store.cards)
    }

    @Test
    fun `edits a card and drops what its new type does not use`() = runBlocking {
        val store = store()
        store.startNew()
        store.edit { copy(front = "2 + 2?", back = "4") }
        store.save(addAnother = false).join()
        val id = store.cards.single().id

        store.startEditing(id).join()
        store.edit { copy(type = CardType.MULTIPLE_CHOICE, back = "", choices = listOf(Choice("4", true), Choice("5", false), Choice("", false))) }
        store.save(addAnother = false).join()
        assertEquals(2, temporary.core.flashcards.card(id)?.content?.choices?.size)

        store.startEditing(id).join()
        store.edit { copy(type = CardType.TRUE_FALSE, front = "2 + 2 = 4", back = "true") }
        store.save(addAnother = false).join()
        assertEquals(emptyList(), temporary.core.flashcards.card(id)?.content?.choices)
    }

    private fun CoroutineScope.store() =
        CardsStore(temporary.core.flashcards, temporary.core.knowledge, CoroutineScope(coroutineContext))
}
