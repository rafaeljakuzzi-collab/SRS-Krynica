package app.nexus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.ui.dashboard.DashboardScreen
import app.nexus.ui.documents.DocumentsScreen
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.knowledge.KnowledgeScreen
import app.nexus.ui.knowledge.KnowledgeStore
import app.nexus.ui.navigation.Destination
import app.nexus.ui.navigation.Sidebar
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.ReviewScreen
import app.nexus.ui.review.StudyStore
import app.nexus.ui.theme.NexusTheme

private val ExpandedSidebarMinWidth = 720.dp

@Composable
fun NexusApp(
    dashboard: DashboardRepository,
    knowledge: KnowledgeStore,
    documents: DocumentsStore,
    study: StudyStore,
    cards: CardsStore,
    files: PlatformFiles?,
) {
    var destination by rememberSaveable { mutableStateOf(Destination.Dashboard) }

    NexusTheme {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
        ) {
            val expanded = maxWidth >= ExpandedSidebarMinWidth
            Row(Modifier.fillMaxSize()) {
                Sidebar(destination, expanded, onSelect = { destination = it })
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when (destination) {
                        Destination.Dashboard -> ScrollingScreen(destination, expanded) {
                            DashboardScreen(dashboard, onReview = { destination = Destination.Review })
                        }
                        Destination.KnowledgeBase -> KnowledgeScreen(knowledge)
                        Destination.Documents -> DocumentsScreen(documents, files)
                        Destination.Review -> ReviewScreen(study, cards, files)
                        else -> ScrollingScreen(destination, expanded) {
                            destination.plannedPhase?.let { PlannedNotice(it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrollingScreen(destination: Destination, expanded: Boolean, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(if (expanded) 32.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        ScreenHeader(destination)
        content()
    }
}

@Composable
private fun ScreenHeader(destination: Destination) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = destination.label,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = destination.description,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun PlannedNotice(phase: Int) {
    Text(
        text = "Planned for Phase $phase",
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleMedium,
    )
}
