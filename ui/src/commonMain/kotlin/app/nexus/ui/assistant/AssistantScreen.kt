package app.nexus.ui.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexus.core.ai.AnswerSource
import app.nexus.ui.components.ErrorBanner
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.Muted

private enum class AssistantTab { Ask, Create, Settings }

@Composable
internal fun AssistantScreen(store: AssistantStore, onOpenSource: (AnswerSource) -> Unit) {
    val strings = LocalStrings.current
    val settings = store.settings
    LaunchedEffect(store) { store.refresh() }

    Column(Modifier.fillMaxSize()) {
        store.error?.let { ErrorBanner(it, onDismiss = store::dismissError) }
        if (settings == null) return@Column
        // Without a model the other tabs cannot do anything yet.
        var selected by rememberSaveable {
            mutableStateOf(if (settings.chatModel == null) AssistantTab.Settings else AssistantTab.Ask)
        }
        PrimaryTabRow(selected.ordinal, containerColor = MaterialTheme.colorScheme.background) {
            AssistantTab.entries.forEach { tab ->
                val label = when (tab) {
                    AssistantTab.Ask -> strings.ask
                    AssistantTab.Create -> strings.create
                    AssistantTab.Settings -> strings.settings
                }
                Tab(selected = tab == selected, onClick = { selected = tab }, text = { Text(label) })
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            when (selected) {
                AssistantTab.Ask -> AskPane(store, onOpenSource)
                AssistantTab.Create -> ScrollingPane { CreatePane(store) }
                AssistantTab.Settings -> ScrollingPane { AiSettingsPane(store, settings) }
            }
        }
    }
}

@Composable
internal fun ScrollingPane(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { content() }
    }
}

/** Shown while the model works, with a way to stop it. */
@Composable
internal fun WorkingRow(progress: Progress?, onStop: () -> Unit, describeProgress: (Progress) -> String) {
    val strings = LocalStrings.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Muted(progress?.takeIf { it.total > 1 }?.let(describeProgress) ?: strings.modelWorking, Modifier.weight(1f))
        TextButton(onClick = onStop) { Text(strings.stop) }
    }
}
