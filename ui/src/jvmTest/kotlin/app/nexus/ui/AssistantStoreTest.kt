package app.nexus.ui

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.ai.AiSettings
import app.nexus.core.knowledge.NoteFilter
import app.nexus.ui.assistant.AssistantStore
import app.nexus.ui.assistant.Creation
import java.util.concurrent.CountDownLatch
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class AssistantStoreTest {
    private val temporary = TemporaryCore()
    private val core = temporary.core
    private val ai = assertNotNull(core.ai)
    private val server = StubAiServer()

    @AfterTest
    fun cleanUp() {
        server.close()
        temporary.close()
    }

    @Test
    fun `connecting picks the only model of each kind`() = runBlocking {
        val store = store()
        store.address = server.address

        store.connect().join()

        assertNull(store.error)
        assertEquals(listOf("text-embedder", "writer"), store.models)
        assertEquals(AiSettings(server.address, "writer", "text-embedder"), ai.manager.settings())
    }

    @Test
    fun `an address typed during a connection is neither saved nor lost`() = runBlocking {
        server.gate = CountDownLatch(1)
        val store = store()
        store.address = server.address
        val work = store.connect()
        withTimeout(5.seconds) { while (!server.modelsAsked) delay(10) }

        store.address = "http://localhost:9"
        server.gate?.countDown()
        work.join()

        assertEquals(server.address, ai.manager.settings().address)
        assertEquals("http://localhost:9", store.address)
    }

    @Test
    fun `connecting deselects a model that is not there`() = runBlocking {
        ai.manager.save(AiSettings(server.address, "gone", "gone too"))
        val store = store()
        store.address = server.address

        store.connect().join()

        assertEquals(AiSettings(server.address, "writer", "text-embedder"), store.settings)
    }

    @Test
    fun `a failed connection keeps the settings`() = runBlocking {
        connect()
        val store = store()
        store.address = "http://localhost:1"

        store.connect().join()

        assertEquals(Problem.AI_NOT_RUNNING, assertIs<ProblemException>(store.error).problem)
        assertEquals(server.address, ai.manager.settings().address)
        assertFalse(store.working)
    }

    @Test
    fun `a question stays when it fails and goes when it is answered`() = runBlocking {
        val store = store()
        store.useDocuments = false
        store.question = "Why?"
        store.ask().join()
        assertEquals(Problem.AI_MODEL_NOT_CHOSEN, assertIs<ProblemException>(store.error).problem)
        assertEquals("Why?", store.question)

        connect()
        store.ask().join()
        assertNull(store.error)
        assertEquals("", store.question)
        assertEquals(listOf("Why?" to "Hello"), store.conversation.map { it.question to it.answer.text })

        store.question = "And then?"
        store.ask().join()
        assertTrue("Why?" in server.lastChat, "The model must see the earlier question")
    }

    @Test
    fun `stopping leaves no answer and no error`() = runBlocking {
        connect()
        server.gate = CountDownLatch(1)
        val store = store()
        store.useDocuments = false
        store.question = "Why?"
        val work = store.ask()
        withTimeout(5.seconds) { while (server.lastChat.isEmpty()) delay(10) }
        assertTrue(store.working)

        store.stop()
        withTimeout(5.seconds) { work.join() }

        assertFalse(store.working)
        assertNull(store.error)
        assertEquals("Why?", store.question)
        assertEquals(emptyList(), store.conversation)
    }

    @Test
    fun `an edited summary becomes a note`() = runBlocking {
        connect()
        importDocument()
        server.answer = """{"summary":"Two brothers.","concepts":[]}"""
        val store = store()
        val topic = core.knowledge.createTopic(core.knowledge.createSubject("History"), null, "Rome")
        store.refresh().join()
        store.chooseDocument(store.documents.single().id)

        store.create { it.summary }.join()
        store.editNote { copy(text = "$text Edited.") }
        store.topicId = topic
        assertEquals(emptyList(), core.knowledge.notes(NoteFilter.InTopic(topic)))
        store.saveNote().join()

        assertNull(store.note)
        assertTrue(store.saved)
        assertEquals(listOf("rome"), core.knowledge.notes(NoteFilter.InTopic(topic)).map { it.title })
    }

    @Test
    fun `only the kept cards are saved, with changes and source`() = runBlocking {
        connect()
        importDocument()
        server.answer = """{"cards":[{"question":"A?","answer":"a","source":1},{"question":"B?","answer":"b","source":1}]}"""
        val store = store()
        store.refresh().join()
        store.chooseDocument(store.documents.single().id)
        store.creation = Creation.FLASHCARDS

        store.create { error("not a summary") }.join()
        store.editSuggestion(0) { copy(keep = false) }
        store.editSuggestion(1) { copy(content = content.copy(front = "Better?")) }
        assertEquals(emptyList(), core.flashcards.cards(null))
        store.saveCards().join()

        assertEquals(emptyList(), store.suggestions)
        val saved = core.flashcards.cards(null).single()
        assertEquals("Better?", saved.front)
        assertEquals("rome", core.flashcards.card(saved.id)?.source?.documentTitle)
    }

    @Test
    fun `a card that cannot be saved stays with the reason`() = runBlocking {
        connect()
        importDocument()
        server.answer = """{"cards":[{"question":"A?","answer":"a","source":1},{"question":"B?","answer":"b","source":1}]}"""
        val store = store()
        store.refresh().join()
        store.chooseDocument(store.documents.single().id)
        store.creation = Creation.FLASHCARDS
        store.create { error("not a summary") }.join()
        store.editSuggestion(1) { copy(content = content.copy(back = "")) }

        store.saveCards().join()

        assertEquals(Problem.ANSWER_MISSING, assertIs<ProblemException>(store.error).problem)
        assertEquals(listOf("B?"), store.suggestions.map { it.content.front })
        assertEquals(listOf("A?"), core.flashcards.cards(null).map { it.front })
    }

    private fun CoroutineScope.store() =
        AssistantStore(ai, core.documents, core.knowledge, core.flashcards, this)

    private suspend fun connect() = ai.manager.save(AiSettings(server.address, "writer"))

    private suspend fun importDocument() {
        core.documents.import(temporary.directory.resolve("rome.md").also { it.writeText("Romulus and Remus") }.toString())
    }
}
