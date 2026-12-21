package app.nexus.core.documents

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import java.io.IOException
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException
import org.apache.pdfbox.text.PDFTextStripper

internal fun parsePdf(bytes: ByteArray): DocumentContent = try {
    Loader.loadPDF(bytes).use(::readPdf)
} catch (failure: InvalidPasswordException) {
    throw ProblemException(Problem.PDF_PASSWORD, cause = failure)
} catch (failure: IOException) {
    throw ProblemException(Problem.PDF_DAMAGED, cause = failure)
}

private fun readPdf(document: PDDocument): DocumentContent {
    if (!document.currentAccessPermission.canExtractContent()) {
        throw ProblemException(Problem.PDF_COPY_FORBIDDEN)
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
