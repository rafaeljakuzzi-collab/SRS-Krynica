package app.nexus.ui.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Choice
import app.nexus.core.flashcards.Rating
import app.nexus.core.flashcards.StudyCard
import app.nexus.ui.PlatformFiles
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.delay

private val RatingKeys = mapOf(
    Key.One to Rating.AGAIN,
    Key.Two to Rating.HARD,
    Key.Three to Rating.GOOD,
    Key.Four to Rating.EASY,
)

@Composable
internal fun StudyPane(store: StudyStore, files: PlatformFiles?) {
    LaunchedEffect(store) { store.refresh() }
    val session = store.session ?: return
    val studyCard = session.card
    if (studyCard == null) {
        NothingToStudy(store, session.nextDueAt)
    } else {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CurrentCard(store, studyCard, session.dueCount, files)
        }
    }
}

@Composable
private fun NothingToStudy(store: StudyStore, nextDueAt: Instant?) {
    if (nextDueAt != null) {
        LaunchedEffect(nextDueAt) {
            delay(nextDueAt - Clock.System.now())
            store.refresh()
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (nextDueAt == null) "No cards to study yet." else "Nothing to review now.",
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineSmall,
        )
        if (nextDueAt == null) {
            Muted("Create one under Cards, or resume a suspended one.")
        } else {
            if (store.reviewedCount > 0) Muted("Reviews in this sitting: ${store.reviewedCount}")
            Muted("The next card is due in ${describe(nextDueAt - Clock.System.now())}.")
        }
    }
}

@Composable
private fun CurrentCard(store: StudyStore, studyCard: StudyCard, dueCount: Long, files: PlatformFiles?) {
    val content = studyCard.card.content
    val typing = content.type == CardType.SHORT_ANSWER && !store.revealed
    val focus = remember { FocusRequester() }
    LaunchedEffect(studyCard, store.revealed) { focus.requestFocus() }

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .onKeyEvent { event -> event.type == KeyEventType.KeyDown && !typing && store.handleKey(event.key) }
            .then(if (typing) Modifier else Modifier.focusRequester(focus).focusable()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Muted(if (dueCount == 0L) "Still learning" else "Cards due: $dueCount")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Question(content, store.revealed, files)
                store.choices.forEachIndexed { position, choice ->
                    ChoiceRow(choice, position in store.chosen, store.revealed, onClick = { store.choose(position) })
                }
                if (typing) AnswerField(store, focus)
                if (store.revealed) Answer(content, store.typedAnswer)
            }
        }
        if (store.revealed) {
            RatingButtons(studyCard.nextDue, onRate = { store.rate(it) })
        } else {
            Button(onClick = store::reveal, modifier = Modifier.fillMaxWidth()) { Text("Show answer") }
        }
    }
}

/** Returns whether the key did something. */
private fun StudyStore.handleKey(key: Key): Boolean {
    if (!revealed) {
        if (key != Key.Spacebar && key != Key.Enter) return false
        reveal()
        return true
    }
    return RatingKeys[key]?.let(::rate) != null
}

@Composable
private fun Question(content: CardContent, revealed: Boolean, files: PlatformFiles?) {
    val text = when {
        content.type != CardType.FILL_IN -> content.front
        revealed -> content.frontWithFilledGaps()
        else -> content.frontWithHiddenGaps()
    }
    if (content.type == CardType.IMAGE) CardImage(content.imagePath.orEmpty(), files)
    if (text.isNotEmpty()) {
        Text(text, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun ChoiceRow(choice: Choice, isChosen: Boolean, revealed: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val mark = when {
        !revealed -> null
        choice.isCorrect -> "Correct"
        isChosen -> "Wrong"
        else -> null
    }
    Surface(
        onClick = onClick,
        enabled = !revealed,
        shape = RoundedCornerShape(10.dp),
        color = if (isChosen) colors.primaryContainer else colors.background,
        border = BorderStroke(1.dp, if (mark == "Correct") colors.primary else colors.outlineVariant),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(choice.text, Modifier.weight(1f), color = colors.onSurface)
            if (mark != null) {
                Text(mark, color = if (choice.isCorrect) colors.primary else colors.error, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AnswerField(store: StudyStore, focus: FocusRequester) {
    OutlinedTextField(
        value = store.typedAnswer,
        onValueChange = store::type,
        label = { Text("Your answer") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions { store.reveal() },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}

@Composable
private fun Answer(content: CardContent, typedAnswer: String) {
    // True/false cards show their answer in the list of choices.
    if (content.type == CardType.TRUE_FALSE || content.back.isEmpty()) return
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    if (typedAnswer.isNotBlank()) Muted("You wrote: ${typedAnswer.trim()}")
    Text(content.back, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun RatingButtons(nextDue: Map<Rating, Instant>, onRate: (Rating) -> Unit) {
    val now = Clock.System.now()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Rating.entries.forEach { rating ->
            FilledTonalButton(
                onClick = { onRate(rating) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(rating.label)
                    Text(
                        text = describe(nextDue.getValue(rating) - now),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
