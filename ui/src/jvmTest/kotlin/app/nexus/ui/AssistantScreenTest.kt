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
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.nexus.core.ai.AiSettings
import app.nexus.core.ai.AnswerSource
import app.nexus.ui.assistant.AssistantScreen
import app.nexus.ui.assistant.AssistantStore
import app.nexus.ui.theme.NexusTheme
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class AssistantScreenTest {
    private val wide = DpSize(960.dp, 740.dp)
    private val narrow = DpSize(320.dp, 740.dp)
    private val temporary = TemporaryCore()
    private val core = temporary.core
    private val ai = assertNotNull(core.ai)
    private val server = StubAiServer()
    private val openedSources = mutableListOf<AnswerSource>()

    @AfterTest
    fun cleanUp() {
        server.close()
        temporary.close()
    }

    @Test
    fun `starts with the settings and connects`() = runComposeUiTest {
        show(narrow)

        await(isSelectable() and hasText("Settings")).assertIsSelected()
        await(hasText("Address") and hasSetTextAction()).performTextReplacement(server.address)
        click(hasText("Connect"))

        await(hasText("Connected."))
        await(hasText("writer") and hasClickAction()).assertExists()
    }

    @Test
    fun `warns when texts would leave this computer`() = runComposeUiTest {
        show(wide)
        await(hasText("Address") and hasSetTextAction()).performTextReplacement("http://192.168.0.5:1234")

        await(hasText("This address is not on this computer.", substring = true)).assertExists()
    }

    @Test
    fun `answers a question and opens its source`() = runComposeUiTest {
        prepare()
        server.answer = "The brothers [1]."
        show(wide)

        await(hasText("Your question") and hasSetTextAction()).performTextInput("Who were Romulus and Remus?")
        click(hasText("Ask") and !isSelectable())

        await(hasText("The brothers [1].")).assertIsDisplayed()
        click(hasText("[1] rome"))
        assertEquals(listOf("rome"), openedSources.map { it.documentTitle })
    }

    @Test
    fun `the conversation keeps most of a narrow window`() = runComposeUiTest {
        prepare()
        show(narrow)
        await(hasText("Your question") and hasSetTextAction()).performTextInput("Who?")
        click(hasText("Ask") and !isSelectable())
        await(hasText("New conversation"))

        val field = onNode(hasText("Your question") and hasSetTextAction()).getUnclippedBoundsInRoot()

        assertTrue(field.top > narrow.height / 2, "The question field starts at ${field.top}")
    }

    @Test
    fun `explains why there is no answer`() = runComposeUiTest {
        prepare()
        server.close()
        show(wide)

        await(hasText("Your question") and hasSetTextAction()).performTextInput("Who?")
        click(hasText("Ask") and !isSelectable())

        await(hasText("The AI program does not answer.", substring = true)).assertIsDisplayed()
    }

    @Test
    fun `quiz questions are edited before they are saved`() = runComposeUiTest {
        prepare()
        server.answer = """{"cards":[{"question":"Who?","answer":"Romulus","wrong_answers":["Nero","Cato","Caesar"],""" +
            """"explanation":"He did.","source":1}]}"""
        show(narrow)
        click(isSelectable() and hasText("Create"))
        click(hasText("Choose a document"))
        click(hasText("rome"))
        click(hasText("Quiz questions"))
        click(hasText("Create") and !isSelectable())

        await(hasText("Who?") and hasSetTextAction()).performTextReplacement("Who founded Rome?")
        assertEquals(emptyList(), runBlocking { core.flashcards.cards(null) })
        await(hasText("Save cards: 1")).performScrollTo().performClick()

        await(hasText("Saved."))
        assertEquals(listOf("Who founded Rome?"), runBlocking { core.flashcards.cards(null) }.map { it.front })
    }

    private fun prepare() = runBlocking {
        ai.manager.save(AiSettings(server.address, "writer"))
        core.documents.import(temporary.directory.resolve("rome.md").also { it.writeText("Romulus and Remus") }.toString())
    }

    private fun ComposeUiTest.show(size: DpSize) = setContent {
        val scope = rememberCoroutineScope()
        val store = remember { AssistantStore(ai, core.documents, core.knowledge, core.flashcards, scope) }
        NexusTheme { Box(Modifier.requiredSize(size)) { AssistantScreen(store, onOpenSource = { openedSources += it }) } }
    }

    private fun ComposeUiTest.await(matcher: SemanticsMatcher) = run {
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        onNode(matcher)
    }

    private fun ComposeUiTest.click(matcher: SemanticsMatcher) {
        await(matcher).performClick()
    }
}
