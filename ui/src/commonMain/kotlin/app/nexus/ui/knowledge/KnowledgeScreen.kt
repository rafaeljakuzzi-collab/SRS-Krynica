package app.nexus.ui.knowledge

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexus.ui.components.ErrorBanner
import app.nexus.ui.components.ItemDialog
import app.nexus.ui.components.ItemDialogHost
import app.nexus.ui.language.LocalStrings

private val ThreePanesMinWidth = 840.dp

@Composable
internal fun KnowledgeScreen(store: KnowledgeStore) {
    var dialog by remember { mutableStateOf<ItemDialog?>(null) }
    LaunchedEffect(store) { store.refresh() }

    Column(Modifier.fillMaxSize()) {
        store.error?.let { ErrorBanner(it, onDismiss = store::dismissError) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if (maxWidth >= ThreePanesMinWidth) {
                ThreePanes(store, onDialog = { dialog = it })
            } else {
                SinglePane(store, onDialog = { dialog = it })
            }
        }
    }
    ItemDialogHost(dialog, onClose = { dialog = null })
}

@Composable
private fun ThreePanes(store: KnowledgeStore, onDialog: (ItemDialog) -> Unit) {
    Row(Modifier.fillMaxSize()) {
        OutlinePane(store, onDialog, onSelect = { store.select(it) }, modifier = Modifier.width(250.dp).fillMaxHeight())
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NoteListPane(store, onBack = null, modifier = Modifier.width(260.dp).fillMaxHeight())
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val note = store.openNote
            if (note == null) {
                Text(
                    text = LocalStrings.current.openOrCreateNote,
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                NoteEditor(store, note, onDialog, onBack = null)
            }
        }
    }
}

@Composable
private fun SinglePane(store: KnowledgeStore, onDialog: (ItemDialog) -> Unit) {
    var listVisible by rememberSaveable { mutableStateOf(false) }
    val note = store.openNote
    when {
        note != null -> NoteEditor(store, note, onDialog, onBack = { store.closeNote() })
        listVisible -> NoteListPane(store, onBack = { listVisible = false }, modifier = Modifier.fillMaxSize())
        else -> OutlinePane(
            store = store,
            onDialog = onDialog,
            onSelect = {
                store.select(it)
                listVisible = true
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
