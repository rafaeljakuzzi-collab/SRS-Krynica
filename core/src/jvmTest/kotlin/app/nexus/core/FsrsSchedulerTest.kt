package app.nexus.core

import app.nexus.core.flashcards.CardMemory
import app.nexus.core.flashcards.CardState
import app.nexus.core.flashcards.FsrsScheduler
import app.nexus.core.flashcards.Rating
import app.nexus.core.flashcards.Rating.AGAIN
import app.nexus.core.flashcards.Rating.EASY
import app.nexus.core.flashcards.Rating.GOOD
import app.nexus.core.flashcards.Rating.HARD
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class FsrsSchedulerTest {
    private val scheduler = FsrsScheduler()
    private val start = Instant.parse("2026-01-01T12:00:00Z")

    @Test
    fun `new cards go through the learning steps`() {
        val first = scheduler.schedule(CardMemory.New, GOOD, start)
        assertEquals(CardState.LEARNING to start + 10.minutes, first.memory.state to first.dueAt)

        val second = scheduler.schedule(first.memory, GOOD, first.dueAt)
        assertEquals(CardState.REVIEW, second.memory.state)
        assertTrue((second.dueAt - first.dueAt).inWholeDays >= 1)
    }

    /** The ratings and intervals come from the tests that the FSRS project publishes with its library. */
    @Test
    fun `gives the reference intervals of the FSRS project`() {
        val ratings = List(6) { GOOD } + List(2) { AGAIN } + List(5) { GOOD }
        var reviewedAt = Instant.parse("2022-11-29T12:30:00Z")
        var memory = CardMemory.New

        val days = ratings.map { rating ->
            val next = scheduler.schedule(memory, rating, reviewedAt)
            val interval = (next.dueAt - reviewedAt).inWholeDays
            memory = next.memory
            reviewedAt = next.dueAt
            interval
        }

        assertEquals(listOf<Long>(0, 4, 14, 45, 135, 372, 0, 0, 2, 5, 10, 20, 40), days)
    }

    /** The formulas are the published FSRS-6 ones, written out here independently of the library. */
    @Test
    fun `matches the FSRS-6 formulas for a first and a later review`() {
        val w = listOf(
            0.2172, 1.1771, 3.2602, 16.1507, 7.0114, 0.57, 2.0966, 0.0069, 1.5261, 0.112, 1.0178, 1.849,
            0.1133, 0.3127, 2.2934, 0.2191, 3.0004, 0.7536, 0.3332, 0.1437, 0.2,
        )
        val first = scheduler.schedule(CardMemory.New, EASY, start)
        val stability = w[3]
        val difficulty = (w[4] - Math.exp(w[5] * 3) + 1).coerceIn(1.0, 10.0)
        assertClose(stability, first.memory.stability)
        assertClose(difficulty, first.memory.difficulty)
        assertEquals(16, (first.dueAt - start).inWholeDays)

        val later = scheduler.schedule(first.memory, GOOD, first.dueAt)
        val factor = Math.pow(0.9, -1 / w[20]) - 1
        val recall = Math.pow(1 + factor * 16 / stability, -w[20])
        val grown = stability * (
            1 + Math.exp(w[8]) * (11 - difficulty) * Math.pow(stability, -w[9]) * (Math.exp((1 - recall) * w[10]) - 1)
            )
        assertClose(grown, later.memory.stability)
        assertEquals(Math.round(grown), (later.dueAt - first.dueAt).inWholeDays)
    }

    @Test
    fun `a forgotten card is relearned`() {
        val known = scheduler.schedule(CardMemory.New, EASY, start)

        val forgotten = scheduler.schedule(known.memory, AGAIN, known.dueAt)

        assertEquals(CardState.RELEARNING to known.dueAt + 10.minutes, forgotten.memory.state to forgotten.dueAt)
        assertTrue(checkNotNull(forgotten.memory.stability) < checkNotNull(known.memory.stability))
    }

    @Test
    fun `better ratings never bring a card back sooner`() {
        val known = scheduler.schedule(CardMemory.New, EASY, start)

        val dueDates = Rating.entries.map { scheduler.schedule(known.memory, it, known.dueAt).dueAt }

        assertEquals(listOf(AGAIN, HARD, GOOD, EASY), Rating.entries.toList())
        assertEquals(dueDates.sorted(), dueDates)
    }

    private fun assertClose(expected: Double, actual: Double?) =
        assertTrue(abs(expected - checkNotNull(actual)) < 1e-6, "expected $expected but was $actual")
}
