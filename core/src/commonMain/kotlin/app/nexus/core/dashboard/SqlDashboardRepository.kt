package app.nexus.core.dashboard

import app.nexus.core.database.NexusDatabase
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal class SqlDashboardRepository(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
) : DashboardRepository {
    override suspend fun loadSummary(now: Instant): DashboardSummary = withContext(ioDispatcher) {
        val counts = database.dashboardQueries.dashboardCounts(now.toEpochMilliseconds()).executeAsOne()
        DashboardSummary(
            subjects = counts.subjects,
            notes = counts.notes,
            documents = counts.documents,
            flashcards = counts.flashcards,
            reviewsDue = counts.reviews_due,
        )
    }
}
