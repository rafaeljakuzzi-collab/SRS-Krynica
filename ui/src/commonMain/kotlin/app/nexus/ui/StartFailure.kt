package app.nexus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexus.ui.theme.NexusTheme

/** Shown instead of the app when it cannot open its data. Windows has a dialog for this. */
@Composable
fun StartFailure(message: String) = NexusTheme {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(24.dp)) {
        SelectionContainer { Text(message, color = MaterialTheme.colorScheme.onBackground) }
    }
}
