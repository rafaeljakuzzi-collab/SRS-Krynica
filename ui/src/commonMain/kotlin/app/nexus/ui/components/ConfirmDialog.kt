package app.nexus.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import app.nexus.ui.language.LocalStrings

@Composable
internal fun ConfirmDialog(question: String, confirmLabel: String, onConfirm: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        text = { Text(question) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onClose()
                },
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(LocalStrings.current.cancel) } },
    )
}
