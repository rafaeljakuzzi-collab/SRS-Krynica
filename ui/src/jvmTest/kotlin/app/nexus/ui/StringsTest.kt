package app.nexus.ui

import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.documents.ImportResult
import app.nexus.core.flashcards.Rating
import app.nexus.ui.language.Language
import app.nexus.ui.language.Strings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class StringsTest {
    private val english = Strings(Language.English)
    private val polish = Strings(Language.Polish)

    @Test
    fun `describes how long something takes`() {
        val durations = listOf(20.seconds, 10.minutes, 5.hours, 1.days, 16.days, 60.days, 160.days, 800.days)

        assertEquals(
            listOf("1 min", "10 min", "5 h", "1 day", "16 days", "2 months", "5 months", "2.2 years"),
            durations.map(english::duration),
        )
        assertEquals(
            listOf("1 min", "10 min", "5 h", "1 dzień", "16 dni", "2 miesiące", "5 miesięcy", "2,2 roku"),
            durations.map(polish::duration),
        )
        assertEquals("Dobre, 2 dni temu, następny termin za 1 miesiąc", polish.pastReview(Rating.GOOD, 2.days, 45.days))
    }

    @Test
    fun `uses the right Polish plural`() {
        assertEquals(
            listOf("1 strona", "2 strony", "5 stron", "12 stron", "21 stron", "22 strony", "112 stron"),
            listOf<Long>(1, 2, 5, 12, 21, 22, 112).map(polish::pageCount),
        )
    }

    @Test
    fun `reports an import in Polish`() {
        val results = listOf(
            "a.pdf" to ImportResult.Imported("A", hasText = true),
            "b.pdf" to ImportResult.Failed(ProblemException(Problem.PDF_PASSWORD)),
            "c.pdf" to ImportResult.AlreadyImported("C"),
        )

        assertEquals(
            listOf(
                "Zaimportowano 1 dokument.",
                "Nie zaimportowano b.pdf. Plik PDF jest chroniony hasłem.",
                "c.pdf jest już zaimportowany jako „C”.",
            ),
            polish.importReport(results),
        )
    }

    @Test
    fun `keeps the message of unexpected errors`() {
        assertEquals("disk full", polish.describe(IllegalStateException("disk full")))
        assertEquals("Ten element już nie istnieje.", polish.describe(NoSuchElementException("Card 1")))
    }
}
