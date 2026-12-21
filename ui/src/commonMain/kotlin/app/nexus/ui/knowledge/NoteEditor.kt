package app.nexus.ui.knowledge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.nexus.core.knowledge.Note
import app.nexus.ui.components.BackButton
import app.nexus.ui.components.ItemDialog
import app.nexus.ui.components.NexusIcons
import app.nexus.ui.components.TopicPicker
import app.nexus.ui.language.LocalStrings

@Composable
internal fun NoteEditor(
    store: KnowledgeStore,
    note: Note,
    onDialog: (ItemDialog) -> Unit,
    onBack: (() -> Unit)?,
) {
    val strings = LocalStrings.current
    // A new set of fields for each note, so that undo cannot bring back text of another one.
    key(note.id) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) BackButton(onBack)
                Box(Modifier.weight(1f)) {
                    TopicPicker(store.outline, note.topicId, onPick = { store.moveOpenNote(it) })
                }
                TextButton(
                    onClick = {
                        onDialog(
                            ItemDialog.ConfirmDelete(
                                name = note.title.ifBlank { strings.untitled },
                                consequence = strings.deleteNoteConsequence,
                                onDelete = { store.deleteNote(note.id) },
                            ),
                        )
                    },
                ) { Text(strings.deleteNote, color = MaterialTheme.colorScheme.error) }
            }
            PlainTextField(
                value = note.title,
                onValueChange = { store.editNote(it, note.body) },
                placeholder = strings.title,
                textStyle = MaterialTheme.typography.headlineSmall,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            TagEditor(note.tags, onChange = { store.setNoteTags(it) })
            PlainTextField(
                value = note.body,
                onValueChange = { store.editNote(note.title, it) },
                placeholder = strings.writeNote,
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = false,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagEditor(tags: List<String>, onChange: (List<String>) -> Unit) {
    val strings = LocalStrings.current
    var newTag by remember { mutableStateOf("") }
    val add = {
        if (newTag.isNotBlank()) {
            onChange(tags + newTag)
            newTag = ""
        }
    }
    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        tags.forEach { tag ->
            InputChip(
                selected = false,
                onClick = { onChange(tags - tag) },
                label = { Text(tag) },
                trailingIcon = {
                    Icon(NexusIcons.Close, contentDescription = strings.removeTag(tag), modifier = Modifier.size(16.dp))
                },
            )
        }
        PlainTextField(
            value = newTag,
            onValueChange = { newTag = it },
            placeholder = strings.addTag,
            textStyle = MaterialTheme.typography.bodyMedium,
            singleLine = true,
            modifier = Modifier.width(170.dp),
            keyboardActions = KeyboardActions { add() },
            trailingIcon = {
                IconButton(onClick = add, enabled = newTag.isNotBlank()) {
                    Icon(NexusIcons.Add, contentDescription = strings.addTag, modifier = Modifier.size(18.dp))
                }
            },
        )
    }
}

@Composable
private fun PlainTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    textStyle: TextStyle,
    singleLine: Boolean,
    modifier: Modifier,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = textStyle,
        placeholder = { Text(placeholder, style = textStyle) },
        singleLine = singleLine,
        keyboardActions = keyboardActions,
        trailingIcon = trailingIcon,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}
