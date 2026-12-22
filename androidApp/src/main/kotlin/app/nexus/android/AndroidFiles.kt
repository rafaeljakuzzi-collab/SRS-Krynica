package app.nexus.android

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.ui.PlatformFiles
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Some apps do not know Markdown and offer such files without a type. */
private val DocumentTypes = arrayOf(
    "application/pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "text/*",
    "application/octet-stream",
)
private val ImageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
private const val MAX_IMAGE_SIDE = 2048
private const val MAX_NAME_LENGTH = 100

/**
 * Lets the user choose files. Android gives access to a chosen file only for a short time and without a path, so each one
 * is first copied to the cache. The callbacks live here and not in the activity, because the activity can be replaced
 * while the user is choosing.
 */
class AndroidFiles(private val context: Context, private val scope: CoroutineScope) {
    private val pickedFiles = File(context.cacheDir, "picked")
    private var onDocuments: ((List<String>) -> Unit)? = null
    private var onImage: ((String) -> Unit)? = null

    init {
        // Whatever was needed from the last run has been stored elsewhere.
        pickedFiles.deleteRecursively()
    }

    /** Must be called before the activity starts. */
    fun attachTo(activity: ComponentActivity): PlatformFiles {
        val documents = activity.registerForActivityResult(OpenMultipleDocuments()) { uris ->
            val onPicked = onDocuments
            if (uris.isNotEmpty() && onPicked != null) scope.launch { onPicked(uris.map { copy(it) }) }
        }
        val image = activity.registerForActivityResult(PickVisualMedia()) { uri ->
            val onPicked = onImage
            if (uri != null && onPicked != null) scope.launch { onPicked(copy(uri, isImage = true)) }
        }
        return PlatformFiles(
            pickDocuments = { _, onPicked ->
                onDocuments = onPicked
                documents.launch(DocumentTypes)
            },
            open = ::open,
            pickImage = { _, onPicked ->
                onImage = onPicked
                image.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            },
            loadImage = { path -> withContext(Dispatchers.IO) { decode(File(path)).asImageBitmap() } },
        )
    }

    /** Returns the path of the copy. When copying fails there is no such file, and whoever reads it reports that. */
    private suspend fun copy(uri: Uri, isImage: Boolean = false): String = withContext(Dispatchers.IO) {
        val target = File(File(pickedFiles, UUID.randomUUID().toString()), safeName(uri))
        try {
            target.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri).use { input ->
                if (input == null) throw IOException("The file has no content")
                target.outputStream().use { input.copyTo(it) }
            }
            if (isImage && target.extension.lowercase() !in ImageExtensions) convertToJpeg(target).path else target.path
        } catch (failure: IOException) {
            Log.w("NEXUS", "A chosen file could not be copied", failure)
            target.delete()
            target.path
        } catch (failure: SecurityException) {
            Log.w("NEXUS", "A chosen file may not be read", failure)
            target.path
        }
    }

    /** The name comes from another app, so it must not be able to point to another folder. */
    private fun safeName(uri: Uri): String {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            .orEmpty().substringAfterLast('/').trim().trimStart('.').takeLast(MAX_NAME_LENGTH).ifEmpty { "file" }
        if ('.' in name) return name
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(context.contentResolver.getType(uri))
        return if (extension == null) name else "$name.$extension"
    }

    /** Phones often take photos as HEIC, which Windows cannot show. */
    private fun convertToJpeg(image: File): File {
        val converted = File(image.parentFile, "${image.nameWithoutExtension}.jpg")
        converted.outputStream().use { decode(image).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return converted
    }

    private fun open(path: String) {
        val file = File(path)
        val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "text/plain"
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(FileProvider.getUriForFile(context, "${context.packageName}.files", file), type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (failure: ActivityNotFoundException) {
            throw ProblemException(Problem.NO_APP_FOR_FILE, cause = failure)
        }
    }
}

/** Photos are larger than any screen, so they are read at a lower resolution to save memory. */
private fun decode(file: File): Bitmap {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height))
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
    return BitmapFactory.decodeFile(file.path, options) ?: throw IOException("Not an image")
}

private fun sampleSize(width: Int, height: Int): Int = maxOf(1, (maxOf(width, height) + MAX_IMAGE_SIDE - 1) / MAX_IMAGE_SIDE)
