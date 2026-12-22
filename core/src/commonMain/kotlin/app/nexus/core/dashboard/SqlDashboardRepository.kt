package app.nexus.core.dashboard

import app.nexus.core.database.NexusDatabase
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private const val UPCOMING_DAYS = 7

/** [dayOf] numbers the user's days, so that consecutive days have consecutive numbers. */
internal class SqlDashboardRepository(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val dayOf: (Instant) -> Long,
) : DashboardRepository {
    private val queries = database.dashboardQueries

    override suspend fun loadSummary(now: Instant): DashboardSummary = withContext(ioDispatcher) {
        database.transactionWithResult {
            val counts = queries.dashboardCounts(now.toEpochMilliseconds()).executeAsOne()
            val today = dayOf(now)
            DashboardSummary(
                subjects = counts.subjects,
                notes = counts.notes,
                documents = counts.documents,
                flashcards = counts.flashcards,
                reviewsDue = counts.reviews_due,
                reviewsToday = queries.reviewTimes().executeAsList().count { dayOfMs(it) == today }.toLong(),
                streakDays = streak(queries.learningTimes().executeAsList().map(::dayOfMs).toSet(), today),
                upcomingReviews = upcomingReviews(now, today),
            )
        }
    }

    private fun upcomingReviews(now: Instant, today: Long): List<Long> {
        // One day more than shown, because the limit is a time and not the end of a day.
        val until = (now + (UPCOMING_DAYS + 1).days).toEpochMilliseconds()
        val byDay = queries.dueTimes(until).executeAsList()
            .groupingBy { maxOf(dayOfMs(checkNotNull(it.due_at)) - today, 0) }
            .eachCount()
        return List(UPCOMING_DAYS) { (byDay[it.toLong()] ?: 0).toLong() }
    }

    private fun dayOfMs(epochMs: Long): Long = dayOf(Instant.fromEpochMilliseconds(epochMs))
}

internal fun streak(learningDays: Set<Long>, today: Long): Int {
    val lastDay = if (today in learningDays) today else today - 1
    return generateSequence(lastDay) { it - 1 }.takeWhile { it in learningDays }.count()
}
