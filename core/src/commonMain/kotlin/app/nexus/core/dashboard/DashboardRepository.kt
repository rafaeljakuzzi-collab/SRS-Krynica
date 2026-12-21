package app.nexus.core.dashboard

import kotlin.time.Instant

data class DashboardSummary(
    val subjects: Long,
    val notes: Long,
    val documents: Long,
    val flashcards: Long,
    val reviewsDue: Long,
)

fun interface DashboardRepository {
    suspend fun loadSummary(now: Instant): DashboardSummary
}
