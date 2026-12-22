package app.nexus.core.documents

import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.annotation.RequiresApi
import app.nexus.core.Problem
import app.nexus.core.ProblemException
import java.io.File
import java.io.IOException

/** Android reads the text of a PDF itself since version 15. It does not offer the title and author. */
internal fun parsePdf(bytes: ByteArray, temporaryDirectory: File): DocumentContent {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        throw ProblemException(Problem.PDF_NOT_ON_THIS_ANDROID)
    }
    // PdfRenderer reads only from a file.
    val file = File.createTempFile("import", ".pdf", temporaryDirectory)
    return try {
        file.writeBytes(bytes)
        PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use(::readPdf)
    } catch (failure: SecurityException) {
        throw ProblemException(Problem.PDF_PASSWORD, cause = failure)
    } catch (failure: IOException) {
        throw ProblemException(Problem.PDF_DAMAGED, cause = failure)
    } finally {
        file.delete()
    }
}

@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
private fun readPdf(renderer: PdfRenderer) = DocumentContent(
    title = null,
    author = null,
    pageCount = renderer.pageCount,
    sections = (0 until renderer.pageCount).map { index ->
        val text = renderer.openPage(index).use { page -> page.textContents.joinToString("\n") { it.text } }
        DocumentContent.Section(index + 1, text.replace("\r\n", "\n"))
    },
)
