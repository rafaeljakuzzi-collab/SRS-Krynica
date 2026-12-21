package app.nexus.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nexus.core.flashcards.CardReview
import app.nexus.core.flashcards.FlashcardSummary
import app.nexus.ui.PlatformFiles
import app.nexus.ui.components.ActionMenu
import app.nexus.ui.components.ItemDialog
import app.nexus.ui.components.ItemDialogHost
import app.nexus.ui.components.MenuAction
import app.nexus.ui.components.TopicPicker
import kotlin.time.Clock

private const val MAX_DAYS = 36_500

@Composable
internal fun CardsPane(store: CardsStore, files: PlatformFiles?) {
    var dialog by remember { mutableStateOf<ItemDialog?>(null) }
    var rescheduled by remember { mutableStateOf<FlashcardSummary?>(null) }
    LaunchedEffect(store) { store.refresh() }

    val draft = store.draft
    if (draft == null) {
        CardList(store, onDelete = { dialog = it }, onReschedule = { rescheduled = it })
    } else {
        CardEditor(store, draft, files)
    }
    ItemDialogHost(dialog, onClose = { dialog = null })
    rescheduled?.let { card ->
        DueDateDialog(onSet = { store.setDueInDays(card.id, it) }, onClose = { rescheduled = null })
    }
    store.history?.let { HistoryDialog(it, onClose = store::closeHistory) }
}

@Composable
private fun CardList(store: CardsStore, onDelete: (ItemDialog) -> Unit, onReschedule: (FlashcardSummary) -> Unit) {
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopicPicker(store.outline, store.topicFilter, onPick = { store.filterBy(it) }, noneLabel = "All topics")
            Button(onClick = store::startNew) { Text("New card") }
        }
        if (store.cards.isEmpty()) Muted("No cards here yet.")
        LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(store.cards, key = { it.id }) { card ->
                CardRow(
                    card = card,
                    actions = listOf(
                        MenuAction("Edit") { store.startEditing(card.id) },
                        MenuAction(if (card.isSuspended) "Resume" else "Suspend") {
                            store.setSuspended(card.id, !card.isSuspended)
                        },
                        MenuAction("Set due date") { onReschedule(card) },
                        MenuAction("Review history") { store.showHistory(card.id) },
                        MenuAction("Delete") {
                            onDelete(
                                ItemDialog.ConfirmDelete(
                                    name = card.title(),
                                    consequence = "The card is not shown any more. Your past reviews still count.",
                                    onDelete = { store.delete(card.id) },
                                ),
                            )
                        },
                    ),
                    onOpen = { store.startEditing(card.id) },
                )
            }
        }
    }
}

@Composable
private fun CardRow(card: FlashcardSummary, actions: List<MenuAction>, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = card.title(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val schedule = if (card.isSuspended) "Suspended" else describeDue(card.dueAt, Clock.System.now())
            Muted("${card.type.label} · $schedule")
        }
        ActionMenu(card.title(), actions)
    }
}

private fun FlashcardSummary.title(): String = front.ifEmpty { "(Image)" }

@Composable
private fun DueDateDialog(onSet: (days: Int) -> Unit, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val days = text.trim().toIntOrNull()?.takeIf { it in 0..MAX_DAYS }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("When should this card come back?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Days from now") },
                    singleLine = true,
                    isError = text.isNotEmpty() && days == null,
                )
                Muted("0 makes it due now. The learning progress stays the same.")
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (days != null) onSet(days)
                    onClose()
                },
                enabled = days != null,
            ) { Text("Set") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

@Composable
private fun HistoryDialog(reviews: List<CardReview>, onClose: () -> Unit) {
    val now = Clock.System.now()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Review history") },
        text = {
            if (reviews.isEmpty()) Muted("This card has not been reviewed yet.")
            LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reviews) { review ->
                    val nextInterval = review.dueAfter?.let { ", next after ${describe(it - review.reviewedAt)}" }.orEmpty()
                    Text("${review.rating.label}, ${describe(now - review.reviewedAt)} ago$nextInterval")
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}
