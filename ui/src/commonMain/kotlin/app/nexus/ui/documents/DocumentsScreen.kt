package app.nexus.ui.documents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nexus.core.documents.DocumentSearchHit
import app.nexus.ui.PlatformFiles
import app.nexus.ui.components.ErrorBanner
import app.nexus.ui.components.ItemDialog
import app.nexus.ui.components.ItemDialogHost
import app.nexus.ui.language.LocalStrings

private val TwoPanesMinWidth = 720.dp

/** [files] is null where the app cannot pick files. */
@Composable
internal fun DocumentsScreen(store: DocumentsStore, files: PlatformFiles?) {
    var dialog by remember { mutableStateOf<ItemDialog?>(null) }
    LaunchedEffect(store) { store.refresh() }

    Column(Modifier.fillMaxSize()) {
        store.error?.let { ErrorBanner(it, onDismiss = store::dismissError) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val open = store.openDocument
            if (maxWidth >= TwoPanesMinWidth) {
                Row(Modifier.fillMaxSize()) {
                    DocumentListPane(store, files, Modifier.width(320.dp).fillMaxHeight())
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (open == null) {
                            Text(
                                text = LocalStrings.current.chooseDocument,
                                modifier = Modifier.align(Alignment.Center),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            DocumentViewer(store, open, files, onDialog = { dialog = it }, onBack = null)
                        }
                    }
                }
            } else if (open == null) {
                DocumentListPane(store, files, Modifier.fillMaxSize())
            } else {
                DocumentViewer(store, open, files, onDialog = { dialog = it }, onBack = store::close)
            }
        }
    }
    ItemDialogHost(dialog, onClose = { dialog = null })
}

@Composable
private fun DocumentListPane(store: DocumentsStore, files: PlatformFiles?, modifier: Modifier) {
    val strings = LocalStrings.current
    Column(modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (store.canImport && files != null) {
            Button(
                onClick = { store.import(files.pickDocuments(strings.chooseDocumentsTitle)) },
                enabled = !store.importing,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (store.importing) strings.importing else strings.importFiles) }
        } else {
            Muted(strings.importOnlyOnWindows)
        }
        if (store.importResults.isNotEmpty()) {
            ImportReport(strings.importReport(store.importResults), onDismiss = store::dismissImportResults)
        }
        OutlinedTextField(
            value = store.query,
            onValueChange = store::search,
            label = { Text(strings.searchDocuments) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val hits = store.hits
        if (hits == null) DocumentList(store) else SearchHits(store, hits)
    }
}

@Composable
private fun DocumentList(store: DocumentsStore) {
    val strings = LocalStrings.current
    if (store.documents.isEmpty()) Muted(strings.noDocuments)
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(store.documents, key = { it.id }) { document ->
            ListRow(
                title = document.title,
                detail = strings.details(document),
                selected = document.id == store.openDocument?.summary?.id,
                onClick = { store.open(document.id) },
            )
        }
    }
}

@Composable
private fun SearchHits(store: DocumentsStore, hits: List<DocumentSearchHit>) {
    val strings = LocalStrings.current
    if (hits.isEmpty()) Muted(strings.nothingFound)
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(hits, key = { "${it.documentId}/${it.position}" }) { hit ->
            ListRow(
                title = hit.pageNumber?.let { strings.titleWithPage(hit.documentTitle, it) } ?: hit.documentTitle,
                detail = hit.excerpt.trim(),
                selected = false,
                onClick = { store.open(hit.documentId, hit.position) },
            )
        }
    }
}

@Composable
private fun ListRow(title: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.primaryContainer else colors.surface)
            .selectable(selected = selected, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            color = colors.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = detail,
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ImportReport(lines: List<String>, onDismiss: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 12.dp, top = 12.dp),
    ) {
        Text(
            text = lines.joinToString("\n"),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(LocalStrings.current.dismiss) }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}
