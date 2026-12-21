package app.nexus.ui

import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.NoteFilter
import app.nexus.ui.knowledge.KnowledgeStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class KnowledgeStoreTest {
    private val temporary = TemporaryCore()
    private val repository = temporary.core.knowledge

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `saves an edited note after a short pause`() = runBlocking {
        val store = KnowledgeStore(repository, this)
        store.createNote().join()

        store.editNote("Lists", "Ordered")

        eventually { repository.notes(NoteFilter.All).single().title == "Lists" }
        eventually { store.notes.single().title == "Lists" }
    }

    @Test
    fun `saves pending text before opening another note`() = runBlocking {
        val other = repository.createNote(null).id
        val store = KnowledgeStore(repository, this)
        store.createNote().join()
        val edited = store.openNoteId()

        store.editNote("Lists", "Ordered")
        store.openNote(other).join()

        assertEquals(other, store.openNoteId())
        assertEquals("Ordered", repository.note(edited)?.body)
    }

    @Test
    fun `flush saves pending text at once`() = runBlocking {
        val store = KnowledgeStore(repository, this)
        store.createNote().join()
        store.editNote("Lists", "Ordered")

        assertTrue(store.flush())

        assertEquals("Lists", repository.notes(NoteFilter.All).single().title)
    }

    @Test
    fun `keeps the text and reports the problem when saving fails`() = runBlocking {
        val failing = object : KnowledgeRepository by repository {
            override suspend fun updateNote(id: String, title: String, body: String): Unit = error("disk full")
        }
        val other = repository.createNote(null).id
        val store = KnowledgeStore(failing, this)
        store.createNote().join()
        val edited = store.openNoteId()
        store.editNote("Lists", "Ordered")

        assertFalse(store.flush())
        store.openNote(other).join()

        assertEquals(edited, store.openNoteId())
        assertEquals("Ordered", store.openNote?.body)
        assertTrue(assertNotNull(store.error?.message).contains("disk full"))
    }

    @Test
    fun `puts a new note in the selected topic`() = runBlocking {
        val topic = repository.createTopic(repository.createSubject("Programming"), null, "Python")
        val store = KnowledgeStore(repository, this)
        store.select(NoteFilter.InTopic(topic)).join()

        store.createNote().join()

        assertEquals(topic, store.openNote?.topicId)
        assertEquals(1, store.notes.size)
    }

    @Test
    fun `a new note stays visible when a subject is selected`() = runBlocking {
        val subject = repository.createSubject("Programming")
        val store = KnowledgeStore(repository, this)
        store.select(NoteFilter.InSubject(subject)).join()

        store.createNote().join()

        assertEquals(NoteFilter.Unfiled, store.filter)
        assertEquals(1, store.notes.size)
    }

    @Test
    fun `shows all notes after the selected topic is deleted`() = runBlocking {
        val topic = repository.createTopic(repository.createSubject("Programming"), null, "Python")
        val store = KnowledgeStore(repository, this)
        store.select(NoteFilter.InTopic(topic)).join()
        store.createNote().join()

        store.deleteTopic(topic).join()

        assertEquals(NoteFilter.All, store.filter)
        assertEquals(1, store.notes.size)
        assertNull(store.openNote?.topicId)
    }

    @Test
    fun `closes the open note when it is deleted`() = runBlocking {
        val store = KnowledgeStore(repository, this)
        store.createNote().join()

        store.deleteNote(store.openNoteId()).join()

        assertNull(store.openNote)
        assertEquals(emptyList(), store.notes)
    }

    @Test
    fun `changing tags keeps text that is not saved yet`() = runBlocking {
        val store = KnowledgeStore(repository, this)
        store.createNote().join()
        store.editNote("Lists", "Ordered")

        store.setNoteTags(listOf("exam")).join()

        assertEquals("Ordered" to listOf("exam"), store.openNote?.let { it.body to it.tags })
        assertEquals("exam", store.tags.single().name)
    }

    private fun KnowledgeStore.openNoteId(): String = checkNotNull(openNote).id

    private suspend fun CoroutineScope.eventually(condition: suspend () -> Boolean) = withTimeout(5_000) {
        while (!condition()) delay(20)
    }
}
