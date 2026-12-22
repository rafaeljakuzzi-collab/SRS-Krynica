package app.nexus.ui.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nexus.core.lessons.Lesson
import app.nexus.core.lessons.LessonSummary
import app.nexus.ui.assistant.ChoiceMenu
import app.nexus.ui.assistant.ScrollingPane
import app.nexus.ui.assistant.WorkingRow
import app.nexus.ui.components.ActionMenu
import app.nexus.ui.components.BackButton
import app.nexus.ui.components.ItemDialog
import app.nexus.ui.components.ItemDialogHost
import app.nexus.ui.components.MenuAction
import app.nexus.ui.components.TopicPicker
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.Muted
import kotlin.time.Clock

@Composable
internal fun LessonsPane(store: LessonsStore) {
    LaunchedEffect(store) { store.refresh() }
    val draft = store.draft
    val practice = store.practice
    val lesson = store.lesson
    when {
        draft != null -> LessonEditor(store, draft)
        store.making -> ScrollingPane { LessonMaker(store) }
        practice != null -> ScrollingPane { PracticePane(store, practice) }
        lesson != null -> ScrollingPane { OpenLesson(store, lesson) }
        else -> LessonList(store)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonList(store: LessonsStore) {
    val strings = LocalStrings.current
    var dialog by remember { mutableStateOf<ItemDialog?>(null) }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            TopicPicker(store.outline, store.topicFilter, onPick = { store.filterBy(it) }, noneLabel = strings.allTopics)
            Button(onClick = store::startNew) { Text(strings.newLesson) }
            if (store.canMake) OutlinedButton(onClick = { store.startMaking() }) { Text(strings.lessonFromDocument) }
        }
        if (store.lessons.isEmpty()) Muted(strings.noLessons)
        LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(store.lessons, key = { it.id }) { lesson ->
                LessonRow(
                    lesson = lesson,
                    onOpen = { store.open(lesson.id) },
                    onDelete = {
                        dialog = ItemDialog.ConfirmDelete(
                            name = lesson.title,
                            consequence = strings.deleteLessonConsequence,
                            onDelete = { store.delete(lesson.id) },
                        )
                    },
                )
            }
        }
    }
    ItemDialogHost(dialog, onClose = { dialog = null })
}

@Composable
private fun LessonRow(lesson: LessonSummary, onOpen: () -> Unit, onDelete: () -> Unit) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lesson.title, color = MaterialTheme.colorScheme.onSurface)
            val finished = lesson.completedAt?.let { strings.finishedAgo(Clock.System.now() - it) } ?: strings.notFinished
            Muted("${strings.questionCount(lesson.questionCount)} · $finished")
        }
        ActionMenu(lesson.title, listOf(MenuAction(strings.delete, onDelete)))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenLesson(store: LessonsStore, lesson: Lesson) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        BackButton(store::close)
        Text(
            text = lesson.title,
            modifier = Modifier.weight(1f),
            color = colors.onBackground,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedButton(onClick = store::startEditing) { Text(strings.edit) }
    }
    if (lesson.body.isNotEmpty()) {
        Text(lesson.body, color = colors.onBackground, style = MaterialTheme.typography.bodyLarge)
    }
    lesson.source?.let { Muted(strings.source(it)) }
    lesson.completedAt?.let { Muted(strings.finishedAgo(Clock.System.now() - it)) }
    if (lesson.questions.isEmpty()) {
        Button(onClick = { store.complete() }) { Text(strings.markFinished) }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Button(onClick = store::startPractice) { Text(strings.practise) }
            Muted(strings.questionCount(lesson.questions.size.toLong()))
        }
    }
}

/** Chooses what the model should write a lesson about. */
@Composable
private fun LessonMaker(store: LessonsStore) {
    val strings = LocalStrings.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        BackButton(store::stopMaking)
        Text(strings.lessonFromDocument, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleLarge)
    }
    if (store.documents.isEmpty()) {
        Muted(strings.importFirst)
        return
    }
    ChoiceMenu(
        label = strings.fromDocument,
        options = store.documents.map { it.id to it.title },
        selected = store.documentId,
        placeholder = strings.chooseADocument,
        enabled = !store.working,
        onPick = { store.chooseDocument(it) },
    )
    if (store.sections.size > 1) {
        ChoiceMenu(
            label = strings.aboutWhichPart,
            options = store.sections.mapIndexed { index, section ->
                val pages = section.parts.mapNotNull { it.pageNumber }
                "$index" to strings.section(index + 1, store.sections.size, pages.minOrNull(), pages.maxOrNull())
            },
            selected = "${store.section}",
            placeholder = "",
            enabled = !store.working,
            onPick = { store.section = it.toInt() },
        )
    }
    Muted(strings.lessonDraftHint)
    if (store.working) {
        WorkingRow(store.progress, onStop = store::stopMaking) { if (it.done == 0) strings.writingText else strings.writingQuestions }
    } else {
        Button(onClick = { store.make() }, enabled = store.sections.isNotEmpty()) { Text(strings.create) }
    }
}
