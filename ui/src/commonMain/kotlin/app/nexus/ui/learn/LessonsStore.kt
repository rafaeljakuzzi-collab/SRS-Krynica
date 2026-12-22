package app.nexus.ui.learn

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.ai.DocumentSection
import app.nexus.core.ai.GeneratedLesson
import app.nexus.core.ai.LessonGenerationService
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.documents.DocumentSummary
import app.nexus.core.flashcards.Choice
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.SubjectOutline
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.Attempt
import app.nexus.core.lessons.GivenAnswer
import app.nexus.core.lessons.Lesson
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.LessonRepository
import app.nexus.core.lessons.LessonSummary
import app.nexus.core.lessons.PartRange
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.ui.assistant.Progress
import app.nexus.ui.components.ActionQueue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val EmptyChoices = List(4) { Choice("", isCorrect = false) }

/** A question in the editor. [id] is null for a new one. */
data class QuestionDraft(
    val id: String? = null,
    val type: QuestionType = QuestionType.CHOICE,
    val skill: Skill = Skill.MEMORIZATION,
    val prompt: String = "",
    val answer: String = "",
    val explanation: String = "",
    val choices: List<Choice> = EmptyChoices,
    val sourcePartId: String? = null,
) {
    /** Leaves out what the user entered for the other type, and the choices that were left empty. */
    internal fun question() = LessonQuestion(
        content = QuestionContent(
            type = type,
            skill = skill,
            prompt = prompt.trim(),
            answer = if (type == QuestionType.OPEN) answer.trim() else "",
            explanation = explanation.trim(),
            choices = if (type == QuestionType.CHOICE) choices.filter { it.text.isNotBlank() || it.isCorrect } else emptyList(),
        ),
        id = id,
        sourcePartId = sourcePartId,
    )
}

/** A lesson in the editor. [id] is null for a new one. */
data class LessonDraft(
    val id: String?,
    val topicId: String?,
    val title: String = "",
    val body: String = "",
    val questions: List<QuestionDraft> = emptyList(),
    val source: PartRange? = null,
) {
    internal fun content() = LessonContent(title.trim(), body.trim(), questions.map { it.question() })
}

/** One run through the questions of a lesson. [checked] is true while the right answer to the current one is shown. */
data class Practice(
    val lessonId: String,
    val attempts: List<Attempt>,
    val results: List<AnswerResult> = emptyList(),
    val checked: Boolean = false,
) {
    /** Null after the last question. */
    val current: Attempt? get() = attempts.getOrNull(results.size)
}

/** State of the Lessons tab. [scope] must run on a single thread, normally the UI thread. */
class LessonsStore(
    private val repository: LessonRepository,
    private val knowledge: KnowledgeRepository,
    private val documentRepository: DocumentRepository,
    private val generator: LessonGenerationService?,
    private val scope: CoroutineScope,
    private val now: () -> Instant = Clock.System::now,
) {
    var lessons by mutableStateOf<List<LessonSummary>>(emptyList())
        private set
    var outline by mutableStateOf<List<SubjectOutline>>(emptyList())
        private set

    /** Null shows the lessons of every topic. */
    var topicFilter by mutableStateOf<String?>(null)
        private set

    /** The lesson that is open. */
    var lesson by mutableStateOf<Lesson?>(null)
        private set
    var practice by mutableStateOf<Practice?>(null)
        private set
    var draft by mutableStateOf<LessonDraft?>(null)
        private set
    val hasUnsavedChanges: Boolean get() = draft != savedDraft

    val canMake: Boolean get() = generator != null

    /** True while the user chooses what the model should write about, and while it writes. */
    var making by mutableStateOf(false)
        private set
    var documents by mutableStateOf<List<DocumentSummary>>(emptyList())
        private set
    var documentId by mutableStateOf<String?>(null)
        private set
    var sections by mutableStateOf<List<DocumentSection>>(emptyList())
        private set
    var section by mutableStateOf(0)
    var working by mutableStateOf(false)
        private set
    var progress by mutableStateOf<Progress?>(null)
        private set

    val error: Throwable? get() = actions.error

    private val actions = ActionQueue(scope, ::reload)
    private var savedDraft by mutableStateOf<LessonDraft?>(null)
    private var shownAt = now()
    private var work: Job? = null

    fun refresh(): Job = actions.launch {}
    fun filterBy(topicId: String?): Job = actions.launch { topicFilter = topicId }

    fun open(id: String): Job = actions.launch { lesson = repository.lesson(id) }

    fun close() {
        lesson = null
    }

    fun complete(): Job = actions.launch { lesson?.let { repository.complete(it.id, now()) } }

    fun delete(id: String): Job = actions.launch { repository.delete(id) }

    // Editing

    fun startNew() = edit(LessonDraft(id = null, topicId = topicFilter))

    /** Opens the editor with the lesson that is open. */
    fun startEditing() {
        val current = lesson ?: return
        edit(
            LessonDraft(
                id = current.id,
                topicId = current.topicId,
                title = current.title,
                body = current.body,
                questions = current.questions.map { question -> question.content.toDraft(question.id) },
            ),
        )
    }

    fun edit(change: LessonDraft.() -> LessonDraft) {
        draft = draft?.change()
    }

    fun addQuestion() = edit { copy(questions = questions + QuestionDraft()) }

    fun removeQuestion(position: Int) = edit { copy(questions = questions.filterIndexed { index, _ -> index != position }) }

    fun editQuestion(position: Int, change: QuestionDraft.() -> QuestionDraft) = edit {
        copy(questions = questions.mapIndexed { index, question -> if (index == position) question.change() else question })
    }

    fun stopEditing() {
        draft = null
        savedDraft = null
        actions.dismissError()
    }

    /** The editor stays open when saving fails. */
    fun save(): Job = actions.launch {
        val current = draft ?: return@launch
        if (current.id == null) {
            repository.create(current.content(), current.topicId, current.source)
        } else {
            repository.update(current.id, current.content())
            repository.move(current.id, current.topicId)
        }
        stopEditing()
    }

    // Practice

    /** Starts with the easy questions. */
    fun startPractice() {
        val current = lesson ?: return
        practice = Practice(current.id, current.questions.sortedBy { it.content.skill }.map(Attempt::start))
        shownAt = now()
    }

    fun choose(position: Int) = editAttempt { choose(position) }
    fun type(text: String) = editAttempt { copy(text = text) }

    /** Shows the right answer. */
    fun check() {
        practice = practice?.takeIf { it.current != null }?.copy(checked = true) ?: practice
    }

    /**
     * Stores the answer and shows the next question. The user judges an open answer with [result].
     * Does nothing and returns null when the answer is not checked, or not judged.
     */
    fun next(result: AnswerResult? = null): Job? {
        val answered = practice?.takeIf { it.checked } ?: return null
        val graded = answered.current?.autoGrade() ?: result ?: return null
        val answeredAt = now()
        return actions.launch {
            // A second click must not answer the next question.
            if (practice != answered) return@launch
            store(answered, graded, answeredAt)
            val after = answered.copy(results = answered.results + graded, checked = false)
            if (after.current == null) repository.complete(after.lessonId, answeredAt)
            practice = after
            shownAt = now()
        }
    }

    /** An answer that the app has already graded is stored, so that a mistake is not forgotten. */
    fun stopPractice(): Job {
        val stopped = practice
        practice = null
        val graded = stopped?.takeIf { it.checked }?.current?.autoGrade()
        val answeredAt = now()
        return actions.launch { if (stopped != null && graded != null) store(stopped, graded, answeredAt) }
    }

    // Drafting with AI

    fun startMaking(): Job {
        making = true
        return actions.launch {
            documents = documentRepository.documents()
            if (documents.none { it.id == documentId }) {
                documentId = null
                sections = emptyList()
            }
        }
    }

    fun chooseDocument(id: String): Job = actions.launch {
        documentId = id
        sections = emptyList()
        section = 0
        sections = generator?.sections(id).orEmpty()
    }

    /** Opens the model's draft in the editor. Nothing is saved. */
    fun make(): Job {
        work?.takeIf { it.isActive }?.let { return it }
        return scope.launch {
            val source = sections.getOrNull(section) ?: return@launch
            val topicId = documents.find { it.id == documentId }?.topicId
            working = true
            actions.dismissError()
            try {
                actions.run {
                    val generated = checkNotNull(generator).generate(source) { done, total -> progress = Progress(done, total) }
                    draft = generated.toDraft(topicId)
                    savedDraft = null
                    making = false
                }
            } finally {
                working = false
                progress = null
            }
        }.also { work = it }
    }

    fun stopMaking() {
        work?.cancel()
        making = false
    }

    fun dismissError() = actions.dismissError()

    private fun edit(new: LessonDraft) {
        draft = new
        savedDraft = new
    }

    private fun editAttempt(change: Attempt.() -> Attempt) {
        val current = practice?.takeIf { !it.checked } ?: return
        val position = current.results.size
        practice = current.copy(
            attempts = current.attempts.mapIndexed { index, attempt -> if (index == position) attempt.change() else attempt },
        )
    }

    private suspend fun store(practice: Practice, result: AnswerResult, answeredAt: Instant) {
        val attempt = checkNotNull(practice.current)
        repository.answer(GivenAnswer(attempt.question.id, attempt.answerText, result), answeredAt, answeredAt - shownAt)
    }

    private suspend fun reload() {
        outline = knowledge.outline()
        if (outline.none { subject -> subject.topics.any { it.id == topicFilter } }) topicFilter = null
        lessons = repository.lessons(topicFilter)
        lesson = lesson?.let { repository.lesson(it.id) }
    }
}

private fun QuestionContent.toDraft(id: String?, sourcePartId: String? = null) = QuestionDraft(
    id = id,
    type = type,
    skill = skill,
    prompt = prompt,
    answer = answer,
    explanation = explanation,
    choices = choices.ifEmpty { EmptyChoices },
    sourcePartId = sourcePartId,
)

private fun GeneratedLesson.toDraft(topicId: String?) = LessonDraft(
    id = null,
    topicId = topicId,
    title = content.title,
    body = content.body,
    questions = content.questions.map { it.content.toDraft(id = null, sourcePartId = it.sourcePartId) },
    source = source,
)
