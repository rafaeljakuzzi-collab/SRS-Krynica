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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.nexus.ui.documents.DocumentsScreen
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.theme.NexusTheme
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DocumentsScreenTest {
    private val wide = DpSize(960.dp, 740.dp)
    private val narrow = DpSize(320.dp, 740.dp)
    private val temporary = TemporaryCore()
    private val file = temporary.directory.resolve("rome.md").also { it.writeText("Romulus and Remus") }.toString()
    private val opened = mutableListOf<String>()
    private val files = PlatformFiles(
        pickDocuments = { _, onPicked -> onPicked(listOf(file)) },
        open = { opened += it },
        pickImage = { _, _ -> },
        loadImage = { error("not used") },
    )

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `imports a picked file and shows its text`() = runComposeUiTest {
        show(wide)

        click(hasText("Import files"))
        await(hasText("Imported 1 document.", substring = true))
        click(hasText("rome"))

        await(hasText("Romulus and Remus")).assertIsDisplayed()
        click(hasText("Open original"))
        waitUntil(timeoutMillis = 5_000) { opened.singleOrNull()?.endsWith("rome.md") == true }
    }

    @Test
    fun `finds text inside documents`() = runComposeUiTest {
        show(narrow)
        click(hasText("Import files"))
        await(hasText("rome"))

        await(hasText("Search in documents") and hasSetTextAction()).performTextInput("remus")
        click(hasText("Romulus and Remus"))

        await(hasContentDescription("Back")).performClick()
        await(hasText("remus") and hasSetTextAction()).assertIsDisplayed()
    }

    private fun ComposeUiTest.show(size: DpSize) = setContent {
        val scope = rememberCoroutineScope()
        val store = remember { DocumentsStore(temporary.core.documents, temporary.core.knowledge, scope) }
        NexusTheme { Box(Modifier.requiredSize(size)) { DocumentsScreen(store, files) } }
    }

    /** The database works on another thread, so results appear a moment later. */
    private fun ComposeUiTest.await(matcher: SemanticsMatcher) = run {
        waitUntil(timeoutMillis = 5_000) { onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        onNode(matcher)
    }

    private fun ComposeUiTest.click(matcher: SemanticsMatcher) {
        await(matcher).performClick()
    }
}
