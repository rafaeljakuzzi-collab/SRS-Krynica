package app.nexus.ui.learn

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.nexus.ui.components.ErrorBanner
import app.nexus.ui.language.LocalStrings

private enum class LearnTab { Lessons, Exams, Progress }

@Composable
internal fun LearnScreen(store: LearnStore) {
    val strings = LocalStrings.current
    var selected by rememberSaveable { mutableStateOf(LearnTab.Lessons) }
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selected.ordinal, containerColor = MaterialTheme.colorScheme.background) {
            LearnTab.entries.forEach { tab ->
                val label = when (tab) {
                    LearnTab.Lessons -> strings.lessons
                    LearnTab.Exams -> strings.exams
                    LearnTab.Progress -> strings.progress
                }
                Tab(selected = tab == selected, onClick = { selected = tab }, text = { Text(label) })
            }
        }
        store.lessons.error?.let { ErrorBanner(it, onDismiss = store.lessons::dismissError) }
        store.exams.error?.let { ErrorBanner(it, onDismiss = store.exams::dismissError) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (selected) {
                LearnTab.Lessons -> LessonsPane(store.lessons)
                LearnTab.Exams -> ExamsPane(store.exams)
                LearnTab.Progress -> ProgressPane(store.progress)
            }
        }
    }
}
