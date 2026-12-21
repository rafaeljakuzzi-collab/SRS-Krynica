package app.nexus.ui.knowledge

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

/** A question that a menu action opens. */
internal sealed interface KnowledgeDialog {
    data class EnterName(val title: String, val initialName: String = "", val onSave: (String) -> Unit) : KnowledgeDialog
    data class ConfirmDelete(val name: String, val consequence: String, val onDelete: () -> Unit) : KnowledgeDialog
}

@Composable
internal fun KnowledgeDialogHost(dialog: KnowledgeDialog?, onClose: () -> Unit) {
    when (dialog) {
        null -> Unit
        is KnowledgeDialog.EnterName -> NameDialog(dialog, onClose)
        is KnowledgeDialog.ConfirmDelete -> DeleteDialog(dialog, onClose)
    }
}

@Composable
private fun NameDialog(dialog: KnowledgeDialog.EnterName, onClose: () -> Unit) {
    var name by remember(dialog) { mutableStateOf(dialog.initialName) }
    val focus = remember { FocusRequester() }
    val valid = name.isNotBlank()
    val save = {
        if (valid) {
            dialog.onSave(name)
            onClose()
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(dialog.title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                keyboardActions = KeyboardActions { save() },
                modifier = Modifier.focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = save, enabled = valid) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

@Composable
private fun DeleteDialog(dialog: KnowledgeDialog.ConfirmDelete, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Delete “${dialog.name}”?") },
        text = { Text(dialog.consequence) },
        confirmButton = {
            TextButton(
                onClick = {
                    dialog.onDelete()
                    onClose()
                },
            ) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}
