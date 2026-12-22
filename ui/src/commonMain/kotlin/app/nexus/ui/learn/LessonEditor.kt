package app.nexus.ui.learn

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.ui.assistant.ScrollingPane
import app.nexus.ui.components.BackButton
import app.nexus.ui.components.ConfirmDialog
import app.nexus.ui.components.TopicPicker
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.ChoiceFields
import app.nexus.ui.review.Muted
import app.nexus.ui.review.TextArea

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LessonEditor(store: LessonsStore, draft: LessonDraft) {
    val strings = LocalStrings.current
    var askToDiscard by remember { mutableStateOf(false) }
    ScrollingPane {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton { if (store.hasUnsavedChanges) askToDiscard = true else store.stopEditing() }
            TopicPicker(store.outline, draft.topicId, onPick = { store.edit { copy(topicId = it) } })
        }
        if (draft.source != null) Muted(strings.checkBeforeSaving)
        OutlinedTextField(
            value = draft.title,
            onValueChange = { store.edit { copy(title = it) } },
            label = { Text(strings.title) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        TextArea(strings.lessonText, draft.body, onChange = { store.edit { copy(body = it) } })
        draft.questions.forEachIndexed { position, question ->
            QuestionEditor(
                number = position + 1,
                question = question,
                onEdit = { store.editQuestion(position, it) },
                onRemove = { store.removeQuestion(position) },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { store.save() }) { Text(strings.save) }
            OutlinedButton(onClick = store::addQuestion) { Text(strings.addQuestion) }
        }
    }
    if (askToDiscard) {
        ConfirmDialog(strings.discardLesson, strings.discard, onConfirm = store::stopEditing, onClose = { askToDiscard = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionEditor(
    number: Int,
    question: QuestionDraft,
    onEdit: (QuestionDraft.() -> QuestionDraft) -> Unit,
    onRemove: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.background,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(strings.questionNumber(number), Modifier.weight(1f), color = colors.onBackground)
                TextButton(onClick = onRemove) { Text(strings.removeQuestion) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuestionType.entries.forEach { type ->
                    FilterChip(type == question.type, onClick = { onEdit { copy(type = type) } }, label = { Text(strings.label(type)) })
                }
            }
            Muted(strings.whatItTests)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Skill.entries.forEach { skill ->
                    FilterChip(skill == question.skill, onClick = { onEdit { copy(skill = skill) } }, label = { Text(strings.label(skill)) })
                }
            }
            TextArea(strings.question, question.prompt, onChange = { onEdit { copy(prompt = it) } })
            when (question.type) {
                QuestionType.CHOICE -> ChoiceFields(question.choices, onChange = { onEdit { copy(choices = it) } })
                QuestionType.OPEN -> TextArea(strings.answer, question.answer, onChange = { onEdit { copy(answer = it) } })
            }
            TextArea(strings.explanationOptional, question.explanation, onChange = { onEdit { copy(explanation = it) } })
        }
    }
}
