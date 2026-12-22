package app.nexus.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexus.core.lessons.QuestionType
import app.nexus.ui.components.BackButton
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.Muted

@Composable
internal fun PracticePane(store: LessonsStore, practice: Practice) {
    val strings = LocalStrings.current
    val attempt = practice.current
    if (attempt == null) {
        PracticeResult(store, practice)
        return
    }
    val isOpen = attempt.question.content.type == QuestionType.OPEN
    Row(verticalAlignment = Alignment.CenterVertically) {
        BackButton { store.stopPractice() }
        Muted(strings.lessonPractice)
    }
    QuestionCard(
        attempt = attempt,
        heading = strings.questionOf(practice.results.size + 1, practice.attempts.size),
        revealed = practice.checked,
        onChoose = store::choose,
        onType = store::type,
        judgement = { if (isOpen) JudgeAnswer(selected = null, onJudge = { store.next(it) }) },
    )
    when {
        !practice.checked -> Button(
            onClick = store::check,
            enabled = isOpen || attempt.chosen.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (isOpen) strings.showAnswer else strings.check) }
        !isOpen -> Button(onClick = { store.next() }, modifier = Modifier.fillMaxWidth()) { Text(strings.next) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeResult(store: LessonsStore, practice: Practice) {
    val strings = LocalStrings.current
    Text(strings.lessonFinished, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall)
    Text(
        text = strings.points(practice.results.sumOf { it.points }, practice.results.size),
        color = MaterialTheme.colorScheme.onBackground,
        style = MaterialTheme.typography.titleLarge,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { store.stopPractice() }) { Text(strings.backToLesson) }
        OutlinedButton(onClick = store::startPractice) { Text(strings.practiseAgain) }
    }
}
