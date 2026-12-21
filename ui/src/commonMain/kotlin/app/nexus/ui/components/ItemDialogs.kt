package app.nexus.ui.components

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
import app.nexus.ui.language.LocalStrings

/** A question that a menu action opens. */
internal sealed interface ItemDialog {
    data class EnterName(val title: String, val initialName: String = "", val onSave: (String) -> Unit) : ItemDialog
    data class ConfirmDelete(val name: String, val consequence: String, val onDelete: () -> Unit) : ItemDialog
}

@Composable
internal fun ItemDialogHost(dialog: ItemDialog?, onClose: () -> Unit) {
    when (dialog) {
        null -> Unit
        is ItemDialog.EnterName -> NameDialog(dialog, onClose)
        is ItemDialog.ConfirmDelete -> DeleteDialog(dialog, onClose)
    }
}

@Composable
private fun NameDialog(dialog: ItemDialog.EnterName, onClose: () -> Unit) {
    val strings = LocalStrings.current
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
                label = { Text(strings.name) },
                singleLine = true,
                keyboardActions = KeyboardActions { save() },
                modifier = Modifier.focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = save, enabled = valid) { Text(strings.save) } },
        dismissButton = { TextButton(onClick = onClose) { Text(strings.cancel) } },
    )
}

@Composable
private fun DeleteDialog(dialog: ItemDialog.ConfirmDelete, onClose: () -> Unit) {
    val strings = LocalStrings.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(strings.deleteQuestion(dialog.name)) },
        text = { Text(dialog.consequence) },
        confirmButton = {
            TextButton(
                onClick = {
                    dialog.onDelete()
                    onClose()
                },
            ) { Text(strings.delete) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(strings.cancel) } },
    )
}
