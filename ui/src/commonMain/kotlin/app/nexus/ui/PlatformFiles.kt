package app.nexus.ui

import androidx.compose.ui.graphics.ImageBitmap

/**
 * What the screens need from the operating system. The pick functions show a window with the given title and return
 * nothing when the user cancels.
 */
class PlatformFiles(
    val pickDocuments: (title: String) -> List<String>,
    val open: (path: String) -> Unit,
    val pickImage: (title: String) -> String?,
    /** Throws when the file is missing or is not an image. */
    val loadImage: suspend (path: String) -> ImageBitmap,
)
