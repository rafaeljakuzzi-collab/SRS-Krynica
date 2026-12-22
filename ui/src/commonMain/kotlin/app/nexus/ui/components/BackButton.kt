package app.nexus.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import app.nexus.ui.language.LocalStrings

/** The system's back button or gesture does the same as this button. */
@Composable
internal fun BackButton(onClick: () -> Unit) {
    SystemBackHandler(enabled = true, onBack = onClick)
    IconButton(onClick = onClick) {
        Icon(NexusIcons.Back, contentDescription = LocalStrings.current.back, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
