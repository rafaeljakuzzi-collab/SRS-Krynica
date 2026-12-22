package app.nexus.ui.learn

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.SubjectOutline
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.Attempt
import app.nexus.core.lessons.ExamResult
import app.nexus.core.lessons.ExamSummary
import app.nexus.core.lessons.GivenAnswer
import app.nexus.core.lessons.LessonRepository
import app.nexus.core.lessons.QuestionType
import app.nexus.ui.components.ActionQueue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/** [marks] belong to the positions in [attempts]. There are none before the exam has ended. */
data class Exam(
    val topicId: String?,
    val attempts: List<Attempt>,
    val startedAt: Instant,
    val endedAt: Instant? = null,
    val marks: Map<Int, AnswerResult> = emptyMap(),
) {
    val isMarked: Boolean get() = endedAt != null && marks.size == attempts.size
}

/** State of the Exams tab. [scope] must run on a single thread, normally the UI thread. */
class ExamStore(
    private val repository: LessonRepository,
    private val knowledge: KnowledgeRepository,
    scope: CoroutineScope,
    private val now: () -> Instant = Clock.System::now,
) {
    var outline by mutableStateOf<List<SubjectOutline>>(emptyList())
        private set

    /** Null examines every topic. */
    var topicId by mutableStateOf<String?>(null)
        private set
    var questionCount by mutableStateOf(10)

    /** How many questions the topic has. */
    var available by mutableStateOf(0)
        private set
    var history by mutableStateOf<List<ExamSummary>>(emptyList())
        private set
    var exam by mutableStateOf<Exam?>(null)
        private set
    val error: Throwable? get() = actions.error

    private val actions = ActionQueue(scope, ::reload)

    fun refresh(): Job = actions.launch {}
    fun chooseTopic(id: String?): Job = actions.launch { topicId = id }

    /** Does nothing when there are no questions. */
    fun start(): Job = actions.launch {
        if (exam != null) return@launch
        val questions = repository.examQuestions(topicId, questionCount)
        if (questions.isNotEmpty()) exam = Exam(topicId, questions.map(Attempt::start), now())
    }

    fun choose(position: Int, choice: Int) = editAttempt(position) { choose(choice) }
    fun type(position: Int, text: String) = editAttempt(position) { copy(text = text) }

    /** Ends the exam. The user still has to judge the open answers, except empty ones. */
    fun handIn() {
        val current = exam?.takeIf { it.endedAt == null } ?: return
        val marks = current.attempts.withIndex().mapNotNull { (position, attempt) ->
            val isEmpty = attempt.question.content.type == QuestionType.OPEN && attempt.answerText.isEmpty()
            (if (isEmpty) AnswerResult.WRONG else attempt.autoGrade())?.let { position to it }
        }
        exam = current.copy(endedAt = now(), marks = marks.toMap())
    }

    /** Judges an open answer. */
    fun mark(position: Int, result: AnswerResult) {
        val current = exam ?: return
        if (current.endedAt != null && current.attempts[position].autoGrade() == null) {
            exam = current.copy(marks = current.marks + (position to result))
        }
    }

    /** Returns null while an answer is not judged. The exam stays open when saving fails. */
    fun save(): Job? {
        val finished = exam?.takeIf { it.isMarked } ?: return null
        return actions.launch {
            // A second click must not save the exam twice.
            if (exam != finished) return@launch
            val answers = finished.attempts.mapIndexed { position, attempt ->
                GivenAnswer(attempt.question.id, attempt.answerText, finished.marks.getValue(position))
            }
            repository.saveExam(ExamResult(finished.topicId, finished.startedAt, checkNotNull(finished.endedAt), answers))
            exam = null
        }
    }

    fun abandon() {
        exam = null
    }

    fun dismissError() = actions.dismissError()

    private fun editAttempt(position: Int, change: Attempt.() -> Attempt) {
        val current = exam?.takeIf { it.endedAt == null } ?: return
        exam = current.copy(
            attempts = current.attempts.mapIndexed { index, attempt -> if (index == position) attempt.change() else attempt },
        )
    }

    private suspend fun reload() {
        outline = knowledge.outline()
        if (outline.none { subject -> subject.topics.any { it.id == topicId } }) topicId = null
        available = repository.questionCount(topicId)
        history = repository.exams()
    }
}
