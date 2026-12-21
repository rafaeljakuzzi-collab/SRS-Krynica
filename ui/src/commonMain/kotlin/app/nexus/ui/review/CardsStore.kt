package app.nexus.ui.review

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardReview
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import app.nexus.core.flashcards.FlashcardRepository
import app.nexus.core.flashcards.FlashcardSummary
import app.nexus.core.knowledge.KnowledgeRepository
import app.nexus.core.knowledge.SubjectOutline
import app.nexus.ui.components.ActionQueue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/** A card in the editor. [id] is null for a new card. */
data class CardDraft(
    val id: String?,
    val topicId: String?,
    val type: CardType = CardType.BASIC,
    val front: String = "",
    val back: String = "",
    val choices: List<Choice> = List(4) { Choice("", isCorrect = false) },
    val imagePath: String? = null,
    val alsoReversed: Boolean = false,
) {
    /** Leaves out what the user entered for other card types, and the choices that were left empty. */
    internal fun content() = CardContent(
        type = type,
        front = front.trim(),
        back = back.trim(),
        choices = if (type == CardType.MULTIPLE_CHOICE) choices.filter { it.text.isNotBlank() || it.isCorrect } else emptyList(),
        imagePath = imagePath.takeIf { type == CardType.IMAGE },
    )
}

/** State of the Cards tab. [scope] must run on a single thread, normally the UI thread. */
class CardsStore(
    private val repository: FlashcardRepository,
    private val knowledge: KnowledgeRepository,
    scope: CoroutineScope,
) {
    var cards by mutableStateOf<List<FlashcardSummary>>(emptyList())
        private set
    var outline by mutableStateOf<List<SubjectOutline>>(emptyList())
        private set

    /** Null shows the cards of every topic. */
    var topicFilter by mutableStateOf<String?>(null)
        private set
    var draft by mutableStateOf<CardDraft?>(null)
        private set

    /** The reviews of the card whose history is open. */
    var history by mutableStateOf<List<CardReview>?>(null)
        private set
    val error: Throwable? get() = actions.error
    val canAddImages: Boolean get() = repository.canAddImages

    private val actions = ActionQueue(scope, ::reload)

    fun refresh(): Job = actions.launch {}
    fun filterBy(topicId: String?): Job = actions.launch { topicFilter = topicId }

    fun startNew() {
        draft = CardDraft(id = null, topicId = topicFilter)
    }

    fun startEditing(id: String): Job = actions.launch {
        val card = repository.card(id) ?: return@launch
        val blank = CardDraft(id, card.topicId)
        draft = blank.copy(
            type = card.content.type,
            front = card.content.front,
            back = card.content.back,
            choices = card.content.choices.ifEmpty { blank.choices },
            imagePath = card.content.imagePath,
        )
    }

    fun edit(change: CardDraft.() -> CardDraft) {
        draft = draft?.change()
    }

    fun stopEditing() {
        draft = null
    }

    /** The editor stays open when saving fails. */
    fun save(addAnother: Boolean): Job = actions.launch {
        val current = draft ?: return@launch
        if (current.id == null) {
            repository.create(current.content(), current.topicId, current.alsoReversed && current.type == CardType.BASIC)
        } else {
            repository.update(current.id, current.content())
            repository.move(current.id, current.topicId)
        }
        actions.dismissError()
        draft = if (addAnother) {
            CardDraft(id = null, current.topicId, current.type, alsoReversed = current.alsoReversed)
        } else {
            null
        }
    }

    fun setSuspended(id: String, suspended: Boolean): Job = actions.launch { repository.setSuspended(id, suspended) }
    fun setDueInDays(id: String, days: Int): Job = actions.launch { repository.setDue(id, Clock.System.now() + days.days) }
    fun delete(id: String): Job = actions.launch { repository.delete(id) }
    fun showHistory(id: String): Job = actions.launch { history = repository.reviews(id) }

    fun closeHistory() {
        history = null
    }

    fun dismissError() = actions.dismissError()

    private suspend fun reload() {
        outline = knowledge.outline()
        if (outline.none { subject -> subject.topics.any { it.id == topicFilter } }) topicFilter = null
        cards = repository.cards(topicFilter)
    }
}
