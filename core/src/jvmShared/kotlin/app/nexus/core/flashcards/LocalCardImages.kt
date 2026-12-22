package app.nexus.core.flashcards

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import java.io.IOException
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.util.UUID
import kotlin.io.path.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.extension
import kotlin.io.path.fileSize
import kotlin.io.path.invariantSeparatorsPathString

private const val MAX_IMAGE_BYTES = 20L * 1024 * 1024
private val ImageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

/** Keeps the images in one folder below [appDirectory]. */
internal class LocalCardImages(private val appDirectory: Path) : CardImages {
    override fun store(path: String): String {
        val source = Path(path)
        val extension = source.extension.lowercase()
        if (extension !in ImageExtensions) throw ProblemException(Problem.IMAGE_FORMAT)
        val target = appDirectory.resolve("card-images").createDirectories().resolve("${UUID.randomUUID()}.$extension")
        try {
            if (source.fileSize() > MAX_IMAGE_BYTES) {
                throw ProblemException(Problem.FILE_TOO_LARGE, "${MAX_IMAGE_BYTES / 1024 / 1024}")
            }
            source.copyTo(target)
        } catch (failure: NoSuchFileException) {
            throw ProblemException(Problem.FILE_NOT_FOUND, cause = failure)
        } catch (failure: IOException) {
            target.deleteIfExists()
            throw ProblemException(Problem.FILE_UNREADABLE, failure.message.orEmpty(), failure)
        }
        return appDirectory.relativize(target).invariantSeparatorsPathString
    }

    override fun absolutePath(storagePath: String): String = appDirectory.resolve(storagePath).toString()

    override fun delete(storagePath: String) {
        appDirectory.resolve(storagePath).deleteIfExists()
    }
}
