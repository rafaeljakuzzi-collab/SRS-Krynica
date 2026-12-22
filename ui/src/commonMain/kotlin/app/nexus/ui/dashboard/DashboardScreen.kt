package app.nexus.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.core.dashboard.DashboardSummary
import app.nexus.core.progress.LearningProgress
import app.nexus.core.progress.ProgressRepository
import app.nexus.ui.components.LoadedContent
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.learn.WeakAreas
import kotlin.time.Clock

private data class DashboardContent(val summary: DashboardSummary, val progress: LearningProgress)

@Composable
internal fun DashboardScreen(
    repository: DashboardRepository,
    progress: ProgressRepository,
    onReview: () -> Unit,
    onLearn: () -> Unit,
) {
    LoadedContent(
        load = { Clock.System.now().let { DashboardContent(repository.loadSummary(it), progress.load(it)) } },
        describeFailure = LocalStrings.current::dashboardFailed,
    ) { Summary(it.summary, it.progress, onReview, onLearn) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(summary: DashboardSummary, progress: LearningProgress, onReview: () -> Unit, onLearn: () -> Unit) {
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        DashboardCard(Modifier.fillMaxWidth()) {
            Muted(strings.reviewsDue)
            Number(summary.reviewsDue)
            Muted(if (summary.flashcards == 0L) strings.noFlashcards else strings.cardsReady)
            if (summary.reviewsDue > 0) Button(onClick = onReview) { Text(strings.reviewNow) }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatCard(strings.reviewsToday, summary.reviewsToday, Modifier.weight(1f))
            StatCard(strings.daysInARow, summary.streakDays.toLong(), Modifier.weight(1f))
            StatCard(strings.points, progress.xp, Modifier.weight(1f))
        }
        UpcomingReviews(summary.upcomingReviews)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            maxItemsInEachRow = 4,
        ) {
            StatCard(strings.subjects, summary.subjects, Modifier.weight(1f))
            StatCard(strings.notes, summary.notes, Modifier.weight(1f))
            StatCard(strings.documents, summary.documents, Modifier.weight(1f))
            StatCard(strings.flashcards, summary.flashcards, Modifier.weight(1f))
        }
        DashboardCard(Modifier.fillMaxWidth()) {
            Text(strings.weakAreas, style = MaterialTheme.typography.titleMedium)
            WeakAreas(progress.weakAreas)
            TextButton(onClick = onLearn) { Text(strings.goToLessons) }
        }
    }
}

@Composable
private fun UpcomingReviews(countsByDay: List<Long>) {
    val strings = LocalStrings.current
    DashboardCard(Modifier.fillMaxWidth()) {
        Text(strings.upcomingReviews, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth()) {
            countsByDay.forEachIndexed { day, count ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(count.toString(), style = MaterialTheme.typography.titleLarge)
                    Muted(strings.upcomingDay(day))
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, count: Long, modifier: Modifier) {
    DashboardCard(modifier.widthIn(min = 130.dp)) {
        Muted(label)
        Number(count)
    }
}

@Composable
internal fun DashboardCard(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
private fun Number(value: Long) {
    Text(value.toString(), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Muted(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}
