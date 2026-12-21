package app.nexus.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.core.dashboard.DashboardSummary
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

private sealed interface DashboardState {
    data object Loading : DashboardState
    data class Loaded(val summary: DashboardSummary) : DashboardState
    data class Failed(val reason: String) : DashboardState
}

private val PlannedCards = listOf(
    "Daily progress and streak" to "Phase 4",
    "Upcoming reviews" to "Phase 4",
    "Weak areas and achievements" to "Phase 6",
)

@Composable
internal fun DashboardScreen(repository: DashboardRepository) {
    var state by remember { mutableStateOf<DashboardState>(DashboardState.Loading) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(repository, attempt) {
        state = try {
            DashboardState.Loaded(repository.loadSummary(Clock.System.now()))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            DashboardState.Failed(failure.message ?: failure.toString())
        }
    }

    when (val current = state) {
        DashboardState.Loading -> Text("Loading…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        is DashboardState.Loaded -> Summary(current.summary)
        is DashboardState.Failed -> LoadFailure(current.reason, onRetry = { attempt++ })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(summary: DashboardSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        DashboardCard(Modifier.fillMaxWidth()) {
            Muted("Reviews due")
            Number(summary.reviewsDue)
            Muted(if (summary.flashcards == 0L) "You have no flashcards yet." else "Cards ready to review now.")
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            maxItemsInEachRow = 4,
        ) {
            StatCard("Subjects", summary.subjects, Modifier.weight(1f))
            StatCard("Notes", summary.notes, Modifier.weight(1f))
            StatCard("Documents", summary.documents, Modifier.weight(1f))
            StatCard("Flashcards", summary.flashcards, Modifier.weight(1f))
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PlannedCards.forEach { (title, phase) ->
                DashboardCard(Modifier.weight(1f).widthIn(min = 220.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Muted("Planned for $phase")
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
private fun LoadFailure(reason: String, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("The dashboard could not be loaded: $reason", color = MaterialTheme.colorScheme.error)
        Button(onClick = onRetry) { Text("Try again") }
    }
}
