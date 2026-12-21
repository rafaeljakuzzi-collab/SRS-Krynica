package app.nexus.ui.knowledge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nexus.core.knowledge.NoteFilter
import app.nexus.core.knowledge.SubjectOutline
import app.nexus.core.knowledge.TagUsage
import app.nexus.core.knowledge.TopicOutline
import app.nexus.ui.knowledge.KnowledgeDialog.ConfirmDelete
import app.nexus.ui.knowledge.KnowledgeDialog.EnterName
import app.nexus.ui.navigation.NexusIcons

/** Subjects with their topics, and tags. Selecting one filters the notes. */
@Composable
internal fun OutlinePane(
    store: KnowledgeStore,
    onDialog: (KnowledgeDialog) -> Unit,
    onSelect: (NoteFilter) -> Unit,
    modifier: Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
        OutlineRow("All notes", store.filter == NoteFilter.All, onClick = { onSelect(NoteFilter.All) })
        OutlineRow("Unfiled", store.filter == NoteFilter.Unfiled, onClick = { onSelect(NoteFilter.Unfiled) })

        SectionTitle("Subjects")
        store.outline.forEach { subject ->
            val subjectFilter = NoteFilter.InSubject(subject.id)
            OutlineRow(
                label = subject.name,
                selected = store.filter == subjectFilter,
                onClick = { onSelect(subjectFilter) },
                bold = true,
                actions = subjectActions(store, subject, onDialog),
            )
            subject.topics.forEach { topic ->
                val topicFilter = NoteFilter.InTopic(topic.id)
                OutlineRow(
                    label = topic.name,
                    selected = store.filter == topicFilter,
                    onClick = { onSelect(topicFilter) },
                    indent = topic.depth + 1,
                    actions = topicActions(store, subject, topic, onDialog),
                )
            }
        }
        TextButton(onClick = { onDialog(EnterName("Create subject", onSave = { store.createSubject(it) })) }) {
            Text("New subject")
        }

        if (store.tags.isNotEmpty()) SectionTitle("Tags")
        store.tags.forEach { tag ->
            val tagFilter = NoteFilter.WithTag(tag.id)
            OutlineRow(
                label = tag.name,
                selected = store.filter == tagFilter,
                onClick = { onSelect(tagFilter) },
                count = tag.noteCount,
                actions = tagActions(store, tag, onDialog),
            )
        }
    }
}

private class RowAction(val label: String, val run: () -> Unit)

private fun subjectActions(store: KnowledgeStore, subject: SubjectOutline, onDialog: (KnowledgeDialog) -> Unit) = listOf(
    RowAction("Add topic") {
        onDialog(EnterName("New topic in ${subject.name}", onSave = { store.createTopic(subject.id, null, it) }))
    },
    RowAction("Rename") {
        onDialog(EnterName("Rename subject", subject.name, onSave = { store.renameSubject(subject.id, it) }))
    },
    RowAction("Delete") {
        onDialog(
            ConfirmDelete(
                name = subject.name,
                consequence = "Its topics are deleted too. Their notes are kept under Unfiled.",
                onDelete = { store.deleteSubject(subject.id) },
            ),
        )
    },
)

private fun topicActions(
    store: KnowledgeStore,
    subject: SubjectOutline,
    topic: TopicOutline,
    onDialog: (KnowledgeDialog) -> Unit,
) = listOf(
    RowAction("Add subtopic") {
        onDialog(EnterName("New topic in ${topic.name}", onSave = { store.createTopic(subject.id, topic.id, it) }))
    },
    RowAction("Rename") {
        onDialog(EnterName("Rename topic", topic.name, onSave = { store.renameTopic(topic.id, it) }))
    },
    RowAction("Delete") {
        onDialog(
            ConfirmDelete(
                name = topic.name,
                consequence = "Its subtopics are deleted too. All their notes are kept under Unfiled.",
                onDelete = { store.deleteTopic(topic.id) },
            ),
        )
    },
)

private fun tagActions(store: KnowledgeStore, tag: TagUsage, onDialog: (KnowledgeDialog) -> Unit) = listOf(
    RowAction("Rename") {
        onDialog(EnterName("Rename tag", tag.name, onSave = { store.renameTag(tag.id, it) }))
    },
    RowAction("Delete") {
        onDialog(
            ConfirmDelete(
                name = tag.name,
                consequence = "The tag is removed from every note. The notes are kept.",
                onDelete = { store.deleteTag(tag.id) },
            ),
        )
    },
)

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 6.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun OutlineRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    indent: Int = 0,
    bold: Boolean = false,
    count: Long? = null,
    actions: List<RowAction> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .selectable(selected = selected, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(start = 12.dp + 14.dp * indent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null) {
            Text(count.toString(), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        if (actions.isNotEmpty()) ActionMenu(label, actions)
    }
}

@Composable
private fun ActionMenu(itemName: String, actions: List<RowAction>) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                imageVector = NexusIcons.More,
                contentDescription = "Actions for $itemName",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    onClick = {
                        open = false
                        action.run()
                    },
                )
            }
        }
    }
}
