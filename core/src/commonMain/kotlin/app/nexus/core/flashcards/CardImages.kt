package app.nexus.core.flashcards

import app.nexus.core.ProblemException

/** Keeps copies of the images on cards. Each platform that can add images has its own implementation. */
internal interface CardImages {
    /**
     * Copies the image and returns the location of the copy, relative to the app's folder.
     * Throws [ProblemException] when the file cannot be used.
     */
    fun store(path: String): String
    fun absolutePath(storagePath: String): String
    fun delete(storagePath: String)
}
