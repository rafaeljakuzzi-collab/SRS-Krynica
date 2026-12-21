package app.nexus.core.flashcards

/** Keeps copies of the images on cards. Each platform that can add images has its own implementation. */
internal interface CardImages {
    /** Copies the image and returns the location of the copy, relative to the app's folder. */
    fun store(path: String): String
    fun absolutePath(storagePath: String): String
    fun delete(storagePath: String)
}

internal class UnreadableImageException(message: String, cause: Throwable? = null) : Exception(message, cause)
