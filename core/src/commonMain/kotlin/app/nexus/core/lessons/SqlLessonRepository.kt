package app.nexus.core.lessons

import app.cash.sqldelight.db.QueryResult
import app.nexus.core.Problem
import app.nexus.core.ProblemException
import app.nexus.core.database.Lesson as LessonRow
import app.nexus.core.database.NexusDatabase
import app.nexus.core.database.Question as QuestionRow
import app.nexus.core.flashcards.CardSource
import app.nexus.core.flashcards.Choice
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@OptIn(ExperimentalUuidApi::class)
internal class SqlLessonRepository(
    private val database: NexusDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
) : LessonRepository {
    private val queries = database.lessonsQueries

    override suspend fun lessons(topicId: String?): List<LessonSummary> = read {
        queries.liveLessons(topicId).executeAsList().map {
            LessonSummary(it.id, it.topic_id, it.title, it.question_count, it.completed_at?.let(Instant::fromEpochMilliseconds))
        }
    }

    override suspend fun lesson(id: String): Lesson? = read {
        queries.liveLesson(id).executeAsOneOrNull()?.let { row ->
            Lesson(
                id = row.id,
                topicId = row.topic_id,
                title = row.title,
                body = row.body,
                questions = queries.liveQuestions(id).executeAsList().map(::toQuestion),
                source = sourceOf(row),
                completedAt = row.completed_at?.let(Instant::fromEpochMilliseconds),
            )
        }
    }

    override suspend fun create(content: LessonContent, topicId: String?, source: PartRange?): String {
        requireValid(content)
        return write { now ->
            val id = newId()
            queries.insertLesson(id, topicId, content.title, content.body, source?.firstPartId, source?.lastPartId, now)
            saveQuestions(id, content.questions, now)
            id
        }
    }

    override suspend fun update(id: String, content: LessonContent) {
        requireValid(content)
        write { now ->
            queries.updateLesson(content.title, content.body, now, id).requireChanged(id)
            val kept = content.questions.mapNotNull { it.id }.toSet()
            queries.liveQuestions(id).executeAsList().filter { it.id !in kept }.forEach { queries.deleteQuestion(now, it.id) }
            saveQuestions(id, content.questions, now)
        }
    }

    override suspend fun move(id: String, topicId: String?) = write { now ->
        queries.moveLesson(topicId, now, id).requireChanged(id)
    }

    override suspend fun delete(id: String) = write { now -> queries.deleteLesson(now, id).requireChanged(id) }

    override suspend fun complete(id: String, now: Instant) = write { writtenAt ->
        queries.completeLesson(now.toEpochMilliseconds(), writtenAt, id).requireChanged(id)
    }

    override suspend fun answer(answer: GivenAnswer, now: Instant, duration: Duration) = write { writtenAt ->
        insertAnswer(answer, sessionId = null, now, duration, writtenAt)
    }

    override suspend fun questionCount(topicId: String?): Int = read { questionsIn(topicId).size }

    override suspend fun examQuestions(topicId: String?, count: Int): List<Question> = read {
        pickEvenly(questionsIn(topicId), count, Random)
    }

    override suspend fun saveExam(result: ExamResult) = write { writtenAt ->
        val id = newId()
        val endedAt = result.endedAt.toEpochMilliseconds()
        queries.insertExam(id, result.topicId, result.startedAt.toEpochMilliseconds(), endedAt, writtenAt)
        result.answers.forEach { insertAnswer(it, id, result.endedAt, duration = null, writtenAt) }
    }

    override suspend fun exams(): List<ExamSummary> = read {
        val results = queries.examResults().executeAsList().groupBy({ it.learning_session_id }, { AnswerResult.valueOf(it.result) })
        queries.exams().executeAsList().map { exam ->
            val answers = results[exam.id].orEmpty()
            ExamSummary(
                id = exam.id,
                topicName = exam.topic_name,
                endedAt = Instant.fromEpochMilliseconds(checkNotNull(exam.ended_at) { "Exam ${exam.id} has no end." }),
                points = answers.sumOf { it.points },
                questionCount = answers.size,
            )
        }
    }

    private fun questionsIn(topicId: String?): List<Question> {
        val topics = topicId?.let(::withSubtopics)
        return queries.questionsForExam { id, lessonId, conceptId, sourceChunkId, type, prompt, answer, explanation,
            createdAt, updatedAt, version, deletedAt, skill, position, topic ->
            val row = QuestionRow(
                id, lessonId, conceptId, sourceChunkId, type, prompt, answer, explanation,
                createdAt, updatedAt, version, deletedAt, skill, position,
            )
            topic to row
        }.executeAsList().filter { (topic, _) -> topics == null || topic in topics }.map { (_, row) -> toQuestion(row) }
    }

    private fun withSubtopics(topicId: String): Set<String> {
        val children = database.knowledgeQueries.liveTopics().executeAsList().groupBy({ it.parent_topic_id }, { it.id })
        fun collect(id: String): List<String> = listOf(id) + children[id].orEmpty().flatMap(::collect)
        return collect(topicId).toSet()
    }

    private fun saveQuestions(lessonId: String, questions: List<LessonQuestion>, now: Long) {
        questions.forEachIndexed { index, question ->
            val content = question.content
            val position = index.toLong()
            val id = question.id ?: newId()
            if (question.id == null) {
                queries.insertQuestion(
                    id, lessonId, question.sourcePartId, content.type.name, content.skill.name,
                    content.prompt, content.answer, content.explanation, position, now,
                )
            } else {
                queries.updateQuestion(
                    content.type.name, content.skill.name, content.prompt, content.answer,
                    content.explanation, position, now, id, lessonId,
                ).requireChanged(id)
            }
            if (content.choices != choicesOf(id)) {
                queries.deleteQuestionChoices(now, id)
                content.choices.forEachIndexed { place, choice ->
                    queries.insertQuestionChoice(newId(), id, place.toLong(), choice.text, if (choice.isCorrect) 1 else 0, now)
                }
            }
        }
    }

    private fun insertAnswer(answer: GivenAnswer, sessionId: String?, answeredAt: Instant, duration: Duration?, writtenAt: Long) {
        queries.insertAnswer(
            id = newId(),
            questionId = answer.questionId,
            sessionId = sessionId,
            answer = answer.text,
            result = answer.result.name,
            answeredAt = answeredAt.toEpochMilliseconds(),
            durationMs = duration?.inWholeMilliseconds,
            now = writtenAt,
        )
    }

    private fun toQuestion(row: QuestionRow) = Question(
        id = row.id,
        content = QuestionContent(
            type = QuestionType.valueOf(row.question_type),
            skill = Skill.valueOf(row.skill_level),
            prompt = row.prompt,
            answer = row.answer,
            explanation = row.explanation.orEmpty(),
            choices = choicesOf(row.id),
        ),
        source = row.source_chunk_id?.let { queries.chunkSource(it).executeAsOneOrNull() }
            ?.let { CardSource(it.title, it.page_number) },
    )

    private fun choicesOf(questionId: String): List<Choice> =
        queries.liveQuestionChoices(questionId).executeAsList().map { Choice(it.text, it.is_correct != 0L) }

    private fun sourceOf(row: LessonRow): LessonSource? {
        val first = row.first_chunk_id?.let { queries.chunkSource(it).executeAsOneOrNull() } ?: return null
        val last = row.last_chunk_id?.let { queries.chunkSource(it).executeAsOneOrNull() }
        return LessonSource(first.title, first.page_number, last?.page_number)
    }

    private fun requireValid(content: LessonContent) {
        if (content.title.isBlank()) throw ProblemException(Problem.TITLE_MISSING)
        content.questions.forEachIndexed { index, question ->
            question.content.problem()?.let { throw QuestionProblemException(index + 1, it) }
        }
    }

    private suspend fun <T> read(block: () -> T): T =
        withContext(ioDispatcher) { database.transactionWithResult { block() } }

    private suspend fun <T> write(block: (now: Long) -> T): T =
        withContext(ioDispatcher) { database.transactionWithResult { block(clock.now().toEpochMilliseconds()) } }

    private fun newId(): String = Uuid.random().toString()

    private fun QueryResult<Long>.requireChanged(id: String) {
        if (value == 0L) throw NoSuchElementException("Lesson or question $id no longer exists.")
    }
}

/** Takes turns between the skills, so that a short exam does not leave one out by chance. */
internal fun pickEvenly(questions: List<Question>, count: Int, random: Random): List<Question> {
    val bySkill = questions.shuffled(random).groupBy { it.content.skill }
    return bySkill.values
        .flatMap { ofSkill -> ofSkill.withIndex() }
        .sortedWith(compareBy({ it.index }, { it.value.content.skill }))
        .take(count)
        .map { it.value }
        .sortedBy { it.content.skill }
}
