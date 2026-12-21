package app.nexus.ui.review

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import app.nexus.core.flashcards.FlashcardRepository
import app.nexus.core.flashcards.Rating
import app.nexus.core.flashcards.StudySession
import app.nexus.ui.components.ActionQueue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/** State of the Study tab. [scope] must run on a single thread, normally the UI thread. */
class StudyStore(
    private val repository: FlashcardRepository,
    scope: CoroutineScope,
    private val now: () -> Instant = Clock.System::now,
) {
    /** Null until it is loaded. */
    var session by mutableStateOf<StudySession?>(null)
        private set
    var revealed by mutableStateOf(false)
        private set
    var typedAnswer by mutableStateOf("")
        private set

    /**
     * The choices of the current card in the order to show, and the positions the user picked.
     * The choices of a true/false card are "true" and "false".
     */
    var choices by mutableStateOf<List<Choice>>(emptyList())
        private set
    var chosen by mutableStateOf<Set<Int>>(emptySet())
        private set

    /** Answers since the app was started. */
    var reviewedCount by mutableIntStateOf(0)
        private set
    val error: Throwable? get() = actions.error

    private val actions = ActionQueue(scope, ::reload)
    private var shownAt = now()
    private var startWithNewCard = true

    fun refresh(): Job = actions.launch {}

    fun type(text: String) {
        typedAnswer = text
    }

    /** Shows the answer at once, unless there are more correct choices to find. */
    fun choose(position: Int) {
        if (revealed) return
        if (choices.count { it.isCorrect } == 1) {
            chosen = setOf(position)
            reveal()
        } else {
            chosen = if (position in chosen) chosen - position else chosen + position
        }
    }

    fun reveal() {
        if (session?.card != null) revealed = true
    }

    /** Does nothing and returns null while the answer is hidden. */
    fun rate(rating: Rating): Job? {
        val card = session?.card?.card
        if (!revealed || card == null) return null
        // Hidden before the rating is saved, so that a second key press cannot rate the card twice.
        revealed = false
        val answeredAt = now()
        val duration = answeredAt - shownAt
        return actions.launch {
            repository.answer(card.id, rating, answeredAt, duration)
            reviewedCount++
            startWithNewCard = true
        }
    }

    fun dismissError() = actions.dismissError()

    private suspend fun reload() {
        val next = repository.session(now())
        val content = next.card?.card?.content
        if (startWithNewCard || content != session?.card?.card?.content || next.card?.card?.id != session?.card?.card?.id) {
            startWithNewCard = false
            revealed = false
            typedAnswer = ""
            chosen = emptySet()
            choices = content?.choicesToShow().orEmpty()
            shownAt = now()
        }
        session = next
    }
}

private fun CardContent.choicesToShow(): List<Choice> = when (type) {
    CardType.TRUE_FALSE -> listOf("true", "false").map { Choice(it, isCorrect = it == back) }
    // Shuffled, so that the user learns the answer and not its place.
    CardType.MULTIPLE_CHOICE -> choices.shuffled()
    else -> emptyList()
}
