package app.nexus.core.documents

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

private const val MAX_XML_BYTES = 200 * 1024 * 1024

/** A DOCX file is a ZIP archive. Its text is in one XML file and its title and author in another. */
internal fun parseDocx(bytes: ByteArray): DocumentContent = try {
    val entries = readEntries(bytes, setOf("word/document.xml", "docProps/core.xml"))
    val body = entries["word/document.xml"] ?: throw ProblemException(Problem.NOT_A_DOCX)
    val text = BodyHandler().also { parseXml(body, it) }.text.toString()
    val properties = PropertiesHandler().also { handler -> entries["docProps/core.xml"]?.let { parseXml(it, handler) } }
    DocumentContent(
        title = properties.values["title"],
        author = properties.values["creator"],
        pageCount = null,
        sections = listOf(DocumentContent.Section(pageNumber = null, text = text)),
    )
} catch (failure: IOException) {
    throw ProblemException(Problem.DOCX_DAMAGED, cause = failure)
} catch (failure: SAXException) {
    throw ProblemException(Problem.DOCX_DAMAGED, cause = failure)
}

private fun readEntries(bytes: ByteArray, names: Set<String>): Map<String, ByteArray> =
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        generateSequence { zip.nextEntry }
            .filter { it.name in names }
            .associate { entry ->
                // A small archive can expand to an enormous file, so the size is limited while reading.
                val content = zip.readNBytes(MAX_XML_BYTES + 1)
                if (content.size > MAX_XML_BYTES) throw ProblemException(Problem.DOCUMENT_TOO_LARGE)
                entry.name to content
            }
    }

private fun parseXml(xml: ByteArray, handler: DefaultHandler) {
    val factory = SAXParserFactory.newInstance()
    factory.isNamespaceAware = true
    // Imported files are untrusted. Without a DOCTYPE they cannot refer to other files or expand endlessly.
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    factory.newSAXParser().parse(ByteArrayInputStream(xml), handler)
}

private class BodyHandler : DefaultHandler() {
    val text = StringBuilder()
    private var insideText = false

    /** Word stores some content twice. The fallback is the copy for older programs. */
    private var fallbackDepth = 0

    /** Paragraph settings list tab positions with the same element name as a tab in the text. */
    private var insideTabStops = false

    override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
        when (localName) {
            "Fallback" -> fallbackDepth++
            "t" -> insideText = true
            "tab" -> if (fallbackDepth == 0 && !insideTabStops) text.append('\t')
            "tabs" -> insideTabStops = true
            "br", "cr" -> if (fallbackDepth == 0) text.append('\n')
        }
    }

    override fun characters(characters: CharArray, start: Int, length: Int) {
        if (insideText && fallbackDepth == 0) text.appendRange(characters, start, start + length)
    }

    override fun endElement(uri: String, localName: String, qName: String) {
        when (localName) {
            "Fallback" -> fallbackDepth--
            "t" -> insideText = false
            "tabs" -> insideTabStops = false
            "p" -> if (fallbackDepth == 0) text.append('\n')
        }
    }
}

private class PropertiesHandler : DefaultHandler() {
    val values = mutableMapOf<String, String>()
    private val current = StringBuilder()

    override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
        current.clear()
    }

    override fun characters(characters: CharArray, start: Int, length: Int) {
        current.appendRange(characters, start, start + length)
    }

    override fun endElement(uri: String, localName: String, qName: String) {
        values[localName] = current.toString()
    }
}
