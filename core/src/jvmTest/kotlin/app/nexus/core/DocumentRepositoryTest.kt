package app.nexus.core

import app.nexus.core.documents.DocumentPart
import app.nexus.core.documents.DocumentSummary
import app.nexus.core.documents.ImportResult
import java.nio.charset.Charset
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.outputStream
import kotlin.io.path.readBytes
import kotlin.io.path.walk
import kotlin.io.path.writeBytes
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalPathApi::class)
class DocumentRepositoryTest {
    private val directory: Path = createTempDirectory("nexus-documents")
    private val source: Path = directory.resolve("source").createDirectories()
    private val data: Path = directory.resolve("data")
    private val core = openNexusCore(data.resolve("nexus.db"))
    private val documents = core.documents

    @AfterTest
    fun cleanUp() {
        core.close()
        directory.deleteRecursively()
    }

    @Test
    fun `imports a PDF with its details and page numbers`() = runBlocking {
        val file = source.resolve("rome.pdf").writePdf("Romulus", "Remus", title = "Ancient Rome", author = "Livy")

        import(file)

        val document = documents.documents().single()
        assertEquals("Ancient Rome", document.title)
        assertEquals("Livy", document.author)
        assertEquals("rome.pdf", document.fileName)
        assertEquals("application/pdf", document.mediaType)
        assertEquals(2, document.pageCount)
        assertEquals(listOf(1L to "Romulus", 2L to "Remus"), parts(document).map { it.pageNumber to it.text.trim() })
    }

    @Test
    fun `imports the visible text of a DOCX file`() = runBlocking {
        val body = """
            <w:p><w:r><w:t>First</w:t><w:tab/><w:t xml:space="preserve">line </w:t></w:r><w:del><w:r><w:delText>gone</w:delText></w:r></w:del></w:p>
            <w:p><mc:AlternateContent><mc:Choice><w:r><w:t>Second</w:t></w:r></mc:Choice>
            <mc:Fallback><w:r><w:t>Second</w:t></w:r></mc:Fallback></mc:AlternateContent></w:p>
        """.trimIndent()
        val file = source.resolve("a.docx")
            .writeDocx(body, "<dc:title>Notes</dc:title><dc:creator>Anna</dc:creator>")

        import(file)

        val document = documents.documents().single()
        assertEquals("Notes" to "Anna", document.title to document.author)
        assertNull(document.pageCount)
        assertEquals("First\tline \nSecond\n", parts(document).joinToString("") { it.text })
    }

    @Test
    fun `refuses a DOCX file with a DOCTYPE`() = runBlocking {
        val xml = """<!DOCTYPE x [<!ENTITY e "expanded">]><w:p xmlns:w="w"><w:t>&e;</w:t></w:p>"""
        val file = source.resolve("a.docx")
        ZipOutputStream(file.outputStream()).use {
            it.putNextEntry(ZipEntry("word/document.xml"))
            it.write(xml.toByteArray())
        }

        val result = documents.import(file.toString())

        assertEquals(Problem.DOCX_DAMAGED, assertIs<ProblemException>(assertIs<ImportResult.Failed>(result).cause).problem)
    }

    @Test
    fun `reads Polish text files in UTF-8 and in the older Windows encoding`() = runBlocking {
        val text = "Zażółć gęślą jaźń"
        import(source.resolve("new.txt").also { it.writeBytes(byteArrayOf(-17, -69, -65) + text.toByteArray()) })
        import(source.resolve("old.md").also { it.writeBytes(text.toByteArray(Charset.forName("windows-1250"))) })

        assertEquals(listOf("new", "old"), documents.documents().map { it.title }.sorted())
        documents.documents().forEach { assertEquals(text, parts(it).single().text) }
    }

    @Test
    fun `keeps its own copy and leaves the original alone`() = runBlocking {
        val file = source.resolve("a.txt").also { it.writeText("text") }

        import(file)

        val copy = Path(documents.filePath(documents.documents().single().id))
        assertTrue(copy.startsWith(data))
        assertNotEquals(file, copy)
        assertContentEquals(file.readBytes(), copy.readBytes())
    }

    @Test
    fun `does not import the same file twice`() = runBlocking {
        import(source.resolve("a.txt").also { it.writeText("text") })

        val result = documents.import(source.resolve("b.txt").also { it.writeText("text") }.toString())

        assertEquals("a", assertIs<ImportResult.AlreadyImported>(result).title)
        assertEquals(1, documents.documents().size)
    }

    @Test
    fun `reports files it cannot read and stores nothing`() = runBlocking {
        val damaged = source.resolve("damaged.pdf").also { it.writeText("not a PDF") }
        val damagedDocx = source.resolve("damaged.docx").also { it.writeText("not a DOCX") }
        val unsupported = source.resolve("song.mp3").also { it.writeText("la") }
        val locked = source.resolve("locked.pdf").writePdf("secret", password = "x")

        listOf(damaged, damagedDocx, unsupported, locked, source.resolve("missing.txt")).forEach {
            assertIs<ImportResult.Failed>(documents.import(it.toString()), it.toString())
        }

        assertEquals(emptyList(), documents.documents())
        assertEquals(listOf("nexus.db"), data.walk().filter { it.isRegularFile() }.map { it.fileName.toString() }.toList())
    }

    @Test
    fun `explains that a PDF needs a password`() = runBlocking {
        val result = documents.import(source.resolve("locked.pdf").writePdf("secret", password = "x").toString())

        assertEquals(Problem.PDF_PASSWORD, assertIs<ProblemException>(assertIs<ImportResult.Failed>(result).cause).problem)
    }

    @Test
    fun `imports a scanned PDF but says that it has no text`() = runBlocking {
        val result = documents.import(source.resolve("scan.pdf").writePdf("").toString())

        assertFalse(assertIs<ImportResult.Imported>(result).hasText)
        assertEquals(1, documents.documents().single().pageCount)
    }

    @Test
    fun `finds text with its page`() = runBlocking {
        import(source.resolve("rome.pdf").writePdf("Romulus founded it", "Remus did not", title = "Rome"))

        val hit = documents.search("remus").single()

        assertEquals("Rome", hit.documentTitle)
        assertEquals(2, hit.pageNumber)
        assertEquals(1, hit.position)
        assertTrue("Remus" in hit.excerpt)
    }

    @Test
    fun `finds beginnings of words and Polish letters in any case`() = runBlocking {
        import(source.resolve("a.txt").also { it.writeText("Źródła energii odnawialnej") })

        listOf("źródła", "ŹRÓDŁA", "energ", "odnaw źród").forEach { assertEquals(1, documents.search(it).size, it) }
        assertEquals(0, documents.search("energia źródła").size)
    }

    @Test
    fun `treats search operators and punctuation as plain text`() = runBlocking {
        import(source.resolve("a.txt").also { it.writeText("cats OR dogs, not \"birds\"") })

        assertEquals(1, documents.search("cats OR dogs").size)
        assertEquals(0, documents.search("fish OR dogs").size)
        assertEquals(1, documents.search("\"birds").size)
        listOf("", "  ", "*", "\"", "-()").forEach { assertEquals(0, documents.search(it).size, it) }
    }

    @Test
    fun `deleting a document removes the copy and the search results`() = runBlocking {
        val file = source.resolve("a.txt").also { it.writeText("text") }
        import(file)
        val id = documents.documents().single().id
        val copy = Path(documents.filePath(id))

        documents.delete(id)

        assertEquals(emptyList(), documents.documents())
        assertEquals(emptyList(), documents.search("text"))
        assertFalse(copy.exists())
        assertTrue(file.exists())
        import(file)
    }

    @Test
    fun `renames and files a document`() = runBlocking {
        val topic = core.knowledge.createTopic(core.knowledge.createSubject("History"), null, "Rome")
        import(source.resolve("a.txt").also { it.writeText("text") })
        val id = documents.documents().single().id

        documents.rename(id, " Livy ")
        documents.move(id, topic)
        assertEquals("Livy" to topic, documents.documents().single().let { it.title to it.topicId })

        core.knowledge.deleteTopic(topic)
        assertNull(documents.documents().single().topicId)
    }

    private suspend fun import(file: Path) {
        assertIs<ImportResult.Imported>(documents.import(file.toString()))
    }

    private suspend fun parts(document: DocumentSummary): List<DocumentPart> = documents.parts(document.id)
}
