package app.nexus.ui.review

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
import app.nexus.ui.PlatformFiles
import app.nexus.ui.components.ErrorBanner
import app.nexus.ui.language.LocalStrings

private enum class ReviewTab { Study, Cards }

/** [files] is null where the app cannot pick files. */
@Composable
internal fun ReviewScreen(study: StudyStore, cards: CardsStore, files: PlatformFiles?) {
    val strings = LocalStrings.current
    var selected by rememberSaveable { mutableStateOf(ReviewTab.Study) }
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selected.ordinal, containerColor = MaterialTheme.colorScheme.background) {
            ReviewTab.entries.forEach { tab ->
                Tab(selected = tab == selected, onClick = { selected = tab }, text = { Text(if (tab == ReviewTab.Study) strings.study else strings.cards) })
            }
        }
        study.error?.let { ErrorBanner(it, onDismiss = study::dismissError) }
        cards.error?.let { ErrorBanner(it, onDismiss = cards::dismissError) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (selected) {
                ReviewTab.Study -> StudyPane(study, files)
                ReviewTab.Cards -> CardsPane(cards, files)
            }
        }
    }
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}
