package app.nexus.core

import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Rating
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.AnswerResult.PARTLY
import app.nexus.core.lessons.AnswerResult.RIGHT
import app.nexus.core.lessons.AnswerResult.WRONG
import app.nexus.core.lessons.ExamResult
import app.nexus.core.lessons.GivenAnswer
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.core.progress.Achievement
import app.nexus.core.progress.Share
import app.nexus.core.progress.longestStreak
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalPathApi::class)
class ProgressRepositoryTest {
    private val directory: Path = createTempDirectory("nexus-progress")
    private val core = openNexusCore(directory.resolve("nexus.db"))
    private val now = Clock.System.now()

    @AfterTest
    fun cleanUp() {
        core.close()
        directory.deleteRecursively()
    }

    @Test
    fun `there is nothing to say before the first answer`() = runBlocking {
        val progress = core.progress.load(now)

        assertEquals(0L to 0, progress.xp to progress.streakDays)
        assertNull(progress.recalled)
        assertNull(progress.answeredRight)
        assertEquals(emptyList(), progress.topics + progress.weakAreas)
        assertTrue(progress.achievements.values.all { it == null })
    }

    @Test
    fun `estimates each skill of a topic from the latest answers`() = runBlocking {
        val topic = topic("Lists")
        val (first, second) = questions(topic, Skill.UNDERSTANDING, 2)
        answer(first, WRONG, now - 2.days)
        answer(first, RIGHT, now - 1.days)
        answer(second, PARTLY, now)
        val forgotten = card(topic)
        review(forgotten, Rating.GOOD, now - 2.days)
        review(forgotten, Rating.AGAIN, now - 1.days)
        review(card(topic), Rating.HARD, now)

        val progress = core.progress.load(now).topics.single()

        assertEquals("Python" to "Lists", progress.topic?.subject to progress.topic?.name)
        assertEquals(mapOf(Skill.MEMORIZATION to Share(1.0, 2), Skill.UNDERSTANDING to Share(1.5, 2)), progress.skills)
    }

    @Test
    fun `leaves out what was deleted`() = runBlocking {
        val topic = topic("Lists")
        val question = questions(topic, Skill.APPLICATION, 1).single()
        answer(question, RIGHT, now)
        val card = card(topic)
        review(card, Rating.GOOD, now)

        core.flashcards.delete(card)
        core.lessons.lessons(null).forEach { core.lessons.delete(it.id) }

        val progress = core.progress.load(now)
        assertEquals(emptyList(), progress.topics)
        assertEquals(1L to 1L, progress.reviews to progress.answers)
    }

    @Test
    fun `names the weakest skills once there are enough answers`() = runBlocking {
        val weak = topic("Weak")
        val weaker = topic("Weaker")
        questions(weak, Skill.APPLICATION, 3).zip(listOf(RIGHT, WRONG, WRONG)).forEach { (id, result) -> answer(id, result, now) }
        questions(weaker, Skill.MEMORIZATION, 3).forEach { answer(it, WRONG, now) }
        questions(topic("Too few answers"), Skill.APPLICATION, 2).forEach { answer(it, WRONG, now) }
        questions(topic("Good"), Skill.APPLICATION, 4).zip(listOf(RIGHT, RIGHT, RIGHT, WRONG))
            .forEach { (id, result) -> answer(id, result, now) }

        val areas = core.progress.load(now).weakAreas

        assertEquals(
            listOf(Triple("Weaker", Skill.MEMORIZATION, Share(0.0, 3)), Triple("Weak", Skill.APPLICATION, Share(1.0, 3))),
            areas.map { Triple(it.topic?.name, it.skill, it.share) },
        )
    }

    @Test
    fun `counts a card as recalled only after at least a day`() = runBlocking {
        val card = card(null)
        review(card, Rating.GOOD, now - 40.days)
        review(card, Rating.AGAIN, now - 35.days)
        review(card, Rating.GOOD, now - 10.days)
        review(card, Rating.GOOD, now - 10.days + 1.hours)
        review(card, Rating.AGAIN, now - 5.days)

        assertEquals(Share(1.0, 2), core.progress.load(now).recalled)
    }

    @Test
    fun `measures the last 30 days of answers`() = runBlocking {
        val (first, second) = questions(null, Skill.APPLICATION, 2)
        answer(first, WRONG, now - 31.days)
        answer(first, RIGHT, now - 2.days)
        answer(second, PARTLY, now)

        val progress = core.progress.load(now)

        assertEquals(Share(1.5, 2), progress.answeredRight)
        assertEquals(2, progress.activeDays)
        assertEquals(3L, progress.answers)
    }

    @Test
    fun `adds up the time without counting breaks`() = runBlocking {
        val question = questions(null, Skill.APPLICATION, 1).single()
        answer(question, RIGHT, now, 30.seconds)
        answer(question, RIGHT, now, 9.hours)
        core.flashcards.answer(card(null), Rating.GOOD, now, 10.seconds)
        core.lessons.saveExam(ExamResult(null, now - 10.minutes, now, listOf(GivenAnswer(question, "", WRONG))))

        assertEquals(30.seconds + 5.minutes + 10.seconds + 5.minutes, core.progress.load(now).timeSpent)
    }

    @Test
    fun `gives points for work and keeps them when lessons are deleted`() = runBlocking {
        val question = questions(null, Skill.APPLICATION, 1).single()
        val lesson = core.lessons.lessons(null).single().id
        answer(question, WRONG, now)
        review(card(null), Rating.AGAIN, now)
        core.lessons.complete(lesson, now)
        core.lessons.saveExam(ExamResult(null, now, now, listOf(GivenAnswer(question, "", WRONG))))
        val xp = core.progress.load(now).xp

        core.lessons.delete(lesson)

        assertEquals(1L + 2 * 2 + 10 + 20, xp)
        assertEquals(xp, core.progress.load(now).xp)
    }

    @Test
    fun `remembers when an achievement was earned`() = runBlocking {
        val card = card(null)
        (0..6).forEach { review(card, Rating.GOOD, now - it.days) }

        val earned = core.progress.load(now).achievements.filterValues { it != null }.keys
        assertEquals(setOf(Achievement.FIRST_REVIEW, Achievement.SEVEN_DAYS), earned)

        val later = core.progress.load(now + 20.days)
        assertEquals(0, later.streakDays)
        val earnedAt = assertNotNull(later.achievements[Achievement.SEVEN_DAYS])
        assertEquals(now.toEpochMilliseconds(), earnedAt.toEpochMilliseconds())
    }

    @Test
    fun `finds the longest row of days`() {
        assertEquals(0, longestStreak(emptySet()))
        assertEquals(3, longestStreak(setOf(9L, 1, 2, 4, 5, 6)))
    }

    @Test
    fun `a day with a lesson counts for the days in a row`() = runBlocking {
        val question = questions(null, Skill.APPLICATION, 1).single()
        answer(question, WRONG, now - 1.days)
        review(card(null), Rating.GOOD, now - 2.days)
        core.lessons.complete(core.lessons.lessons(null).single().id, now)

        assertEquals(3, core.progress.load(now).streakDays)
        val dashboard = core.dashboard.loadSummary(now)
        assertEquals(3 to 0L, dashboard.streakDays to dashboard.reviewsToday)
    }

    private suspend fun topic(name: String): String {
        val subject = core.knowledge.outline().firstOrNull()?.id ?: core.knowledge.createSubject("Python")
        return core.knowledge.createTopic(subject, null, name)
    }

    private suspend fun questions(topicId: String?, skill: Skill, count: Int): List<String> {
        val questions = List(count) { LessonQuestion(QuestionContent(QuestionType.OPEN, skill, "Question $it", "Answer")) }
        val id = core.lessons.create(LessonContent("Lesson", "", questions), topicId)
        return assertNotNull(core.lessons.lesson(id)).questions.map { it.id }
    }

    private suspend fun answer(questionId: String, result: AnswerResult, at: kotlin.time.Instant, duration: Duration = 1.seconds) =
        core.lessons.answer(GivenAnswer(questionId, "", result), at, duration)

    private suspend fun card(topicId: String?): String =
        core.flashcards.create(CardContent(CardType.BASIC, "Question", "Answer"), topicId)

    private suspend fun review(cardId: String, rating: Rating, at: kotlin.time.Instant) =
        core.flashcards.answer(cardId, rating, at, 1.seconds)
}
