package app.nexus.ui.documents

/** What the screen needs from the operating system. [pick] returns paths, or nothing when the user cancels. */
class PlatformFiles(val pick: () -> List<String>, val open: (path: String) -> Unit)
