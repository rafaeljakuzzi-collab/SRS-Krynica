package app.nexus.core.documents

import java.io.IOException
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException
import org.apache.pdfbox.text.PDFTextStripper

internal fun parsePdf(bytes: ByteArray): DocumentContent = try {
    Loader.loadPDF(bytes).use(::readPdf)
} catch (failure: InvalidPasswordException) {
    throw UnreadableDocumentException("The PDF is protected with a password.", failure)
} catch (failure: IOException) {
    throw UnreadableDocumentException("The PDF is damaged or not a PDF.", failure)
}

private fun readPdf(document: PDDocument): DocumentContent {
    if (!document.currentAccessPermission.canExtractContent()) {
        throw UnreadableDocumentException("The PDF does not allow its text to be copied.")
    }
    val stripper = PDFTextStripper()
    return DocumentContent(
        title = document.documentInformation.title,
        author = document.documentInformation.author,
        pageCount = document.numberOfPages,
        sections = (1..document.numberOfPages).map { page ->
            stripper.startPage = page
            stripper.endPage = page
            DocumentContent.Section(page, stripper.getText(document).replace("\r\n", "\n"))
        },
    )
}
