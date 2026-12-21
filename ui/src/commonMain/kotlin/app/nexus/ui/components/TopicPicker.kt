package app.nexus.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import app.nexus.core.knowledge.SubjectOutline
import app.nexus.ui.language.LocalStrings

@Composable
internal fun TopicPicker(
    outline: List<SubjectOutline>,
    topicId: String?,
    onPick: (String?) -> Unit,
    noneLabel: String = LocalStrings.current.unfiled,
) {
    var open by remember { mutableStateOf(false) }
    val paths = outline.flatMap { subject -> subject.topics.map { it.id to "${subject.name} / ${it.name}" } }
    Box {
        TextButton(onClick = { open = true }) {
            Text(
                text = paths.find { it.first == topicId }?.second ?: noneLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (listOf(null to noneLabel) + paths).forEach { (id, path) ->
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
