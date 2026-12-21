package app.nexus.ui.knowledge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import app.nexus.ui.components.ActionMenu
import app.nexus.ui.components.ItemDialog
import app.nexus.ui.components.ItemDialog.ConfirmDelete
import app.nexus.ui.components.ItemDialog.EnterName
import app.nexus.ui.components.MenuAction
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.language.Strings

/** Subjects with their topics, and tags. Selecting one filters the notes. */
@Composable
internal fun OutlinePane(
    store: KnowledgeStore,
    onDialog: (ItemDialog) -> Unit,
    onSelect: (NoteFilter) -> Unit,
    modifier: Modifier,
) {
    val strings = LocalStrings.current
    Column(modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
        OutlineRow(strings.allNotes, store.filter == NoteFilter.All, onClick = { onSelect(NoteFilter.All) })
        OutlineRow(strings.unfiled, store.filter == NoteFilter.Unfiled, onClick = { onSelect(NoteFilter.Unfiled) })

        SectionTitle(strings.subjects)
        store.outline.forEach { subject ->
            val subjectFilter = NoteFilter.InSubject(subject.id)
            OutlineRow(
                label = subject.name,
                selected = store.filter == subjectFilter,
                onClick = { onSelect(subjectFilter) },
                bold = true,
                actions = strings.subjectActions(store, subject, onDialog),
            )
            subject.topics.forEach { topic ->
                val topicFilter = NoteFilter.InTopic(topic.id)
                OutlineRow(
                    label = topic.name,
                    selected = store.filter == topicFilter,
                    onClick = { onSelect(topicFilter) },
                    indent = topic.depth + 1,
                    actions = strings.topicActions(store, subject, topic, onDialog),
                )
            }
        }
        TextButton(onClick = { onDialog(EnterName(strings.createSubject, onSave = { store.createSubject(it) })) }) {
            Text(strings.newSubject)
        }

        if (store.tags.isNotEmpty()) SectionTitle(strings.tags)
        store.tags.forEach { tag ->
            val tagFilter = NoteFilter.WithTag(tag.id)
            OutlineRow(
                label = tag.name,
                selected = store.filter == tagFilter,
                onClick = { onSelect(tagFilter) },
                count = tag.noteCount,
                actions = strings.tagActions(store, tag, onDialog),
            )
        }
    }
}

private fun Strings.subjectActions(
    store: KnowledgeStore,
    subject: SubjectOutline,
    onDialog: (ItemDialog) -> Unit,
) = listOf(
    MenuAction(addTopic) {
        onDialog(EnterName(newTopicIn(subject.name), onSave = { store.createTopic(subject.id, null, it) }))
    },
    MenuAction(rename) {
        onDialog(EnterName(renameSubject, subject.name, onSave = { store.renameSubject(subject.id, it) }))
    },
    MenuAction(delete) {
        onDialog(
            ConfirmDelete(
                name = subject.name,
                consequence = deleteSubjectConsequence,
                onDelete = { store.deleteSubject(subject.id) },
            ),
        )
    },
)

private fun Strings.topicActions(
    store: KnowledgeStore,
    subject: SubjectOutline,
    topic: TopicOutline,
    onDialog: (ItemDialog) -> Unit,
) = listOf(
    MenuAction(addSubtopic) {
        onDialog(EnterName(newTopicIn(topic.name), onSave = { store.createTopic(subject.id, topic.id, it) }))
    },
    MenuAction(rename) {
        onDialog(EnterName(renameTopic, topic.name, onSave = { store.renameTopic(topic.id, it) }))
    },
    MenuAction(delete) {
        onDialog(
            ConfirmDelete(
                name = topic.name,
                consequence = deleteTopicConsequence,
                onDelete = { store.deleteTopic(topic.id) },
            ),
        )
    },
)

private fun Strings.tagActions(store: KnowledgeStore, tag: TagUsage, onDialog: (ItemDialog) -> Unit) = listOf(
    MenuAction(rename) {
        onDialog(EnterName(renameTag, tag.name, onSave = { store.renameTag(tag.id, it) }))
    },
    MenuAction(delete) {
        onDialog(
            ConfirmDelete(
                name = tag.name,
                consequence = deleteTagConsequence,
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
    actions: List<MenuAction> = emptyList(),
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
