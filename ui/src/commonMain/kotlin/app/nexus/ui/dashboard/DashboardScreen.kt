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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.core.dashboard.DashboardSummary
import app.nexus.ui.language.LocalStrings
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

private sealed interface DashboardState {
    data object Loading : DashboardState
    data class Loaded(val summary: DashboardSummary) : DashboardState
    data class Failed(val cause: Throwable) : DashboardState
}

@Composable
internal fun DashboardScreen(repository: DashboardRepository, onReview: () -> Unit) {
    var state by remember { mutableStateOf<DashboardState>(DashboardState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(repository, attempt) {
        state = try {
            DashboardState.Loaded(repository.loadSummary(Clock.System.now()))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            DashboardState.Failed(failure)
        }
    }

    when (val current = state) {
        DashboardState.Loading -> Text(LocalStrings.current.loading, color = MaterialTheme.colorScheme.onSurfaceVariant)
        is DashboardState.Loaded -> Summary(current.summary, onReview)
        is DashboardState.Failed -> LoadFailure(current.cause, onRetry = { attempt++ })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(summary: DashboardSummary, onReview: () -> Unit) {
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
            Muted(strings.plannedFor(6))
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
private fun DashboardCard(modifier: Modifier, content: @Composable () -> Unit) {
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

@Composable
private fun LoadFailure(cause: Throwable, onRetry: () -> Unit) {
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(strings.dashboardFailed(cause), color = MaterialTheme.colorScheme.error)
        Button(onClick = onRetry) { Text(strings.tryAgain) }
    }
}
