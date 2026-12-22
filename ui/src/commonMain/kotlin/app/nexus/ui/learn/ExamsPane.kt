package app.nexus.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import app.nexus.core.lessons.QuestionType
import app.nexus.ui.assistant.ScrollingPane
import app.nexus.ui.components.ConfirmDialog
import app.nexus.ui.components.TopicPicker
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.Muted
import kotlin.time.Clock

private val QuestionCounts = listOf(5, 10, 20)

@Composable
internal fun ExamsPane(store: ExamStore) {
    LaunchedEffect(store) { store.refresh() }
    val exam = store.exam
    // Separate panes, so that each starts at its top.
    when {
        exam == null -> ScrollingPane { ExamStart(store) }
        exam.endedAt == null -> ScrollingPane { ExamQuestions(store, exam) }
        else -> ScrollingPane { ExamReview(store, exam) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamStart(store: ExamStore) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Muted(strings.examHint)
    TopicPicker(store.outline, store.topicId, onPick = { store.chooseTopic(it) }, noneLabel = strings.allTopics)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Muted(strings.howMany)
        QuestionCounts.forEach { count ->
            FilterChip(count == store.questionCount, onClick = { store.questionCount = count }, label = { Text("$count") })
        }
    }
    Muted(if (store.available == 0) strings.noQuestions else strings.questionsAvailable(store.available))
    Button(onClick = { store.start() }, enabled = store.available > 0) { Text(strings.startExam) }
    if (store.history.isNotEmpty()) {
        Text(strings.earlierExams, color = colors.onBackground, style = MaterialTheme.typography.titleMedium)
    }
    store.history.forEach { past ->
        Column {
            Text(strings.points(past.points, past.questionCount), color = colors.onBackground)
            Muted("${past.topicName ?: strings.allTopics} · ${strings.ago(Clock.System.now() - past.endedAt)}")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamQuestions(store: ExamStore, exam: Exam) {
    val strings = LocalStrings.current
    var askToAbandon by remember { mutableStateOf(false) }
    Questions(store, exam, revealed = false)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = store::handIn) { Text(strings.handIn) }
        OutlinedButton(onClick = { askToAbandon = true }) { Text(strings.abandonExam) }
    }
    if (askToAbandon) AbandonDialog(store, onClose = { askToAbandon = false })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExamReview(store: ExamStore, exam: Exam) {
    val strings = LocalStrings.current
    var askToAbandon by remember { mutableStateOf(false) }
    Text(
        text = if (exam.isMarked) strings.points(exam.marks.values.sumOf { it.points }, exam.attempts.size) else strings.judgeOpenAnswers,
        color = MaterialTheme.colorScheme.onBackground,
        style = MaterialTheme.typography.headlineSmall,
    )
    Questions(store, exam, revealed = true)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { store.save() }, enabled = exam.isMarked) { Text(strings.saveResult) }
        OutlinedButton(onClick = { askToAbandon = true }) { Text(strings.discard) }
    }
    if (askToAbandon) AbandonDialog(store, onClose = { askToAbandon = false })
}

@Composable
private fun Questions(store: ExamStore, exam: Exam, revealed: Boolean) {
    val strings = LocalStrings.current
    exam.attempts.forEachIndexed { position, attempt ->
        QuestionCard(
            attempt = attempt,
            heading = strings.questionOf(position + 1, exam.attempts.size),
            revealed = revealed,
            onChoose = { store.choose(position, it) },
            onType = { store.type(position, it) },
            judgement = {
                if (attempt.question.content.type == QuestionType.OPEN) {
                    JudgeAnswer(exam.marks[position], onJudge = { store.mark(position, it) })
                }
            },
        )
    }
}

@Composable
private fun AbandonDialog(store: ExamStore, onClose: () -> Unit) {
    val strings = LocalStrings.current
    ConfirmDialog(strings.abandonQuestion, strings.discard, onConfirm = store::abandon, onClose = onClose)
}
