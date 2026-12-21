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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nexus.core.knowledge.Note
import app.nexus.core.knowledge.SubjectOutline
import app.nexus.ui.navigation.NexusIcons

@Composable
internal fun NoteEditor(
    store: KnowledgeStore,
    note: Note,
    onDialog: (KnowledgeDialog) -> Unit,
    onBack: (() -> Unit)?,
) {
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
                            KnowledgeDialog.ConfirmDelete(
                                name = note.title.ifBlank { "Untitled" },
                                consequence = "The note is removed from all lists.",
                                onDelete = { store.deleteNote(note.id) },
                            ),
                        )
                    },
                ) { Text("Delete note", color = MaterialTheme.colorScheme.error) }
            }
            PlainTextField(
                value = note.title,
                onValueChange = { store.editNote(it, note.body) },
                placeholder = "Title",
                textStyle = MaterialTheme.typography.headlineSmall,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            TagEditor(note.tags, onChange = { store.setNoteTags(it) })
            PlainTextField(
                value = note.body,
                onValueChange = { store.editNote(note.title, it) },
                placeholder = "Write your note…",
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = false,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

@Composable
private fun TopicPicker(outline: List<SubjectOutline>, topicId: String?, onPick: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val paths = outline.flatMap { subject -> subject.topics.map { it.id to "${subject.name} / ${it.name}" } }
    Box {
        TextButton(onClick = { open = true }) {
            Text(
                text = paths.find { it.first == topicId }?.second ?: "Unfiled",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (listOf(null to "Unfiled") + paths).forEach { (id, path) ->
                DropdownMenuItem(
                    text = { Text(path) },
                    onClick = {
                        open = false
                        onPick(id)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagEditor(tags: List<String>, onChange: (List<String>) -> Unit) {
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
                    Icon(NexusIcons.Close, contentDescription = "Remove tag $tag", modifier = Modifier.size(16.dp))
                },
            )
        }
        PlainTextField(
            value = newTag,
            onValueChange = { newTag = it },
            placeholder = "Add tag",
            textStyle = MaterialTheme.typography.bodyMedium,
            singleLine = true,
            modifier = Modifier.width(170.dp),
            keyboardActions = KeyboardActions { add() },
            trailingIcon = {
                IconButton(onClick = add, enabled = newTag.isNotBlank()) {
                    Icon(NexusIcons.Add, contentDescription = "Add tag", modifier = Modifier.size(18.dp))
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
