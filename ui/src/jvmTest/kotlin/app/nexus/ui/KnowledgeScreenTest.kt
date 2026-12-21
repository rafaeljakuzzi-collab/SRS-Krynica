package app.nexus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.nexus.core.knowledge.NoteFilter
import app.nexus.ui.knowledge.KnowledgeScreen
import app.nexus.ui.knowledge.KnowledgeStore
import app.nexus.ui.theme.NexusTheme
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class KnowledgeScreenTest {
    private val wide = DpSize(960.dp, 740.dp)
    private val narrow = DpSize(320.dp, 740.dp)
    private val temporary = TemporaryCore()
    private val repository = temporary.core.knowledge

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `creates a subject, a topic and a note in it`() = runComposeUiTest {
        show(wide)

        click(hasText("New subject"))
        type("Name", "Programming")
        click(hasText("Save"))
        click(hasContentDescription("Actions for Programming"))
        click(hasText("Add topic"))
        type("Name", "Python")
        click(hasText("Save"))
        click(hasText("Python"))
        click(hasText("New note"))
        type("Title", "Lists")
        type("Write your note…", "Ordered collections")

        waitUntil(timeoutMillis = 5_000) {
            runBlocking { repository.notes(NoteFilter.All).singleOrNull()?.preview == "Ordered collections" }
        }
        val topic = runBlocking { repository.outline() }.single().topics.single()
        assertEquals("Python", topic.name)
        assertEquals("Lists", runBlocking { repository.notes(NoteFilter.InTopic(topic.id)) }.single().title)
    }

    @Test
    fun `does not accept a blank name`() = runComposeUiTest {
        show(wide)

        click(hasText("New subject"))

        await(hasText("Save")).assertIsNotEnabled()
    }

    @Test
    fun `asks before deleting a subject`() = runComposeUiTest {
        runBlocking { repository.createSubject("History") }
        show(wide)

        click(hasContentDescription("Actions for History"))
        click(hasText("Delete"))
        assertEquals(1, runBlocking { repository.outline() }.size)
        await(hasText("kept under Unfiled", substring = true)).assertIsDisplayed()
        click(hasText("Delete"))

        waitUntil(timeoutMillis = 5_000) { runBlocking { repository.outline() }.isEmpty() }
    }

    @Test
    fun `adds and removes a tag on a note`() = runComposeUiTest {
        val note = runBlocking { repository.createNote(null).also { repository.updateNote(it.id, "Rome", "") } }.id
        show(wide)

        click(hasText("Rome"))
        type("Add tag", "exam")
        click(hasContentDescription("Add tag"))
        waitUntil(timeoutMillis = 5_000) { runBlocking { repository.note(note) }?.tags == listOf("exam") }

        click(hasContentDescription("Remove tag exam"))
        waitUntil(timeoutMillis = 5_000) { runBlocking { repository.note(note) }?.tags == emptyList<String>() }
    }

    @Test
    fun `narrow window shows one pane at a time with a way back`() = runComposeUiTest {
        runBlocking { repository.updateNote(repository.createNote(null).id, "Rome", "Founded") }
        show(narrow)

        click(hasText("All notes"))
        click(hasText("Rome"))
        await(hasText("Founded") and hasSetTextAction()).assertIsDisplayed()
        click(hasContentDescription("Back"))
        await(hasText("New note"))
        click(hasContentDescription("Back"))

        await(hasText("New subject")).assertIsDisplayed()
    }

    private fun ComposeUiTest.show(size: DpSize) = setContent {
        val scope = rememberCoroutineScope()
        val store = remember { KnowledgeStore(repository, scope) }
        NexusTheme { Box(Modifier.requiredSize(size)) { KnowledgeScreen(store) } }
    }

    /** The database works on another thread, so results appear a moment later. */
    private fun ComposeUiTest.await(matcher: SemanticsMatcher) = run {
        waitUntil(timeoutMillis = 5_000) { onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        onNode(matcher)
    }

    private fun ComposeUiTest.click(matcher: SemanticsMatcher) {
        await(matcher).performClick()
    }

    private fun ComposeUiTest.type(label: String, text: String) {
        await(hasText(label) and hasSetTextAction()).performTextInput(text)
    }
}
