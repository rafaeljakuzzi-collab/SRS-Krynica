package app.nexus.core.dashboard

import kotlin.time.Instant

data class DashboardSummary(
    val subjects: Long,
    val notes: Long,
    val documents: Long,
    val flashcards: Long,
    val reviewsDue: Long,
    val reviewsToday: Long,
    /** Days in a row with a review, an answered question or a finished lesson. Today only counts once it has one, and does not break the streak before that. */
    val streakDays: Int,
    /** Reviews for each of the next 7 days. The first number is today and includes overdue cards. */
    val upcomingReviews: List<Long>,
)

fun interface DashboardRepository {
    suspend fun loadSummary(now: Instant): DashboardSummary
}
