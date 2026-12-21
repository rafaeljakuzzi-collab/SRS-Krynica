package app.nexus.core.documents

/**
 * Splits [text] into parts of at most [maxLength] characters, after a line break or else between words.
 * Joining the parts gives the text back. Blank text has no parts.
 */
internal fun splitText(text: String, maxLength: Int): List<String> {
    if (text.isBlank()) return emptyList()
    val parts = mutableListOf<String>()
    var start = 0
    while (text.length - start > maxLength) {
        val window = text.substring(start, start + maxLength)
        val lineEnd = window.lastIndexOf('\n') + 1
        val wordEnd = window.indexOfLast { it.isWhitespace() } + 1
        val length = listOf(lineEnd, wordEnd).firstOrNull { it > 0 } ?: maxLength
        parts += window.substring(0, length)
        start += length
    }
    parts += text.substring(start)
    return parts
}
