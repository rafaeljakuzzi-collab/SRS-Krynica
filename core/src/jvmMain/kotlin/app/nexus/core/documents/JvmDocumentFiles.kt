package app.nexus.core.documents

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.extension
import kotlin.io.path.fileSize
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes

private const val MAX_FILE_BYTES = 300L * 1024 * 1024

/** Keeps each document in its own folder below [appDirectory]. */
internal class JvmDocumentFiles(private val appDirectory: Path) : DocumentFiles {
    override fun read(path: String): LoadedDocument {
        val file = Path(path)
        val format = Format.entries.find { file.extension.lowercase() in it.extensions }
            ?: throw UnreadableDocumentException("Only PDF, DOCX, TXT and Markdown files can be imported.")
        val bytes = readFile(file)
        return LoadedDocument(
            fileName = file.name,
            mediaType = format.mediaType,
            bytes = bytes,
            sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString(),
            content = format.parse(bytes),
        )
    }

    override fun store(documentId: String, document: LoadedDocument): String {
        val target = appDirectory.resolve("documents").resolve(documentId).createDirectories().resolve(document.fileName)
        target.writeBytes(document.bytes)
        return appDirectory.relativize(target).invariantSeparatorsPathString
    }

    override fun absolutePath(storagePath: String): String = appDirectory.resolve(storagePath).toString()

    override fun delete(storagePath: String) {
        val file = appDirectory.resolve(storagePath)
        file.deleteIfExists()
        file.parent.deleteIfExists()
    }

    private fun readFile(file: Path): ByteArray = try {
        if (file.fileSize() > MAX_FILE_BYTES) {
            throw UnreadableDocumentException("The file is larger than ${MAX_FILE_BYTES / 1024 / 1024} MB.")
        }
        file.readBytes()
    } catch (failure: NoSuchFileException) {
        throw UnreadableDocumentException("The file no longer exists.", failure)
    } catch (failure: IOException) {
        throw UnreadableDocumentException("The file could not be read: ${failure.message}", failure)
    }

    private enum class Format(val mediaType: String, val extensions: Set<String>, val parse: (ByteArray) -> DocumentContent) {
        Pdf("application/pdf", setOf("pdf"), ::parsePdf),
        Docx("application/vnd.openxmlformats-officedocument.wordprocessingml.document", setOf("docx"), ::parseDocx),
        PlainText("text/plain", setOf("txt"), ::parseText),
        Markdown("text/markdown", setOf("md", "markdown"), ::parseText),
    }
}

private fun parseText(bytes: ByteArray) = DocumentContent(
    title = null,
    author = null,
    pageCount = null,
    sections = listOf(DocumentContent.Section(pageNumber = null, text = decodeText(bytes))),
)

/** Text files do not name their encoding. Files that are not Unicode are read as Central European Windows text. */
private fun decodeText(bytes: ByteArray): String {
    val text = when {
        bytes.startsWith(0xFF, 0xFE) || bytes.startsWith(0xFE, 0xFF) -> bytes.toString(Charsets.UTF_16)
        else -> try {
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            bytes.toString(Charset.forName("windows-1250"))
        }
    }
    return text.removePrefix("\uFEFF").replace("\r\n", "\n")
}

private fun ByteArray.startsWith(first: Int, second: Int): Boolean =
    size >= 2 && this[0] == first.toByte() && this[1] == second.toByte()
