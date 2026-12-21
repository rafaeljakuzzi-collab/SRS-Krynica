package app.nexus.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import app.nexus.ui.language.LocalStrings

@Composable
internal fun BackButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(NexusIcons.Back, contentDescription = LocalStrings.current.back, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
