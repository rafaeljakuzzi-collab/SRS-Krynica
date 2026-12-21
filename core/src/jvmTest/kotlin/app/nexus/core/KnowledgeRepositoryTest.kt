package app.nexus.core

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.nexus.core.database.NexusDatabase
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.NoteFilter
import app.nexus.core.knowledge.SqlKnowledgeRepository
import app.nexus.core.knowledge.TagNameTakenException
import java.util.Properties
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalUuidApi::class)
class KnowledgeRepositoryTest {
    private var time = 1_000L
    private val clock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(time)
    }
    private lateinit var driver: SqlDriver
    private lateinit var repository: KnowledgeRepository

    @BeforeTest
    fun openDatabase() {
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") })
        NexusDatabase.Schema.create(driver)
        repository = SqlKnowledgeRepository(NexusDatabase(driver), Dispatchers.Unconfined, clock)
    }

    @AfterTest
    fun closeDatabase() = driver.close()

    @Test
    fun `creates subjects with a UUID and a trimmed name`() = runTest {
        val id = repository.createSubject("  Python ")

        assertEquals(id, Uuid.parse(id).toString())
        assertEquals(listOf(id to "Python"), repository.outline().map { it.id to it.name })
    }

    @Test
    fun `lists subjects by name ignoring case`() = runTest {
        listOf("history", "Finance", "art").forEach { repository.createSubject(it) }

        assertEquals(listOf("art", "Finance", "history"), repository.outline().map { it.name })
    }

    @Test
    fun `lists nested topics below their parent with their depth`() = runTest {
        val subject = repository.createSubject("Programming")
        val python = repository.createTopic(subject, null, "Python")
        repository.createTopic(subject, null, "Kotlin")
        repository.createTopic(subject, python, "Lists")

        val topics = repository.outline().single().topics

        assertEquals(listOf("Kotlin" to 0, "Python" to 0, "Lists" to 1), topics.map { it.name to it.depth })
    }

    @Test
    fun `rejects blank names`() = runTest {
        val subject = repository.createSubject("Programming")

        assertFailsWith<IllegalArgumentException> { repository.createSubject("  ") }
        assertFailsWith<IllegalArgumentException> { repository.createTopic(subject, null, "") }
        assertFailsWith<IllegalArgumentException> { repository.renameSubject(subject, " ") }
        assertEquals("Programming", repository.outline().single().name)
    }

    @Test
    fun `renaming raises the version and the update time`() = runTest {
        val subject = repository.createSubject("Programing")
        val topic = repository.createTopic(subject, null, "Pyton")
        time = 2_000

        repository.renameSubject(subject, "Programming")
        repository.renameTopic(topic, "Python")

        assertEquals("Programming", repository.outline().single().name)
        assertEquals("Python", repository.outline().single().topics.single().name)
        assertEquals("2|2000|1000", text("SELECT version || '|' || updated_at || '|' || created_at FROM subject"))
        assertEquals("2|2000|1000", text("SELECT version || '|' || updated_at || '|' || created_at FROM topic"))
    }

    @Test
    fun `deleting a topic removes its subtopics but keeps their notes unfiled`() = runTest {
        val subject = repository.createSubject("Programming")
        val python = repository.createTopic(subject, null, "Python")
        val lists = repository.createTopic(subject, python, "Lists")
        repository.createTopic(subject, null, "Kotlin")
        val note = repository.createNote(lists).id

        repository.deleteTopic(python)

        assertEquals(listOf("Kotlin"), repository.outline().single().topics.map { it.name })
        assertEquals(listOf(note), repository.notes(NoteFilter.Unfiled).map { it.id })
    }

    @Test
    fun `deleting a subject removes its topics but keeps their notes unfiled`() = runTest {
        val subject = repository.createSubject("Programming")
        val other = repository.createSubject("History")
        val rome = repository.createTopic(other, null, "Rome")
        val note = repository.createNote(repository.createTopic(subject, null, "Python")).id
        val romeNote = repository.createNote(rome).id

        repository.deleteSubject(subject)

        assertEquals(listOf("History"), repository.outline().map { it.name })
        assertEquals(listOf(note), repository.notes(NoteFilter.Unfiled).map { it.id })
        assertEquals(listOf(romeNote), repository.notes(NoteFilter.InTopic(rome)).map { it.id })
        assertEquals("2", text("SELECT count(*) FROM subject"), "the deleted row stays for sync")
    }

    @Test
    fun `saves note text and lists the newest change first`() = runTest {
        val first = repository.createNote(null).id
        time = 2_000
        val second = repository.createNote(null).id
        time = 3_000

        repository.updateNote(first, "Lists", "Ordered\ncollections")

        val saved = checkNotNull(repository.note(first))
        assertEquals("Lists" to "Ordered\ncollections", saved.title to saved.body)
        assertEquals(listOf(first, second), repository.notes(NoteFilter.All).map { it.id })
    }

    @Test
    fun `filters notes by subject and topic`() = runTest {
        val subject = repository.createSubject("Programming")
        val python = repository.createTopic(subject, null, "Python")
        val lists = repository.createTopic(subject, python, "Lists")
        val pythonNote = repository.createNote(python).id
        val listsNote = repository.createNote(lists).id
        repository.createNote(null)

        assertEquals(setOf(pythonNote, listsNote), ids(NoteFilter.InSubject(subject)))
        assertEquals(setOf(pythonNote), ids(NoteFilter.InTopic(python)))
    }

    @Test
    fun `moves a note between topics`() = runTest {
        val topic = repository.createTopic(repository.createSubject("Programming"), null, "Python")
        val note = repository.createNote(null).id

        repository.moveNote(note, topic)
        assertEquals(setOf(note), ids(NoteFilter.InTopic(topic)))

        repository.moveNote(note, null)
        assertEquals(setOf(note), ids(NoteFilter.Unfiled))
    }

    @Test
    fun `a deleted note disappears from lists and tag counts`() = runTest {
        val note = repository.createNote(null).id
        repository.setNoteTags(note, listOf("exam"))

        repository.deleteNote(note)

        assertNull(repository.note(note))
        assertEquals(emptySet(), ids(NoteFilter.All))
        assertEquals(0, repository.tags().single().noteCount)
        assertEquals("1", text("SELECT count(*) FROM note"), "the deleted row stays for sync")
    }

    @Test
    fun `reports a change to a note that no longer exists`() = runTest {
        val note = repository.createNote(null).id
        repository.deleteNote(note)

        assertFailsWith<NoSuchElementException> { repository.updateNote(note, "Lost", "text") }
    }

    @Test
    fun `reuses a tag that differs only in case`() = runTest {
        val first = repository.createNote(null).id
        val second = repository.createNote(null).id

        repository.setNoteTags(first, listOf(" Źródła ", "źródła", ""))
        repository.setNoteTags(second, listOf("ŹRÓDŁA"))

        val tag = repository.tags().single()
        assertEquals("Źródła" to 2L, tag.name to tag.noteCount)
        assertEquals(setOf(first, second), ids(NoteFilter.WithTag(tag.id)))
    }

    @Test
    fun `replaces the tags of a note and can add one back`() = runTest {
        val note = repository.createNote(null).id
        repository.setNoteTags(note, listOf("a", "b"))

        repository.setNoteTags(note, listOf("b", "c"))
        assertEquals(listOf("b", "c"), checkNotNull(repository.note(note)).tags)

        repository.setNoteTags(note, listOf("a"))
        assertEquals(listOf("a"), checkNotNull(repository.note(note)).tags)
        assertEquals(listOf("a"), repository.notes(NoteFilter.All).single().tags)
    }

    @Test
    fun `renames a tag but not to the name of another tag`() = runTest {
        repository.setNoteTags(repository.createNote(null).id, listOf("exam", "home"))
        val exam = repository.tags().single { it.name == "exam" }.id

        repository.renameTag(exam, "Exam")
        assertFailsWith<TagNameTakenException> { repository.renameTag(exam, "HOME") }

        assertEquals(listOf("Exam", "home"), repository.tags().map { it.name })
    }

    @Test
    fun `deleting a tag keeps the note`() = runTest {
        val note = repository.createNote(null).id
        repository.setNoteTags(note, listOf("exam"))

        repository.deleteTag(repository.tags().single().id)

        assertEquals(emptyList(), checkNotNull(repository.note(note)).tags)
        assertEquals(emptyList(), repository.tags())
    }

    private suspend fun ids(filter: NoteFilter): Set<String> = repository.notes(filter).map { it.id }.toSet()

    private fun text(sql: String): String? = driver.executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
            cursor.next()
            QueryResult.Value(cursor.getString(0))
        },
        parameters = 0,
    ).value
}
