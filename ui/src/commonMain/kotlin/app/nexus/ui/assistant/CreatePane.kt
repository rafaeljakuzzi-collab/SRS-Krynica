package app.nexus.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.nexus.core.ai.DocumentAnalysis
import app.nexus.core.flashcards.CardType
import app.nexus.ui.components.TopicPicker
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.language.Strings
import app.nexus.ui.review.ChoiceFields
import app.nexus.ui.review.Muted
import app.nexus.ui.review.TextArea

private val CardCounts = listOf(5, 10, 20)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreatePane(store: AssistantStore) {
    val strings = LocalStrings.current
    if (store.documents.isEmpty()) {
        Muted(strings.importFirst)
        return
    }
    ChoiceMenu(
        label = strings.fromDocument,
        options = store.documents.map { it.id to it.title },
        selected = store.documentId,
        placeholder = strings.chooseADocument,
        enabled = !store.working && !store.hasDrafts,
        onPick = store::chooseDocument,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Creation.entries.forEach { creation ->
            FilterChip(
                selected = creation == store.creation,
                onClick = { store.creation = creation },
                enabled = !store.working && !store.hasDrafts,
                label = { Text(strings.label(creation)) },
            )
        }
    }
    if (store.creation != Creation.SUMMARY) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Muted(strings.howMany)
            CardCounts.forEach { count ->
                FilterChip(
                    selected = count == store.cardCount,
                    onClick = { store.cardCount = count },
                    enabled = !store.working && !store.hasDrafts,
                    label = { Text("$count") },
                )
            }
        }
    }
    when {
        store.working -> WorkingRow(store.progress, store::stop) { strings.readingPart(it.done + 1, it.total) }
        !store.hasDrafts -> Button(
            onClick = { store.create(strings::noteText) },
            enabled = store.document != null,
        ) { Text(strings.create) }
    }
    if (store.saved) Muted(strings.saved)
    store.note?.let { NoteDraftEditor(store, it) }
    if (store.suggestions.isNotEmpty()) SuggestionsEditor(store)
}

private fun Strings.noteText(analysis: DocumentAnalysis): String {
    val concepts = analysis.concepts.joinToString("\n") { "- ${it.name}: ${it.explanation}" }
    return if (concepts.isEmpty()) analysis.summary else "${analysis.summary}\n\n$keyConcepts\n$concepts"
}

@Composable
private fun NoteDraftEditor(store: AssistantStore, note: NoteDraft) {
    val strings = LocalStrings.current
    Muted(strings.checkBeforeSaving)
    OutlinedTextField(
        value = note.title,
        onValueChange = { store.editNote { copy(title = it) } },
        label = { Text(strings.title) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    TextArea(strings.summary, note.text, onChange = { store.editNote { copy(text = it) } })
    DraftButtons(store, strings.saveAsNote, enabled = true, onSave = { store.saveNote() })
}

@Composable
private fun SuggestionsEditor(store: AssistantStore) {
    val strings = LocalStrings.current
    val kept = store.suggestions.count { it.keep }
    Muted(strings.checkBeforeSaving)
    store.suggestions.forEachIndexed { position, card ->
        SuggestionEditor(card, onEdit = { store.editSuggestion(position, it) })
    }
    DraftButtons(store, strings.saveCards(kept), enabled = kept > 0, onSave = { store.saveCards() })
}

@Composable
private fun SuggestionEditor(card: SuggestedCard, onEdit: (SuggestedCard.() -> SuggestedCard) -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    val content = card.content
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.background,
        border = BorderStroke(1.dp, if (card.keep) colors.primary else colors.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(card.keep, role = Role.Checkbox, onValueChange = { onEdit { copy(keep = it) } }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = card.keep, onCheckedChange = null, Modifier.padding(end = 12.dp))
                Text(strings.keepCard, Modifier.weight(1f), color = colors.onBackground)
                card.sourcePage?.let { Muted(strings.page(it)) }
            }
            if (card.keep) {
                TextArea(strings.question, content.front, onChange = { onEdit { copy(content = content.copy(front = it)) } })
                val hasChoices = content.type == CardType.MULTIPLE_CHOICE
                if (hasChoices) {
                    ChoiceFields(content.choices, onChange = { onEdit { copy(content = content.copy(choices = it)) } })
                }
                TextArea(
                    label = if (hasChoices) strings.explanationOptional else strings.answer,
                    value = content.back,
                    onChange = { onEdit { copy(content = content.copy(back = it)) } },
                )
            } else {
                Muted(content.front)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftButtons(store: AssistantStore, saveLabel: String, enabled: Boolean, onSave: () -> Unit) {
    val strings = LocalStrings.current
    TopicPicker(store.outline, store.topicId, onPick = { store.topicId = it })
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onSave, enabled = enabled && !store.working) { Text(saveLabel) }
        OutlinedButton(onClick = store::discardDrafts, enabled = !store.working) { Text(strings.discard) }
    }
}
