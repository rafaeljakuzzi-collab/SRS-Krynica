package app.nexus.ui

import androidx.compose.ui.graphics.ImageBitmap

/** What the screens need from the operating system. The pick functions return nothing when the user cancels. */
class PlatformFiles(
    val pickDocuments: () -> List<String>,
    val open: (path: String) -> Unit,
    val pickImage: () -> String?,
    /** Throws when the file is missing or is not an image. */
    val loadImage: suspend (path: String) -> ImageBitmap,
)
