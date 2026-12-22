package app.nexus.ui.learn

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.Attempt
import app.nexus.core.lessons.QuestionType
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.ChoiceRow
import app.nexus.ui.review.Muted
import app.nexus.ui.review.TextArea

/** A question with its answer field, and the right answer once it is [revealed]. */
@Composable
internal fun QuestionCard(
    attempt: Attempt,
    heading: String,
    revealed: Boolean,
    onChoose: (Int) -> Unit,
    onType: (String) -> Unit,
    judgement: @Composable () -> Unit = {},
) {
    val strings = LocalStrings.current
    val content = attempt.question.content
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Muted("$heading · ${strings.label(content.skill)}")
            Text(content.prompt, color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
            if (attempt.choices.count { it.isCorrect } > 1) Muted(strings.severalCorrect)
            attempt.choices.forEachIndexed { position, choice ->
                ChoiceRow(choice.text, choice.isCorrect, position in attempt.chosen, revealed, onClick = { onChoose(position) })
            }
            if (content.type == QuestionType.OPEN) {
                if (revealed) {
                    if (attempt.answerText.isNotEmpty()) Muted(strings.youWrote(attempt.answerText))
                    HorizontalDivider(color = colors.outlineVariant)
                    Text(content.answer, color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
                } else {
                    TextArea(strings.yourAnswer, attempt.text, onType)
                }
            }
            if (revealed) {
                if (content.explanation.isNotEmpty()) Text(content.explanation, color = colors.onSurface)
                attempt.question.source?.let { Muted(strings.source(it.documentTitle, it.pageNumber)) }
                judgement()
            }
        }
    }
}

/** Lets the user judge an open answer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JudgeAnswer(selected: AnswerResult?, onJudge: (AnswerResult) -> Unit) {
    val strings = LocalStrings.current
    Muted(strings.judgeYourAnswer)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AnswerResult.entries.forEach { result ->
            FilterChip(result == selected, onClick = { onJudge(result) }, label = { Text(strings.label(result)) })
        }
    }
}
