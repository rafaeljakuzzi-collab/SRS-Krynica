package app.nexus.ui.assistant

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nexus.core.ai.AiSettings
import app.nexus.core.ai.LM_STUDIO_ADDRESS
import app.nexus.core.ai.OLLAMA_ADDRESS
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.Muted

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiSettingsPane(store: AssistantStore, settings: AiSettings) {
    val strings = LocalStrings.current
    Muted(strings.aiSettingsHint)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("LM Studio" to LM_STUDIO_ADDRESS, "Ollama" to OLLAMA_ADDRESS).forEach { (name, address) ->
            OutlinedButton(onClick = { store.address = address }, enabled = !store.working) { Text(name) }
        }
    }
    OutlinedTextField(
        value = store.address,
        onValueChange = { store.address = it },
        label = { Text(strings.address) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (store.address.isNotBlank() && !AiSettings(store.address).staysOnThisComputer) {
        Text(strings.leavesThisComputer, color = MaterialTheme.colorScheme.error)
    }
    if (store.working) {
        WorkingRow(store.progress, store::stop) { strings.modelWorking }
    } else {
        Button(onClick = { store.connect() }) { Text(strings.connect) }
    }

    val models = store.models
    if (models != null) Muted(if (models.isEmpty()) strings.noModels else strings.connected)
    // Until the program has answered, only the current choice is known.
    val names = models ?: listOfNotNull(settings.chatModel, settings.embeddingModel)
    if (names.isEmpty()) return
    ChoiceMenu(
        label = strings.writingModel,
        options = names.map { it to it },
        selected = settings.chatModel,
        placeholder = strings.chooseAModel,
        enabled = !store.working,
        onPick = { store.chooseChatModel(it) },
    )
    ChoiceMenu(
        label = strings.searchModel,
        options = listOf("" to strings.searchByWordOnly) + names.map { it to it },
        selected = settings.embeddingModel.orEmpty(),
        placeholder = strings.searchByWordOnly,
        enabled = !store.working,
        onPick = { store.chooseEmbeddingModel(it.ifEmpty { null }) },
    )
    Muted(strings.searchModelHint)
}

/** [options] are pairs of an id and the text to show. */
@Composable
internal fun ChoiceMenu(
    label: String,
    options: List<Pair<String, String>>,
    selected: String?,
    placeholder: String,
    enabled: Boolean,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Column {
        Muted(label)
        Box {
            TextButton(onClick = { open = true }, enabled = enabled) {
                Text(
                    text = options.find { it.first == selected }?.second ?: placeholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (id, text) ->
                    DropdownMenuItem(
                        text = { Text(text) },
                        onClick = {
                            open = false
                            onPick(id)
                        },
                    )
                }
            }
        }
    }
}
