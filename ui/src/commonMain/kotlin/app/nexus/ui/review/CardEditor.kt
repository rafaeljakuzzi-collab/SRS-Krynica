package app.nexus.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import app.nexus.ui.PlatformFiles
import app.nexus.ui.components.BackButton
import app.nexus.ui.components.TopicPicker
import app.nexus.ui.language.LocalStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardEditor(store: CardsStore, draft: CardDraft, files: PlatformFiles?) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp).widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(store::stopEditing)
            TopicPicker(store.outline, draft.topicId, onPick = { store.edit { copy(topicId = it) } })
        }
        TypeChips(store, draft, imagesAvailable = store.canAddImages && files != null)
        if (draft.type == CardType.IMAGE) ImageField(store, draft, files)
        TextArea(
            label = if (draft.type == CardType.IMAGE) strings.questionOptional else strings.question,
            value = draft.front,
            onChange = { store.edit { copy(front = it) } },
        )
        when (draft.type) {
            CardType.TRUE_FALSE -> TrueOrFalse(draft.back, onChange = { store.edit { copy(back = it) } })
            CardType.FILL_IN -> Muted(strings.gapHint)
            CardType.MULTIPLE_CHOICE -> ChoiceFields(draft.choices, onChange = { store.edit { copy(choices = it) } })
            else -> Unit
        }
        if (draft.type != CardType.TRUE_FALSE) {
            val optional = draft.type == CardType.FILL_IN || draft.type == CardType.MULTIPLE_CHOICE
            TextArea(
                label = if (optional) strings.explanationOptional else strings.answer,
                value = draft.back,
                onChange = { store.edit { copy(back = it) } },
            )
        }
        if (draft.type == CardType.BASIC && draft.id == null) {
            Row(
                modifier = Modifier.toggleable(
                    value = draft.alsoReversed,
                    role = Role.Checkbox,
                    onValueChange = { store.edit { copy(alsoReversed = it) } },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = draft.alsoReversed, onCheckedChange = null, Modifier.padding(12.dp))
                Text(strings.alsoReversed, color = MaterialTheme.colorScheme.onBackground)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { store.save(addAnother = false) }) { Text(strings.save) }
            if (draft.id == null) {
                OutlinedButton(onClick = { store.save(addAnother = true) }) { Text(strings.saveAndAddAnother) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeChips(store: CardsStore, draft: CardDraft, imagesAvailable: Boolean) {
    val strings = LocalStrings.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CardType.entries.filter { it != CardType.IMAGE || imagesAvailable || draft.type == it }.forEach { type ->
            FilterChip(
                selected = type == draft.type,
                onClick = { store.edit { withType(type) } },
                label = { Text(strings.label(type)) },
            )
        }
    }
}

/** The answer of a true/false card means nothing to the other types, and the other way round. */
private fun CardDraft.withType(newType: CardType): CardDraft = when {
    newType == type -> this
    CardType.TRUE_FALSE in setOf(type, newType) -> copy(type = newType, back = "")
    else -> copy(type = newType)
}

@Composable
internal fun TextArea(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ImageField(store: CardsStore, draft: CardDraft, files: PlatformFiles?) {
    val strings = LocalStrings.current
    draft.imagePath?.let { CardImage(it, files) }
    if (files != null) {
        OutlinedButton(
            onClick = { files.pickImage(strings.chooseImageTitle)?.let { path -> store.edit { copy(imagePath = path) } } },
        ) { Text(if (draft.imagePath == null) strings.chooseImage else strings.changeImage) }
    }
}

@Composable
private fun TrueOrFalse(answer: String, onChange: (String) -> Unit) {
    val strings = LocalStrings.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("true" to strings.trueChoice, "false" to strings.falseChoice).forEach { (value, label) ->
            Row(
                modifier = Modifier.selectable(answer == value, role = Role.RadioButton, onClick = { onChange(value) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = answer == value, onClick = null, Modifier.padding(12.dp))
                Text(label, color = MaterialTheme.colorScheme.onBackground)
            }
        }
    }
}

@Composable
internal fun ChoiceFields(choices: List<Choice>, onChange: (List<Choice>) -> Unit) {
    val strings = LocalStrings.current
    fun replace(position: Int, choice: Choice) = onChange(choices.mapIndexed { i, old -> if (i == position) choice else old })
    Muted(strings.tickCorrect)
    choices.forEachIndexed { position, choice ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = choice.isCorrect,
                onCheckedChange = { replace(position, choice.copy(isCorrect = it)) },
                modifier = Modifier.semantics { contentDescription = strings.choiceIsCorrect(position + 1) },
            )
            OutlinedTextField(
                value = choice.text,
                onValueChange = { replace(position, choice.copy(text = it)) },
                label = { Text(strings.choice(position + 1)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
    TextButton(onClick = { onChange(choices + Choice("", isCorrect = false)) }) { Text(strings.addChoice) }
}
