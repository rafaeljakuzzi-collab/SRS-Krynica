package app.nexus.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.nexus.core.ai.AnswerSource
import app.nexus.ui.language.LocalStrings
import app.nexus.ui.review.Muted

@Composable
internal fun AskPane(store: AssistantStore, onOpenSource: (AnswerSource) -> Unit) {
    val strings = LocalStrings.current
    val list = rememberLazyListState()
    LaunchedEffect(store.conversation.size) {
        if (store.conversation.isNotEmpty()) list.animateScrollToItem(store.conversation.lastIndex)
    }
    Column(
        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (store.conversation.isEmpty()) item { Muted(strings.askHint) }
            items(store.conversation) { ExchangeView(it, onOpenSource) }
        }
        if (store.working) WorkingRow(store.progress, store::stop) { strings.preparingDocuments(it.done, it.total) }
        QuestionField(store)
    }
}

@Composable
private fun ExchangeView(exchange: Exchange, onOpenSource: (AnswerSource) -> Unit) {
    val strings = LocalStrings.current
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(exchange.question, color = colors.primary, fontWeight = FontWeight.SemiBold)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                SelectionContainer { Text(exchange.answer.text, color = colors.onSurface) }
                if (exchange.answer.sources.isEmpty()) {
                    Muted(strings.noSource, Modifier.padding(top = 12.dp))
                } else {
                    exchange.answer.sources.forEach { source ->
                        TextButton(onClick = { onOpenSource(source) }) {
                            Text("[${source.number}] ${strings.sourceName(source.documentTitle, source.pageNumber)}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionField(store: AssistantStore) {
    val strings = LocalStrings.current
    OutlinedTextField(
        value = store.question,
        onValueChange = { store.question = it },
        label = { Text(strings.yourQuestion) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { store.ask() }),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(
            value = store.useDocuments,
            role = Role.Checkbox,
            onValueChange = { store.useDocuments = it },
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = store.useDocuments, onCheckedChange = null)
        Text(strings.useMyDocuments, color = MaterialTheme.colorScheme.onBackground)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
        if (store.conversation.isNotEmpty()) {
            TextButton(onClick = store::startNewConversation, enabled = !store.working) { Text(strings.newConversation) }
        }
        Button(onClick = { store.ask() }, enabled = !store.working && store.question.isNotBlank()) { Text(strings.ask) }
    }
    Muted(strings.aiCanBeWrong)
}
