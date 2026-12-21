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
    private val dayMs = 86_400_000L
    private val emptySummary = DashboardSummary(0, 0, 0, 0, 0, 0, 0, List(7) { 0L })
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
        assertEquals(emptySummary, summary())
    }

    @Test
    fun `counts stored items`() = runTest {
        insert("subject", "'s1'", "name", "'Python'")
        insert("note", "'n1'", "title, body", "'Lists', ''")
        insert("document", "'d1'", "title, file_name, media_type, storage_path", "'A', 'a.pdf', 'application/pdf', 'a'")
        insertCard("c1", dueAt = 5_000)

        assertEquals(listOf<Long>(1, 1, 1, 1, 0), summary().run { listOf(subjects, notes, documents, flashcards, reviewsDue) })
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

        assertEquals(emptySummary, summary())
    }

    @Test
    fun `counts upcoming reviews by day, with overdue cards today`() = runTest {
        insertCard("overdue", dueAt = -5 * dayMs)
        insertCard("tomorrow", dueAt = dayMs)
        insertCard("last-shown", dueAt = 7 * dayMs - 1)
        insertCard("too-far", dueAt = 7 * dayMs)

        assertEquals(listOf<Long>(1, 1, 0, 0, 0, 0, 1), summary().upcomingReviews)
    }

    @Test
    fun `counts today's reviews and the days in a row`() = runTest {
        insertCard("c1", dueAt = 1)
        listOf(0L, 2L, 3L, 3L, 4L).forEachIndexed { index, day -> insertReview("r$index", at = day * dayMs) }

        val onDay4 = summary(Instant.fromEpochMilliseconds(4 * dayMs + 5))
        assertEquals(1L to 3, onDay4.reviewsToday to onDay4.streakDays)
        val nextMorning = summary(Instant.fromEpochMilliseconds(5 * dayMs))
        assertEquals(0L to 3, nextMorning.reviewsToday to nextMorning.streakDays)
        assertEquals(0, summary(Instant.fromEpochMilliseconds(6 * dayMs)).streakDays)
    }

    private fun insertReview(id: String, at: Long) = driver.execute(
        null,
        "INSERT INTO review(id, flashcard_id, rating, reviewed_at, created_at) VALUES ('$id', 'c1', 'GOOD', $at, $at)",
        0,
    )

    @Test
    fun `rejects a topic without a subject`() {
        assertFailsWith<Exception> { insert("topic", "'t1'", "subject_id, name", "'missing', 'Lists'") }
    }

    private suspend fun TestScope.summary(at: Instant = now): DashboardSummary =
        SqlDashboardRepository(NexusDatabase(driver), StandardTestDispatcher(testScheduler)) { it.toEpochMilliseconds().floorDiv(dayMs) }
            .loadSummary(at)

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
