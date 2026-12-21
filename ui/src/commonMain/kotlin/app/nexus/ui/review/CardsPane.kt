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
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.language.Strings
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
    val strings = LocalStrings.current
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopicPicker(store.outline, store.topicFilter, onPick = { store.filterBy(it) }, noneLabel = strings.allTopics)
            Button(onClick = store::startNew) { Text(strings.newCard) }
        }
        if (store.cards.isEmpty()) Muted(strings.noCards)
        LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(store.cards, key = { it.id }) { card ->
                CardRow(
                    card = card,
                    actions = listOf(
                        MenuAction(strings.edit) { store.startEditing(card.id) },
                        MenuAction(if (card.isSuspended) strings.resume else strings.suspend) {
                            store.setSuspended(card.id, !card.isSuspended)
                        },
                        MenuAction(strings.setDueDate) { onReschedule(card) },
                        MenuAction(strings.reviewHistory) { store.showHistory(card.id) },
                        MenuAction(strings.delete) {
                            onDelete(
                                ItemDialog.ConfirmDelete(
                                    name = strings.title(card),
                                    consequence = strings.deleteCardConsequence,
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
    val strings = LocalStrings.current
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
                text = strings.title(card),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val schedule = if (card.isSuspended) strings.suspended else strings.due(card.dueAt, Clock.System.now())
            Muted("${strings.label(card.type)} · $schedule")
        }
        ActionMenu(strings.title(card), actions)
    }
}

private fun Strings.title(card: FlashcardSummary): String = card.front.ifEmpty { imageOnlyTitle }

@Composable
private fun DueDateDialog(onSet: (days: Int) -> Unit, onClose: () -> Unit) {
    val strings = LocalStrings.current
    var text by remember { mutableStateOf("") }
    val days = text.trim().toIntOrNull()?.takeIf { it in 0..MAX_DAYS }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(strings.whenDue) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(strings.daysFromNow) },
                    singleLine = true,
                    isError = text.isNotEmpty() && days == null,
                )
                Muted(strings.dueDateHint)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (days != null) onSet(days)
                    onClose()
                },
                enabled = days != null,
            ) { Text(strings.set) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(strings.cancel) } },
    )
}

@Composable
private fun HistoryDialog(reviews: List<CardReview>, onClose: () -> Unit) {
    val strings = LocalStrings.current
    val now = Clock.System.now()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(strings.reviewHistory) },
        text = {
            if (reviews.isEmpty()) Muted(strings.noReviews)
            LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(reviews) { review ->
                    val nextAfter = review.dueAfter?.let { it - review.reviewedAt }
                    Text(strings.pastReview(review.rating, now - review.reviewedAt, nextAfter))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(strings.close) } },
    )
}
