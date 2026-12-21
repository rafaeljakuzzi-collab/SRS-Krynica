package app.nexus.core.flashcards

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
internal class JvmCardImages(private val appDirectory: Path) : CardImages {
    override fun store(path: String): String {
        val source = Path(path)
        val extension = source.extension.lowercase()
        if (extension !in ImageExtensions) throw UnreadableImageException("Only PNG, JPG, WEBP, GIF and BMP images can be used.")
        val target = appDirectory.resolve("card-images").createDirectories().resolve("${UUID.randomUUID()}.$extension")
        try {
            if (source.fileSize() > MAX_IMAGE_BYTES) {
                throw UnreadableImageException("The image is larger than ${MAX_IMAGE_BYTES / 1024 / 1024} MB.")
            }
            source.copyTo(target)
        } catch (failure: NoSuchFileException) {
            throw UnreadableImageException("The image no longer exists.", failure)
        } catch (failure: IOException) {
            target.deleteIfExists()
            throw UnreadableImageException("The image could not be read: ${failure.message}", failure)
        }
        return appDirectory.relativize(target).invariantSeparatorsPathString
    }

    override fun absolutePath(storagePath: String): String = appDirectory.resolve(storagePath).toString()

    override fun delete(storagePath: String) {
        appDirectory.resolve(storagePath).deleteIfExists()
    }
}
