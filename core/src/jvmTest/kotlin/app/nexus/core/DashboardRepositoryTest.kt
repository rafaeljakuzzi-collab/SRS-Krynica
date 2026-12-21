package app.nexus.core

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.nexus.core.dashboard.DashboardSummary
import app.nexus.core.dashboard.SqlDashboardRepository
import app.nexus.core.database.NexusDatabase
import java.util.Properties
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class DashboardRepositoryTest {
    private val now = Instant.fromEpochMilliseconds(1_000)
    private lateinit var driver: SqlDriver

    @BeforeTest
    fun openDatabase() {
        val properties = Properties().apply { put("foreign_keys", "true") }
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, properties)
        NexusDatabase.Schema.create(driver)
    }

    @AfterTest
    fun closeDatabase() = driver.close()

    @Test
    fun `an empty database has nothing to show`() = runTest {
        assertEquals(DashboardSummary(0, 0, 0, 0, 0), summary())
    }

    @Test
    fun `counts stored items`() = runTest {
        insert("subject", "'s1'", "name", "'Python'")
        insert("note", "'n1'", "title, body", "'Lists', ''")
        insert("document", "'d1'", "title, file_name, media_type, storage_path", "'A', 'a.pdf', 'application/pdf', 'a'")
        insertCard("c1", dueAt = 5_000)

        assertEquals(DashboardSummary(subjects = 1, notes = 1, documents = 1, flashcards = 1, reviewsDue = 0), summary())
    }

    @Test
    fun `counts cards due now or earlier as due`() = runTest {
        insertCard("overdue", dueAt = 1)
        insertCard("due-now", dueAt = 1_000)
        insertCard("later", dueAt = 1_001)

        assertEquals(2, summary().reviewsDue)
    }

    @Test
    fun `does not count suspended cards as due`() = runTest {
        insertCard("suspended", dueAt = 1)
        driver.execute(null, "UPDATE flashcard SET is_suspended = 1", 0)

        assertEquals(0, summary().reviewsDue)
        assertEquals(1, summary().flashcards)
    }

    @Test
    fun `ignores deleted items`() = runTest {
        insert("subject", "'s1'", "name", "'Python'")
        insertCard("c1", dueAt = 1)
        driver.execute(null, "UPDATE subject SET deleted_at = 2", 0)
        driver.execute(null, "UPDATE flashcard SET deleted_at = 2", 0)

        assertEquals(DashboardSummary(0, 0, 0, 0, 0), summary())
    }

    @Test
    fun `rejects a topic without a subject`() {
        assertFailsWith<Exception> { insert("topic", "'t1'", "subject_id, name", "'missing', 'Lists'") }
    }

    private suspend fun TestScope.summary(): DashboardSummary =
        SqlDashboardRepository(NexusDatabase(driver), StandardTestDispatcher(testScheduler)).loadSummary(now)

    private fun insertCard(id: String, dueAt: Long) =
        insert("flashcard", "'$id'", "card_type, front, back, due_at", "'BASIC', 'Q', 'A', $dueAt")

    private fun insert(table: String, id: String, columns: String, values: String) {
        driver.execute(
            null,
            "INSERT INTO $table(id, created_at, updated_at, $columns) VALUES ($id, 1, 1, $values)",
            0,
        )
    }
}
