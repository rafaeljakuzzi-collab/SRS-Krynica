package app.nexus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NexusColors = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF1E1338),
    primaryContainer = Color(0xFF35285C),
    onPrimaryContainer = Color(0xFFE9E1FF),
    background = Color(0xFF14151A),
    onBackground = Color(0xFFECEDF2),
    surface = Color(0xFF1C1D24),
    onSurface = Color(0xFFECEDF2),
    onSurfaceVariant = Color(0xFFA5A8B6),
    outlineVariant = Color(0xFF30323D),
    error = Color(0xFFFF9B94),
)

@Composable
fun NexusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NexusColors, content = content)
}
