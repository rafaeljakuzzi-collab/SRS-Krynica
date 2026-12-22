package app.nexus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.ui.assistant.AssistantScreen
import app.nexus.ui.assistant.AssistantStore
import app.nexus.ui.components.ErrorBanner
import app.nexus.ui.components.SystemBackHandler
import app.nexus.ui.dashboard.DashboardScreen
import app.nexus.ui.documents.DocumentsScreen
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.knowledge.KnowledgeScreen
import app.nexus.ui.knowledge.KnowledgeStore
import app.nexus.ui.language.LanguagePicker
import app.nexus.ui.language.LanguageStore
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.learn.LearnScreen
import app.nexus.ui.learn.LearnStore
import app.nexus.ui.navigation.BottomBar
import app.nexus.ui.navigation.Destination
import app.nexus.ui.navigation.Sidebar
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.ReviewScreen
import app.nexus.ui.review.StudyStore
import app.nexus.ui.theme.NexusTheme

private val ExpandedSidebarMinWidth = 720.dp

/** Wider than a phone held upright, and narrower than the smallest window on Windows. */
private val SidebarMinWidth = 460.dp

/** [assistant] is null where AI is not available. */
@Composable
fun NexusApp(
    language: LanguageStore,
    dashboard: DashboardRepository,
    knowledge: KnowledgeStore,
    documents: DocumentsStore,
    study: StudyStore,
    cards: CardsStore,
    learn: LearnStore,
    assistant: AssistantStore?,
    files: PlatformFiles,
) {
    var destination by rememberSaveable { mutableStateOf(Destination.Dashboard) }
    val destinations = Destination.entries.filter { it != Destination.Assistant || assistant != null }
    SystemBackHandler(enabled = destination != Destination.Dashboard) { destination = Destination.Dashboard }

    val chosenLanguage = language.language
    CompositionLocalProvider(LocalStrings provides language.strings) {
        NexusTheme {
            BoxWithConstraints(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(),
            ) {
                // Waits for the stored choice, so that the texts do not change right after the start.
                if (chosenLanguage != null) {
                    val hasSidebar = maxWidth >= SidebarMinWidth
                    val expanded = maxWidth >= ExpandedSidebarMinWidth
                    val languagePicker: @Composable (Boolean) -> Unit = { showName ->
                        LanguagePicker(chosenLanguage, showName, onChoose = { language.choose(it) })
                    }
                    Row(Modifier.fillMaxSize()) {
                        if (hasSidebar) {
                            Sidebar(
                                destinations = destinations,
                                selected = destination,
                                expanded = expanded,
                                onSelect = { destination = it },
                                footer = { languagePicker(expanded) },
                            )
                        }
                        Column(Modifier.weight(1f).fillMaxHeight()) {
                            language.error?.let { ErrorBanner(it, onDismiss = language::dismissError) }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                when (destination) {
                                    Destination.Dashboard -> ScrollingScreen(destination, expanded) {
                                        DashboardScreen(
                                            repository = dashboard,
                                            progress = learn.progress,
                                            onReview = { destination = Destination.Review },
                                            onLearn = { destination = Destination.Learn },
                                        )
                                        if (!hasSidebar) languagePicker(true)
                                    }
                                    Destination.KnowledgeBase -> KnowledgeScreen(knowledge)
                                    Destination.Documents -> DocumentsScreen(documents, files)
                                    Destination.Review -> ReviewScreen(study, cards, files)
                                    Destination.Assistant -> if (assistant != null) {
                                        AssistantScreen(
                                            store = assistant,
                                            onOpenSource = {
                                                documents.open(it.documentId, it.position)
                                                destination = Destination.Documents
                                            },
                                        )
                                    }
                                    Destination.Learn -> LearnScreen(learn)
                                }
                            }
                            // The keyboard leaves little room, which the text being written needs more.
                            val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                            if (!hasSidebar && !keyboardOpen) {
                                BottomBar(destinations, destination, onSelect = { destination = it })
                            }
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
            text = LocalStrings.current.label(destination),
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = LocalStrings.current.description(destination),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
