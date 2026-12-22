package app.nexus.core

import app.nexus.core.flashcards.CardSource
import app.nexus.core.flashcards.Choice
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.Attempt
import app.nexus.core.lessons.ExamResult
import app.nexus.core.lessons.GivenAnswer
import app.nexus.core.lessons.Lesson
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.LessonSource
import app.nexus.core.lessons.PartRange
import app.nexus.core.lessons.Question
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionProblemException
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.core.lessons.pickEvenly
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalPathApi::class)
class LessonRepositoryTest {
    private val directory: Path = createTempDirectory("nexus-lessons")
    private val databaseFile = directory.resolve("data").resolve("nexus.db")
    private val core = openNexusCore(databaseFile)
    private val lessons = core.lessons
    private val now = Instant.fromEpochMilliseconds(1_800_000_000_000)

    private val choice = QuestionContent(
        QuestionType.CHOICE, Skill.MEMORIZATION, "2 + 2?", explanation = "Count.",
        choices = listOf(Choice("3", false), Choice("4", true)),
    )
    private val open = QuestionContent(QuestionType.OPEN, Skill.APPLICATION, "Add 5 and 7.", answer = "12")

    @AfterTest
    fun cleanUp() {
        core.close()
        directory.deleteRecursively()
    }

    @Test
    fun `stores a lesson with its questions in order`() = runBlocking {
        val id = lessons.create(lessonOf(open, choice), topicId = null)

        val lesson = lesson(id)
        assertEquals("Sums" to "How to add.", lesson.title to lesson.body)
        assertEquals(listOf(open, choice), lesson.questions.map { it.content })
        val summary = lessons.lessons(null).single()
        assertEquals(listOf(id, "Sums", 2L, null), summary.run { listOf(this.id, title, questionCount, completedAt) })
    }

    @Test
    fun `refuses unfinished lessons and says which question is wrong`() = runBlocking {
        assertProblem(Problem.TITLE_MISSING) { lessons.create(lessonOf().copy(title = " "), null) }
        val broken = mapOf(
            choice.copy(prompt = "") to Problem.QUESTION_MISSING,
            choice.copy(choices = listOf(Choice("4", true))) to Problem.TOO_FEW_CHOICES,
            choice.copy(choices = listOf(Choice("3", false), Choice("4", false))) to Problem.NO_CORRECT_CHOICE,
            open.copy(answer = " ") to Problem.ANSWER_MISSING,
        )
        for ((question, problem) in broken) {
            val failure = assertFailsWith<QuestionProblemException> { lessons.create(lessonOf(choice, question), null) }
            assertEquals(2 to problem, failure.number to failure.problem)
        }
        assertEquals(emptyList(), lessons.lessons(null))
    }

    @Test
    fun `editing keeps the answers of the questions that stay`() = runBlocking {
        val id = lessons.create(lessonOf(choice, open), null)
        val (first, second) = lesson(id).questions
        lessons.answer(GivenAnswer(second.id, "12", AnswerResult.RIGHT), now, 5.seconds)

        val changed = open.copy(prompt = "Add 5 and 8.", answer = "13")
        lessons.update(
            id,
            LessonContent("Adding", "New text", listOf(LessonQuestion(changed, second.id), LessonQuestion(choice.copy(prompt = "New?")))),
        )

        val lesson = lesson(id)
        assertEquals("Adding" to "New text", lesson.title to lesson.body)
        assertEquals(listOf(changed, choice.copy(prompt = "New?")), lesson.questions.map { it.content })
        assertEquals(second.id, lesson.questions.first().id)
        assertTrue(lesson.questions.none { it.id == first.id })
        assertEquals(listOf("RIGHT"), column("SELECT result FROM question_answer WHERE question_id = '${second.id}'"))
    }

    @Test
    fun `an edit that fails changes nothing`() = runBlocking {
        val id = lessons.create(lessonOf(choice), null)
        val before = lesson(id)

        assertFailsWith<NoSuchElementException> {
            lessons.update(id, LessonContent("Other", "", listOf(LessonQuestion(open, id = "not in this lesson"))))
        }

        assertEquals(before, lesson(id))
    }

    @Test
    fun `finds lessons by topic and keeps them when the topic is deleted`() = runBlocking {
        val subject = core.knowledge.createSubject("Maths")
        val topic = core.knowledge.createTopic(subject, null, "Sums")
        val filed = lessons.create(lessonOf(choice), topic)
        val other = lessons.create(lessonOf(), null)

        assertEquals(listOf(filed), lessons.lessons(topic).map { it.id })
        lessons.move(other, topic)
        assertEquals(setOf(filed, other), lessons.lessons(topic).map { it.id }.toSet())

        core.knowledge.deleteTopic(topic)

        assertEquals(listOf(null, null), lessons.lessons(null).map { it.topicId })
    }

    @Test
    fun `deleted lessons disappear, also from exams`() = runBlocking {
        val id = lessons.create(lessonOf(choice), null)

        lessons.delete(id)

        assertNull(lessons.lesson(id))
        assertEquals(emptyList(), lessons.lessons(null))
        assertEquals(0, lessons.questionCount(null))
        assertFailsWith<NoSuchElementException> { lessons.delete(id) }
        Unit
    }

    @Test
    fun `shows where a lesson and its questions come from`() = runBlocking {
        val file = directory.resolve("sums.txt").also { it.writeText("Two and two are four.") }
        core.documents.import("$file")
        val document = core.documents.documents().single()
        val part = core.documents.parts(document.id).single()

        val id = lessons.create(
            LessonContent("Sums", "", listOf(LessonQuestion(choice, sourcePartId = part.id))),
            topicId = null,
            source = PartRange(part.id, part.id),
        )

        assertEquals(LessonSource("sums", null, null), lesson(id).source)
        assertEquals(CardSource("sums", null), lesson(id).questions.single().source)
        core.documents.delete(document.id)
        assertNull(lesson(id).source)
        assertNull(lesson(id).questions.single().source)
    }

    @Test
    fun `remembers when a lesson was last finished`() = runBlocking {
        val id = lessons.create(lessonOf(), null)

        lessons.complete(id, now)

        assertEquals(now, lesson(id).completedAt)
        assertEquals(now, lessons.lessons(null).single().completedAt)
    }

    @Test
    fun `an exam covers the topic and its subtopics, from easy to hard`() = runBlocking {
        val subject = core.knowledge.createSubject("Maths")
        val topic = core.knowledge.createTopic(subject, null, "Numbers")
        val subtopic = core.knowledge.createTopic(subject, topic, "Sums")
        val why = open.copy(skill = Skill.UNDERSTANDING, prompt = "Why?")
        lessons.create(lessonOf(open, why), topic)
        lessons.create(lessonOf(choice), subtopic)
        lessons.create(lessonOf(choice.copy(prompt = "Elsewhere")), null)

        assertEquals(3, lessons.questionCount(topic))
        assertEquals(1, lessons.questionCount(subtopic))
        assertEquals(4, lessons.questionCount(null))
        assertEquals(listOf(choice, why, open), lessons.examQuestions(topic, 10).map { it.content })
        assertEquals(2, lessons.examQuestions(topic, 2).size)
    }

    @Test
    fun `a short exam tests every skill`() {
        val questions = Skill.entries.flatMap { skill -> List(5) { Question("$skill$it", open.copy(skill = skill), null) } }

        val picked = pickEvenly(questions.drop(3), 5, Random(1))

        assertEquals(listOf(2, 2, 1), Skill.entries.map { skill -> picked.count { it.content.skill == skill } })
        assertEquals(picked.sortedBy { it.content.skill }, picked)
        assertEquals(5, picked.distinct().size)
    }

    @Test
    fun `keeps the results of exams`() = runBlocking {
        val subject = core.knowledge.createSubject("Maths")
        val topic = core.knowledge.createTopic(subject, null, "Sums")
        val (first, second, third) = lesson(lessons.create(lessonOf(choice, open, open), topic)).questions
        val answers = listOf(
            GivenAnswer(first.id, "4", AnswerResult.RIGHT),
            GivenAnswer(second.id, "about 12", AnswerResult.PARTLY),
            GivenAnswer(third.id, "", AnswerResult.WRONG),
        )

        lessons.saveExam(ExamResult(topic, now, now + 10.minutes, answers))
        lessons.saveExam(ExamResult(null, now + 20.minutes, now + 30.minutes, answers.take(1)))

        val (latest, earlier) = lessons.exams()
        assertEquals(listOf(null, now + 30.minutes, 1.0, 1), latest.run { listOf(topicName, endedAt, points, questionCount) })
        assertEquals(listOf("Sums", now + 10.minutes, 1.5, 3), earlier.run { listOf(topicName, endedAt, points, questionCount) })
    }

    @Test
    fun `an exam that cannot be saved leaves nothing behind`() = runBlocking {
        val question = lesson(lessons.create(lessonOf(choice), null)).questions.single()
        val answers = listOf("missing", question.id).map { GivenAnswer(it, "", AnswerResult.WRONG) }.reversed()

        assertFailsWith<Exception> { lessons.saveExam(ExamResult(null, now, now, answers)) }

        assertEquals(emptyList(), lessons.exams())
        assertEquals(listOf("0"), column("SELECT count(*) FROM question_answer"))
    }

    @Test
    fun `grades choices, and leaves open answers to the user`() {
        val several = choice.copy(choices = listOf(Choice("a", true), Choice("b", false), Choice("c", true)))
        fun attempt(content: QuestionContent) = Attempt(Question("q", content, null), content.choices)

        assertEquals(AnswerResult.RIGHT, attempt(choice).choose(0).choose(1).autoGrade())
        assertEquals(AnswerResult.WRONG, attempt(choice).choose(0).autoGrade())
        assertEquals(AnswerResult.WRONG, attempt(choice).autoGrade())
        assertEquals(AnswerResult.RIGHT, attempt(several).choose(2).choose(0).autoGrade())
        assertEquals(AnswerResult.WRONG, attempt(several).choose(0).autoGrade())
        assertEquals(AnswerResult.WRONG, attempt(several).choose(0).choose(2).choose(0).autoGrade())
        assertNull(attempt(open).copy(text = "12").autoGrade())
        assertEquals("a; c", attempt(several).choose(2).choose(0).answerText)
        assertEquals("12", attempt(open).copy(text = " 12 ").answerText)
    }

    private fun lessonOf(vararg questions: QuestionContent) =
        LessonContent("Sums", "How to add.", questions.map { LessonQuestion(it) })

    private suspend fun lesson(id: String): Lesson = assertNotNull(lessons.lesson(id))

    private suspend fun assertProblem(problem: Problem, action: suspend () -> Unit) =
        assertEquals(problem, assertFailsWith<ProblemException> { action() }.problem)

    private fun column(sql: String): List<String> = DriverManager.getConnection("jdbc:sqlite:$databaseFile").use { connection ->
        connection.createStatement().executeQuery(sql).use { rows ->
            buildList { while (rows.next()) add(rows.getString(1)) }
        }
    }
}
