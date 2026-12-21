package app.nexus.ui.documents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexus.core.documents.DocumentSummary
import app.nexus.ui.PlatformFiles
import app.nexus.ui.components.ActionMenu
import app.nexus.ui.components.BackButton
import app.nexus.ui.components.ItemDialog
import app.nexus.ui.components.MenuAction
import app.nexus.ui.components.TopicPicker
import kotlin.math.roundToLong

@Composable
internal fun DocumentViewer(
    store: DocumentsStore,
    open: OpenDocument,
    files: PlatformFiles?,
    onDialog: (ItemDialog) -> Unit,
    onBack: (() -> Unit)?,
) {
    val document = open.summary
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) BackButton(onBack)
                Box(Modifier.weight(1f)) {
                    TopicPicker(store.outline, document.topicId, onPick = { store.move(document.id, it) })
                }
                if (files != null) {
                    TextButton(onClick = { store.openOriginal(document.id, files.open) }) { Text("Open original") }
                }
                ActionMenu(document.title, documentActions(store, document, onDialog))
            }
            Text(
                text = document.title,
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "${document.details()} · ${document.fileName}",
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DocumentText(open)
    }
}

@Composable
private fun DocumentText(open: OpenDocument) {
    if (open.parts.isEmpty()) {
        Text(
            text = "This document has no text that NEXUS can show. Open the original to read it.",
            modifier = Modifier.padding(28.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    // A search hit in the document that is already open must scroll again.
    key(open.summary.id, open.startPosition) {
        val listState = remember { LazyListState(firstVisibleItemIndex = open.startPosition.toInt()) }
        SelectionContainer {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(open.parts, key = { _, part -> part.id }) { index, part ->
                    Column {
                        val page = part.pageNumber
                        if (page != null && page != open.parts.getOrNull(index - 1)?.pageNumber) {
                            Text(
                                text = "Page $page",
                                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        Text(
                            text = part.text.trimEnd(),
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
    }
}

private fun documentActions(store: DocumentsStore, document: DocumentSummary, onDialog: (ItemDialog) -> Unit) = listOf(
    MenuAction("Rename") {
        onDialog(ItemDialog.EnterName("Rename document", document.title, onSave = { store.rename(document.id, it) }))
    },
    MenuAction("Delete") {
        onDialog(
            ItemDialog.ConfirmDelete(
                name = document.title,
                consequence = "The copy that NEXUS keeps is deleted. The file you imported is not touched.",
                onDelete = { store.delete(document.id) },
            ),
        )
    },
)

/** Such as "PDF · 12 pages · Livy · 1.4 MB". */
internal fun DocumentSummary.details(): String = listOfNotNull(
    fileName.substringAfterLast('.').uppercase(),
    pageCount?.let { if (it == 1L) "1 page" else "$it pages" },
    author,
    sizeBytes?.let(::formatSize),
).joinToString(" · ")

private fun formatSize(bytes: Long): String {
    val kilobytes = bytes / 1024.0
    if (kilobytes < 1024) return "${kilobytes.roundToLong().coerceAtLeast(1)} KB"
    val tenths = (kilobytes / 1024 * 10).roundToLong()
    return "${tenths / 10}.${tenths % 10} MB"
}
