package app.nexus.core

import app.nexus.core.documents.splitText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SplitTextTest {
    @Test
    fun keepsShortTextWhole() = assertEquals(listOf("one two"), splitText("one two", maxLength = 10))

    @Test
    fun returnsNothingForBlankText() = assertEquals(emptyList(), splitText(" \n", maxLength = 10))

    @Test
    fun prefersToSplitAfterALineBreak() =
        assertEquals(listOf("one\n", "two three"), splitText("one\ntwo three", maxLength = 10))

    @Test
    fun splitsBetweenWordsWhenThereIsNoLineBreak() =
        assertEquals(listOf("one two ", "three"), splitText("one two three", maxLength = 10))

    @Test
    fun losesNothingWhenOneWordIsTooLong() {
        val parts = splitText("abcdefghijklm", maxLength = 5)

        assertEquals("abcdefghijklm", parts.joinToString(""))
        assertTrue(parts.all { it.length <= 5 })
    }
}
