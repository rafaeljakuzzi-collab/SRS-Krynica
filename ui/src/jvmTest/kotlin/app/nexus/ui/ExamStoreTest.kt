package app.nexus.ui

import app.nexus.core.flashcards.Choice
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.ui.learn.ExamStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

class ExamStoreTest {
    private val temporary = TemporaryCore()
    private val core = temporary.core
    private var time = Instant.fromEpochMilliseconds(1_800_000_000_000)
    private val questions = listOf(
        QuestionContent(QuestionType.CHOICE, Skill.MEMORIZATION, "2 + 2?", choices = listOf(Choice("3", false), Choice("4", true))),
        QuestionContent(QuestionType.OPEN, Skill.UNDERSTANDING, "Why?", answer = "Because"),
        QuestionContent(QuestionType.OPEN, Skill.APPLICATION, "Add 5 and 7.", answer = "12"),
    )

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `grades what it can and leaves the rest to the user`() = test { store ->
        store.start().join()
        val exam = assertNotNull(store.exam)
        store.choose(0, exam.attempts[0].choices.indexOfFirst { it.isCorrect })
        store.type(1, "I think so")
        time += 10.minutes
        store.handIn()

        assertEquals(mapOf(0 to AnswerResult.RIGHT, 2 to AnswerResult.WRONG), store.exam?.marks)
        assertNull(store.save(), "One answer is not judged yet")
        store.mark(1, AnswerResult.PARTLY)
        store.type(1, "changed after the end")
        assertEquals("I think so", store.exam?.attempts?.get(1)?.text)
        assertNotNull(store.save()).join()

        assertNull(store.exam)
        assertEquals(listOf(1.5, 3, time), store.history.single().run { listOf(points, questionCount, endedAt) })
    }

    @Test
    fun `an abandoned exam is not stored`() = test { store ->
        store.start().join()
        store.abandon()

        assertNull(store.exam)
        store.refresh().join()
        assertEquals(emptyList(), store.history)
    }

    @Test
    fun `says how many questions a topic has`() = test { store ->
        val topic = core.knowledge.createTopic(core.knowledge.createSubject("Maths"), null, "Empty")
        assertEquals(3, store.available)

        store.chooseTopic(topic).join()

        assertEquals(0, store.available)
        store.start().join()
        assertNull(store.exam)
    }

    private fun test(block: suspend CoroutineScope.(ExamStore) -> Unit) = runBlocking {
        core.lessons.create(LessonContent("Sums", "", questions.map { LessonQuestion(it) }), topicId = null)
        val store = ExamStore(core.lessons, core.knowledge, this) { time }
        store.refresh().join()
        block(store)
    }
}
