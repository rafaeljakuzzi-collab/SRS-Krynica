package app.nexus.ui

import app.nexus.core.Problem
import app.nexus.core.ai.AiSettings
import app.nexus.core.flashcards.Choice
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.LessonSource
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionProblemException
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.core.progress.Share
import app.nexus.ui.learn.LessonsStore
import java.util.concurrent.CountDownLatch
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking

class LessonsStoreTest {
    private val temporary = TemporaryCore()
    private val core = temporary.core
    private val server = StubAiServer()
    private var time = Instant.fromEpochMilliseconds(1_800_000_000_000)

    private val choice = QuestionContent(
        QuestionType.CHOICE, Skill.MEMORIZATION, "2 + 2?", choices = listOf(Choice("3", false), Choice("4", true)),
    )
    private val open = QuestionContent(QuestionType.OPEN, Skill.APPLICATION, "Add 5 and 7.", answer = "12")

    @AfterTest
    fun cleanUp() {
        server.close()
        temporary.close()
    }

    @Test
    fun `writes a lesson and leaves out empty choices`() = test { store ->
        store.startNew()
        assertFalse(store.hasUnsavedChanges)
        store.edit { copy(title = " Sums ", body = "Text") }
        store.addQuestion()
        store.editQuestion(0) { copy(prompt = "2 + 2?", choices = listOf(Choice("4", true), Choice("3", false), Choice("", false))) }
        assertTrue(store.hasUnsavedChanges)
        store.save().join()

        assertNull(store.draft)
        val lesson = assertNotNull(core.lessons.lesson(store.lessons.single().id))
        assertEquals("Sums", lesson.title)
        assertEquals(listOf(Choice("4", true), Choice("3", false)), lesson.questions.single().content.choices)
    }

    @Test
    fun `the editor stays open when a question is not finished`() = test { store ->
        store.startNew()
        store.edit { copy(title = "Sums") }
        store.addQuestion()
        store.save().join()

        assertEquals(1 to Problem.QUESTION_MISSING, assertIs<QuestionProblemException>(store.error).run { number to problem })
        assertNotNull(store.draft)
        assertEquals(emptyList(), store.lessons)
    }

    @Test
    fun `editing changes the open lesson`() = test { store ->
        val id = createLesson(choice, open)
        store.open(id).join()
        store.startEditing()
        store.removeQuestion(0)
        store.edit { copy(title = "Changed") }
        store.save().join()

        assertEquals("Changed" to listOf(open), store.lesson?.let { it.title to it.questions.map { question -> question.content } })
    }

    @Test
    fun `practice goes from easy to hard and remembers the answers`() = test { store ->
        val id = createLesson(open, choice)
        store.open(id).join()
        store.startPractice()

        val first = assertNotNull(store.practice)
        assertEquals(choice, first.current?.question?.content)
        store.choose(assertNotNull(first.current).choices.indexOfFirst { it.isCorrect })
        assertNull(store.next(), "The answer is not checked yet")
        store.check()
        assertEquals(AnswerResult.RIGHT, store.practice?.current?.autoGrade())
        store.next()?.join()

        store.type("11")
        store.check()
        time += 5.seconds
        assertNotNull(store.next(AnswerResult.PARTLY)).join()

        val done = assertNotNull(store.practice)
        assertNull(done.current)
        assertEquals(listOf(AnswerResult.RIGHT, AnswerResult.PARTLY), done.results)
        assertEquals(time, core.lessons.lesson(id)?.completedAt)
        val progress = core.progress.load(time)
        assertEquals(Share(1.5, 2), progress.answeredRight)
        assertEquals(5.seconds, progress.timeSpent)
    }

    @Test
    fun `a double click answers one question`() = test { store ->
        store.open(createLesson(choice, choice.copy(prompt = "Again?"), open)).join()
        store.startPractice()
        store.check()

        val clicks = listOf(store.next(), store.next())
        clicks.forEach { it?.join() }

        assertEquals(1, store.practice?.results?.size)
        assertEquals(1, core.progress.load(time).answers)
    }

    @Test
    fun `leaving practice keeps the answer that was already checked`() = test { store ->
        val id = createLesson(choice)
        store.open(id).join()
        store.startPractice()
        store.check()
        store.stopPractice().join()

        assertNull(store.practice)
        assertEquals(1, core.progress.load(time).answers)
        assertNull(core.lessons.lesson(id)?.completedAt)
    }

    @Test
    fun `a lesson without questions is finished by hand`() = test { store ->
        val id = createLesson()
        store.open(id).join()
        store.complete().join()

        assertEquals(time, store.lesson?.completedAt)
        assertEquals(time, core.lessons.lesson(id)?.completedAt)
    }

    @Test
    fun `drafts a lesson from a document without saving it`() = test { store ->
        prepareDocument()
        store.startMaking().join()
        val document = store.documents.single()
        store.chooseDocument(document.id).join()
        assertEquals(1, store.sections.size)
        store.make().join()

        val draft = assertNotNull(store.draft, "${store.error}")
        assertTrue(store.hasUnsavedChanges)
        assertEquals("Rome" to listOf("Who founded Rome?"), draft.title to draft.questions.map { it.prompt })
        assertEquals(emptyList(), core.lessons.lessons(null))

        store.save().join()
        val lesson = assertNotNull(core.lessons.lesson(store.lessons.single().id))
        assertEquals(LessonSource("rome", null, null), lesson.source)
        assertEquals("rome", lesson.questions.single().source?.documentTitle)
        assertFalse(store.making)
    }

    @Test
    fun `stopping the model leaves everything as it was`() = test { store ->
        prepareDocument()
        val gate = CountDownLatch(1).also { server.gate = it }
        store.startMaking().join()
        store.chooseDocument(store.documents.single().id).join()
        val work = store.make()
        store.stopMaking()
        gate.countDown()
        work.join()

        assertNull(store.draft)
        assertNull(store.error)
        assertFalse(store.working || store.making)
    }

    private suspend fun prepareDocument() {
        assertNotNull(core.ai).manager.save(AiSettings(server.address, "writer"))
        core.documents.import(temporary.directory.resolve("rome.md").also { it.writeText("Romulus founded Rome.") }.toString())
        server.answer = """{"title":"Rome","text":"A city.","facts":[],"reasons":[],"tasks":[],""" +
            """"open_questions":[{"question":"Who founded Rome?","answer":"Romulus"}]}"""
    }

    private suspend fun createLesson(vararg questions: QuestionContent): String =
        core.lessons.create(LessonContent("Sums", "How to add.", questions.map { LessonQuestion(it) }), topicId = null)

    private fun test(block: suspend CoroutineScope.(LessonsStore) -> Unit) = runBlocking {
        val store = LessonsStore(core.lessons, core.knowledge, core.documents, core.ai?.lessons, this) { time }
        store.refresh().join()
        block(store)
    }
}
