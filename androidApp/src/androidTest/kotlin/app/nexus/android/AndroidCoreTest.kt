package app.nexus.android

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.UnsupportedDatabaseVersionException
import app.nexus.core.database.NexusDatabase
import app.nexus.core.documents.ImportResult
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Rating
import app.nexus.core.knowledge.NoteFilter
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.core.openNexusCore
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith

/** Android has its own SQLite, XML reader and PDF reader, so what depends on them is tested on a device as well. */
@RunWith(AndroidJUnit4::class)
class AndroidCoreTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseFile: File = context.getDatabasePath(DATABASE)
    private val source = File(context.cacheDir, "source")

    @BeforeTest
    @AfterTest
    fun deleteFiles() {
        databaseFile.parentFile?.listFiles()?.forEach { it.delete() }
        context.filesDir.listFiles()?.forEach { it.deleteRecursively() }
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        source.mkdirs()
    }

    @Test
    fun migratesEveryOlderVersionAfterABackup() {
        open().close()
        val newSchema = inspect { it.strings(SCHEMA) }
        val current = NexusDatabase.Schema.version

        for (oldVersion in 2 until current) {
            deleteFiles()
            createOldDatabase(oldVersion)

            open().close()

            assertEquals(newSchema, inspect { it.strings(SCHEMA) }, "from version $oldVersion")
            assertEquals(listOf("Python"), inspect { it.strings("SELECT name FROM subject") })
            assertEquals(current.toInt(), inspect { it.version })
            val backup = assertNotNull(databaseFile.parentFile?.listFiles()).single { it.name.endsWith(".bak") }
            assertTrue(backup.name.startsWith("$DATABASE.v$oldVersion-"), backup.name)
            assertEquals(oldVersion.toInt(), inspect(backup) { it.version })
            assertEquals(listOf("Python"), inspect(backup) { it.strings("SELECT name FROM subject") })
        }
    }

    @Test
    fun leavesTheDatabaseUnchangedWhenAMigrationFails() {
        createOldDatabase(version = 2)
        // A table with a name that a later migration needs makes that migration fail part-way.
        inspect { it.execSQL("CREATE TABLE sync_event (id TEXT)") }

        assertFailsWith<Exception> { open() }

        assertEquals(2, inspect { it.version })
        assertFalse("flashcard" in inspect { it.strings("SELECT name FROM sqlite_master") })
        assertEquals(listOf("Python"), inspect { it.strings("SELECT name FROM subject") })
    }

    @Test
    fun refusesADatabaseFromANewerVersion() {
        open().close()
        inspect { it.version = 999 }

        assertFailsWith<UnsupportedDatabaseVersionException> { open() }

        assertEquals(999, inspect { it.version })
    }

    @Test
    fun keepsNotesAndReviewsWhenReopened() = runBlocking {
        val card = open().use { core ->
            val topic = core.knowledge.createTopic(core.knowledge.createSubject("Historia"), null, "Rzym")
            core.knowledge.updateNote(core.knowledge.createNote(topic).id, "Źródła", "Zażółć gęślą jaźń")
            val id = core.flashcards.create(CardContent(CardType.BASIC, "Q", "A"), topic)
            core.flashcards.answer(id, Rating.EASY, Clock.System.now(), 1.seconds)
            id
        }

        open().use { core ->
            assertEquals(listOf("Źródła"), core.knowledge.notes(NoteFilter.All).map { it.title })
            assertEquals(1, core.dashboard.loadSummary(Clock.System.now()).reviewsToday)
            assertEquals(listOf(Rating.EASY), core.flashcards.reviews(card).map { it.rating })
        }
    }

    /** The ratings and intervals come from the tests that the FSRS project publishes with its library. */
    @Test
    fun givesTheReferenceIntervalsOfFsrs() = runBlocking {
        val ratings = List(6) { Rating.GOOD } + List(2) { Rating.AGAIN } + List(5) { Rating.GOOD }
        var reviewedAt = Instant.parse("2022-11-29T12:30:00Z")

        val days = open().use { core ->
            val id = core.flashcards.create(CardContent(CardType.BASIC, "Q", "A"), null)
            ratings.map { rating ->
                core.flashcards.answer(id, rating, reviewedAt, 1.seconds)
                val dueAt = assertNotNull(core.flashcards.card(id)).dueAt
                (dueAt - reviewedAt).inWholeDays.also { reviewedAt = dueAt }
            }
        }

        assertEquals(listOf<Long>(0, 4, 14, 45, 135, 372, 0, 0, 2, 5, 10, 20, 40), days)
    }

    @Test
    fun importsTextAndWordFilesAndFindsWords() = runBlocking {
        val text = source.resolve("a.txt").also { it.writeText("Zażółć gęślą JAŹŃ") }
        val word = writeDocx("<w:p><w:r><w:t>Romulus</w:t><w:tab/><w:t>Remus</w:t></w:r></w:p>")

        open().use { core ->
            listOf(text, word).forEach { assertIs<ImportResult.Imported>(core.documents.import(it.path)) }

            assertEquals("a", core.documents.search("jaźń").single().documentTitle)
            assertEquals("Romulus\tRemus\n", core.documents.parts(core.documents.search("remus").single().documentId).single().text)
        }
    }

    @Test
    fun refusesAWordFileWithADoctype() = runBlocking {
        val file = writeDocx("<w:p><w:t>&e;</w:t></w:p>", doctype = """<!DOCTYPE x [<!ENTITY e "expanded">]>""")

        val result = open().use { it.documents.import(file.path) }

        assertEquals(Problem.DOCX_DAMAGED, assertIs<ProblemException>(assertIs<ImportResult.Failed>(result).cause).problem)
    }

    @Test
    fun readsPdfPagesWhereAndroidCan() = runBlocking {
        val file = source.resolve("rome.pdf").also { writePdf(it, "Romulus", "Remus") }

        open().use { core ->
            val result = core.documents.import(file.path)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                assertIs<ImportResult.Imported>(result)
                val parts = core.documents.parts(core.documents.documents().single().id)
                assertEquals(listOf(1L to "Romulus", 2L to "Remus"), parts.map { it.pageNumber to it.text.trim() })
            } else {
                val cause = assertIs<ProblemException>(assertIs<ImportResult.Failed>(result).cause)
                assertEquals(Problem.PDF_NOT_ON_THIS_ANDROID, cause.problem)
            }
            assertEquals(emptyList(), context.cacheDir.listFiles { it.extension == "pdf" }?.toList())
        }
    }

    @Test
    fun reportsADamagedPdf() = runBlocking {
        val file = source.resolve("bad.pdf").also { it.writeText("not a PDF") }

        val result = open().use { it.documents.import(file.path) }

        assertIs<ProblemException>(assertIs<ImportResult.Failed>(result).cause)
        Unit
    }

    @Test
    fun keepsACopyOfTheImageOnACard() = runBlocking {
        val image = source.resolve("map.png")
        image.outputStream().use { Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }

        open().use { core ->
            val id = core.flashcards.create(CardContent(CardType.IMAGE, "?", "Poland", imagePath = image.path), null)

            val copy = File(assertNotNull(core.flashcards.card(id)?.content?.imagePath))
            assertTrue(copy.startsWith(context.filesDir), copy.path)
            assertContentEquals(image.readBytes(), copy.readBytes())
        }
    }

    @Test
    fun storesLessonsAndProgress() = runBlocking {
        open().use { core ->
            val question = LessonQuestion(QuestionContent(QuestionType.OPEN, Skill.APPLICATION, "P", "A"))
            val id = core.lessons.create(LessonContent("Lesson", "Text", listOf(question)), null)

            assertEquals(question.content, core.lessons.lesson(id)?.questions?.single()?.content)
            assertEquals(0, core.progress.load(Clock.System.now()).xp)
        }
    }

    private fun open() = openNexusCore(context, DATABASE)

    private fun createOldDatabase(version: Long) {
        inspect(create = true) { it.version = 1 }
        // The driver runs the migrations from 1 up to the old version.
        val driver = AndroidSqliteDriver(
            schema = object : SqlSchema<QueryResult.Value<Unit>> by NexusDatabase.Schema {
                override val version: Long = version
            },
            context = context,
            name = DATABASE,
        )
        driver.execute(null, "INSERT INTO subject(id, name, created_at, updated_at) VALUES ('s1', 'Python', 1, 1)", 0)
        driver.close()
    }

    private fun <T> inspect(file: File = databaseFile, create: Boolean = false, block: (SQLiteDatabase) -> T): T {
        file.parentFile?.mkdirs()
        val flags = SQLiteDatabase.OPEN_READWRITE or if (create) SQLiteDatabase.CREATE_IF_NECESSARY else 0
        return SQLiteDatabase.openDatabase(file.path, null, flags).use(block)
    }

    private fun SQLiteDatabase.strings(sql: String): List<String> =
        rawQuery(sql, null).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }

    private fun writeDocx(body: String, doctype: String = ""): File = source.resolve("rome.docx").also { file ->
        ZipOutputStream(file.outputStream()).use {
            it.putNextEntry(ZipEntry("word/document.xml"))
            it.write("""$doctype<w:document xmlns:w="w"><w:body>$body</w:body></w:document>""".toByteArray())
        }
    }

    private fun writePdf(file: File, vararg pages: String) {
        val document = PdfDocument()
        pages.forEachIndexed { index, text ->
            val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
            page.canvas.drawText(text, 72f, 72f, Paint().apply { textSize = 14f })
            document.finishPage(page)
        }
        file.outputStream().use(document::writeTo)
        document.close()
    }

    private companion object {
        const val DATABASE = "test.db"
        const val SCHEMA = "SELECT sql FROM sqlite_master WHERE sql IS NOT NULL ORDER BY type, name"
    }
}
