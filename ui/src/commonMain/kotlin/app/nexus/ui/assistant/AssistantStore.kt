package app.nexus.ui.assistant

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.ai.AiMessage
import app.nexus.core.ai.AiRole
import app.nexus.core.ai.AiServices
import app.nexus.core.ai.AiSettings
import app.nexus.core.ai.AssistantAnswer
import app.nexus.core.ai.CardKind
import app.nexus.core.ai.DocumentAnalysis
import app.nexus.core.documents.DocumentRepository
import app.nexus.core.documents.DocumentSummary
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.FlashcardRepository
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.SubjectOutline
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class Creation { SUMMARY, FLASHCARDS, QUIZ }

data class Exchange(val question: String, val answer: AssistantAnswer)

/** A summary that the user can change before it becomes a note. */
data class NoteDraft(val title: String, val text: String)

/** A generated card that the user can change before it is saved. */
data class SuggestedCard(val content: CardContent, val sourcePartId: String?, val sourcePage: Long?, val keep: Boolean = true)

data class Progress(val done: Int, val total: Int)

/**
 * State of the Assistant screen. The model does one thing at a time.
 * [scope] must run on a single thread, normally the UI thread.
 */
class AssistantStore(
    private val ai: AiServices,
    private val documentRepository: DocumentRepository,
    private val knowledge: KnowledgeRepository,
    private val flashcards: FlashcardRepository,
    private val scope: CoroutineScope,
) {
    /** Null until it is loaded. */
    var settings by mutableStateOf<AiSettings?>(null)
        private set
    var address by mutableStateOf("")

    /** Null until the program was asked. */
    var models by mutableStateOf<List<String>?>(null)
        private set

    var documents by mutableStateOf<List<DocumentSummary>>(emptyList())
        private set
    var outline by mutableStateOf<List<SubjectOutline>>(emptyList())
        private set

    var question by mutableStateOf("")
    var useDocuments by mutableStateOf(true)
    var conversation by mutableStateOf<List<Exchange>>(emptyList())
        private set

    var documentId by mutableStateOf<String?>(null)
        private set
    var creation by mutableStateOf(Creation.SUMMARY)
    var cardCount by mutableStateOf(10)

    /** Where the note or the cards are filed. */
    var topicId by mutableStateOf<String?>(null)
    var note by mutableStateOf<NoteDraft?>(null)
        private set
    var suggestions by mutableStateOf<List<SuggestedCard>>(emptyList())
        private set

    /** True after saving, until something new is created. */
    var saved by mutableStateOf(false)
        private set

    var working by mutableStateOf(false)
        private set
    var progress by mutableStateOf<Progress?>(null)
        private set
    var error by mutableStateOf<Throwable?>(null)
        private set

    val document: DocumentSummary? get() = documents.find { it.id == documentId }

    /** Nothing new is generated before the user has saved or discarded these. */
    val hasDrafts: Boolean get() = note != null || suggestions.isNotEmpty()

    private var work: Job? = null

    init {
        scope.launch {
            reportingErrors {
                ai.manager.settings().let {
                    settings = it
                    if (address.isEmpty()) address = it.address
                }
            }
        }
    }

    fun refresh(): Job = scope.launch {
        reportingErrors {
            documents = documentRepository.documents()
            outline = knowledge.outline()
            if (document == null) documentId = null
            if (outline.none { subject -> subject.topics.any { it.id == topicId } }) topicId = null
        }
    }

    /** Asks the program at [address] for its models and remembers it. Models it does not have are deselected. */
    fun connect(): Job = work {
        models = null
        // The user can type another address while this one is tried.
        val tried = address
        val found = ai.manager.models(tried)
        val current = ai.manager.settings()
        val (forSearch, forWriting) = found.partition { "embed" in it.lowercase() }
        save(
            AiSettings(
                address = tried,
                chatModel = current.chatModel?.takeIf(found::contains) ?: forWriting.singleOrNull(),
                embeddingModel = current.embeddingModel?.takeIf(found::contains) ?: forSearch.singleOrNull(),
            ),
        )
        if (address == tried) address = settings?.address ?: tried
        models = found
    }

    fun chooseChatModel(name: String): Job = work { save(ai.manager.settings().copy(chatModel = name)) }

    /** Null searches documents by word only. */
    fun chooseEmbeddingModel(name: String?): Job = work { save(ai.manager.settings().copy(embeddingModel = name)) }

    /** The question stays in its field until there is an answer. */
    fun ask(): Job = work {
        val asked = question.trim()
        if (asked.isEmpty()) return@work
        val earlier = conversation.flatMap {
            listOf(AiMessage(AiRole.USER, it.question), AiMessage(AiRole.ASSISTANT, it.answer.text))
        }
        val answer = ai.assistant.answer(asked, earlier, useDocuments, ::report)
        conversation += Exchange(asked, answer)
        if (question.trim() == asked) question = ""
    }

    fun startNewConversation() {
        conversation = emptyList()
    }

    fun chooseDocument(id: String) {
        documentId = id
        topicId = document?.topicId
    }

    /** [describe] words a summary as the text of a note. */
    fun create(describe: (DocumentAnalysis) -> String): Job = work {
        val source = document
        if (source == null || hasDrafts) return@work
        saved = false
        when (creation) {
            Creation.SUMMARY ->
                note = NoteDraft(source.title, describe(ai.analysis.analyze(source.id, ::report)))
            Creation.FLASHCARDS -> suggestions = suggest(source.id, CardKind.FLASHCARD)
            Creation.QUIZ -> suggestions = suggest(source.id, CardKind.QUIZ)
        }
    }

    fun editNote(change: NoteDraft.() -> NoteDraft) {
        note = note?.change()
    }

    fun editSuggestion(position: Int, change: SuggestedCard.() -> SuggestedCard) {
        suggestions = suggestions.mapIndexed { index, card -> if (index == position) card.change() else card }
    }

    fun discardDrafts() {
        note = null
        suggestions = emptyList()
    }

    fun saveNote(): Job = work {
        val draft = note ?: return@work
        val created = knowledge.createNote(topicId)
        knowledge.updateNote(created.id, draft.title.trim(), draft.text.trim())
        note = null
        saved = true
    }

    /** Saves the cards that are kept. When one cannot be saved, it stays on the screen with those after it. */
    fun saveCards(): Job = work {
        val kept = suggestions.filter { it.keep }
        for (card in kept) {
            flashcards.create(card.content, topicId, sourcePartId = card.sourcePartId)
            suggestions = suggestions - card
        }
        suggestions = emptyList()
        saved = true
    }

    /** Stops the model. Nothing is changed by what it was doing. */
    fun stop() {
        work?.cancel()
    }

    fun dismissError() {
        error = null
    }

    private suspend fun suggest(documentId: String, kind: CardKind): List<SuggestedCard> =
        ai.cards.generate(documentId, kind, cardCount, ::report)
            .map { SuggestedCard(it.content, it.source?.id, it.source?.pageNumber) }

    private suspend fun save(new: AiSettings) {
        ai.manager.save(new)
        settings = ai.manager.settings()
    }

    private fun report(done: Int, total: Int) {
        progress = Progress(done, total)
    }

    private fun work(action: suspend () -> Unit): Job {
        work?.takeIf { it.isActive }?.let { return it }
        return scope.launch {
            working = true
            error = null
            try {
                reportingErrors(action)
            } finally {
                working = false
                progress = null
            }
        }.also { work = it }
    }

    private suspend fun reportingErrors(action: suspend () -> Unit) {
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = failure
        }
    }
}
