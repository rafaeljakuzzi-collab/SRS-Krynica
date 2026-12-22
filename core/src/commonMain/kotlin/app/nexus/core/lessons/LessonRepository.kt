package app.nexus.core.lessons

import app.nexus.core.flashcards.CardSource
import kotlin.time.Duration
import kotlin.time.Instant

data class LessonSummary(
    val id: String,
    val topicId: String?,
    val title: String,
    val questionCount: Long,
    /** When the user last finished the lesson. */
    val completedAt: Instant?,
)

/** [source] is null when the question was not made from a document, or the document was deleted. */
data class Question(val id: String, val content: QuestionContent, val source: CardSource?)

/** The document that a lesson was made from. Pages are null when the document has none. */
data class LessonSource(val documentTitle: String, val firstPage: Long?, val lastPage: Long?)

data class Lesson(
    val id: String,
    val topicId: String?,
    val title: String,
    val body: String,
    val questions: List<Question>,
    val source: LessonSource?,
    val completedAt: Instant?,
)

/** The first and last part of a document that a lesson was made from. */
data class PartRange(val firstPartId: String, val lastPartId: String)

data class GivenAnswer(val questionId: String, val text: String, val result: AnswerResult)

/** [topicId] is null for an exam over every topic. */
data class ExamResult(val topicId: String?, val startedAt: Instant, val endedAt: Instant, val answers: List<GivenAnswer>)

/** [topicName] is null for an exam over every topic. */
data class ExamSummary(
    val id: String,
    val topicName: String?,
    val endedAt: Instant,
    val points: Double,
    val questionCount: Int,
)

/** Lessons, their questions and exams. Changing an item that does not exist throws [NoSuchElementException]. */
interface LessonRepository {
    /** Newest first. Null gives the lessons of every topic. */
    suspend fun lessons(topicId: String?): List<LessonSummary>
    suspend fun lesson(id: String): Lesson?

    /** Throws [QuestionProblemException] when a question is not finished. */
    suspend fun create(content: LessonContent, topicId: String?, source: PartRange? = null): String

    /** Questions that are not in [content] any more are deleted. The others keep their history. */
    suspend fun update(id: String, content: LessonContent)
    suspend fun move(id: String, topicId: String?)
    suspend fun delete(id: String)
    suspend fun complete(id: String, now: Instant)

    /** Remembers an answer given outside of an exam. */
    suspend fun answer(answer: GivenAnswer, now: Instant, duration: Duration)

    /** The questions an exam can draw from. Those of subtopics are included, and null means every topic. */
    suspend fun questionCount(topicId: String?): Int

    /** At most [count] random questions, spread over the skills and ordered from easy to hard. */
    suspend fun examQuestions(topicId: String?, count: Int): List<Question>
    suspend fun saveExam(result: ExamResult)

    /** Latest first. */
    suspend fun exams(): List<ExamSummary>
}
