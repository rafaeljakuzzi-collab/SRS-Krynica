package app.nexus.ui

import app.nexus.core.documents.DocumentRepository
import app.nexus.core.documents.ImportResult
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.language.Language
import app.nexus.ui.language.Strings
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class DocumentsStoreTest {
    private val temporary = TemporaryCore()

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `imports the other files when one fails and says what happened`() = runBlocking {
        val store = store()

        store.import(listOf(file("a.txt", "one"), file("b.mp3", "two"), file("c.txt", "one"), file("d.txt", "")) ).join()

        assertEquals(setOf("a", "d"), store.documents.map { it.title }.toSet())
        assertFalse(store.importing)
        val report = Strings(Language.English).importReport(store.importResults).joinToString("\n")
        assertTrue("Imported 2 documents." in report, report)
        assertTrue("b.mp3" in report, report)
        assertTrue("c.txt" in report && "already" in report, report)
        assertTrue("d.txt" in report && "no text" in report, report)
    }

    @Test
    fun `an unexpected error in one file does not stop the import`() = runBlocking {
        val real = temporary.core.documents
        val fragile = object : DocumentRepository by real {
            override suspend fun import(path: String): ImportResult =
                if (path.endsWith("bad.txt")) error("strange file") else real.import(path)
        }
        val store = store(fragile)

        store.import(listOf(file("bad.txt", "x"), file("good.txt", "y"))).join()

        assertEquals(listOf("good"), store.documents.map { it.title })
        assertTrue(Strings(Language.English).importReport(store.importResults).any { "bad.txt" in it && "strange file" in it })
    }

    @Test
    fun `searches after a pause and opens the hit at its place`() = runBlocking {
        val store = store()
        store.import(listOf(file("a.txt", "word ".repeat(500) + "needle"))).join()

        store.search("needle")
        eventually { store.hits?.size == 1 }
        store.open(store.hits!!.single().documentId, store.hits!!.single().position).join()

        assertEquals("a", store.openDocument?.summary?.title)
        assertEquals(1, store.openDocument?.startPosition)
        store.search("")
        eventually { store.hits == null }
    }

    @Test
    fun `closes a deleted document`() = runBlocking {
        val store = store()
        store.import(listOf(file("a.txt", "one"))).join()
        val id = store.documents.single().id
        store.open(id).join()

        store.delete(id).join()

        assertNull(store.openDocument)
        assertEquals(emptyList(), store.documents)
    }

    private fun CoroutineScope.store(repository: DocumentRepository = temporary.core.documents) =
        DocumentsStore(repository, temporary.core.knowledge, this)

    private fun file(name: String, text: String): String = temporary.directory.resolve(name).also { it.writeText(text) }.toString()

    private suspend fun eventually(condition: () -> Boolean) = withTimeout(5_000) {
        while (!condition()) delay(20)
    }
}
