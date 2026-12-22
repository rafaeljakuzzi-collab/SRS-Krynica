package app.nexus.ui.components

import androidx.compose.runtime.Composable

/** Calls [onBack] for the back button or gesture of Android. Windows has none. The innermost enabled handler wins. */
@Composable
internal expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)
