package app.nexus.ui

import androidx.compose.ui.graphics.ImageBitmap

/**
 * What the screens need from the operating system. The pick functions let the user choose files and then call `onPicked`
 * with the paths. They do not call it when the user cancels. Android shows its own title.
 */
class PlatformFiles(
    val pickDocuments: (title: String, onPicked: (paths: List<String>) -> Unit) -> Unit,
    val open: (path: String) -> Unit,
    val pickImage: (title: String, onPicked: (path: String) -> Unit) -> Unit,
    /** Throws when the file is missing or is not an image. */
    val loadImage: suspend (path: String) -> ImageBitmap,
)
