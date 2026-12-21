package app.nexus.core

import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts

/** Writes a PDF with one page for each text. */
internal fun Path.writePdf(
    vararg pages: String,
    title: String? = null,
    author: String? = null,
    password: String? = null,
): Path {
    PDDocument().use { document ->
        document.documentInformation.title = title
        document.documentInformation.author = author
        pages.forEach { text ->
            val page = PDPage().also(document::addPage)
            PDPageContentStream(document, page).use { content ->
                content.beginText()
                content.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 12f)
                content.newLineAtOffset(72f, 700f)
                content.showText(text)
                content.endText()
            }
        }
        if (password != null) document.protect(StandardProtectionPolicy(password, password, AccessPermission()))
        document.save(toFile())
    }
    return this
}

internal fun Path.writeDocx(body: String, coreProperties: String = ""): Path {
    ZipOutputStream(outputStream()).use { zip ->
        zip.putNextEntry(ZipEntry("word/document.xml"))
        zip.write(
            """<?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006"><w:body>$body</w:body></w:document>
            """.trimIndent().toByteArray(),
        )
        zip.putNextEntry(ZipEntry("docProps/core.xml"))
        zip.write(
            """<?xml version="1.0" encoding="UTF-8"?>
            <cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
                xmlns:dc="http://purl.org/dc/elements/1.1/">$coreProperties</cp:coreProperties>
            """.trimIndent().toByteArray(),
        )
    }
    return this
}
