package app.nexus.core.documents

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.SAXException
import org.xml.sax.ext.DefaultHandler2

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
                entry.name to zip.readAtMost(MAX_XML_BYTES)
            }
    }

/** Java's own `readNBytes` does not exist before Android 13. */
private fun InputStream.readAtMost(limit: Int): ByteArray {
    val content = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < 0) return content.toByteArray()
        content.write(buffer, 0, count)
        if (content.size() > limit) throw ProblemException(Problem.DOCUMENT_TOO_LARGE)
    }
}

private fun parseXml(xml: ByteArray, handler: UntrustedXmlHandler) {
    val factory = SAXParserFactory.newInstance()
    factory.isNamespaceAware = true
    val parser = factory.newSAXParser()
    parser.setProperty("http://xml.org/sax/properties/lexical-handler", handler)
    parser.parse(ByteArrayInputStream(xml), handler)
}

/**
 * Imported files are untrusted. Without a DOCTYPE they cannot refer to other files or expand endlessly. Android's parser
 * does not know the setting that forbids a DOCTYPE, so it is refused here.
 */
private open class UntrustedXmlHandler : DefaultHandler2() {
    override fun startDTD(name: String?, publicId: String?, systemId: String?) = throw SAXException("DOCTYPE is not allowed")
}

private class BodyHandler : UntrustedXmlHandler() {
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

private class PropertiesHandler : UntrustedXmlHandler() {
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
