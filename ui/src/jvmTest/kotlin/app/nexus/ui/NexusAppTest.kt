package app.nexus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.core.dashboard.DashboardSummary
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.knowledge.KnowledgeStore
import kotlin.test.AfterTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class NexusAppTest {
    private val wide = DpSize(1200.dp, 800.dp)
    private val narrow = DpSize(380.dp, 800.dp)
    private val temporary = TemporaryCore()

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `opens on the dashboard`() = runComposeUiTest {
        showApp(wide)

        sidebarItem("Dashboard").assertIsSelected()
    }

    @Test
    fun `sidebar switches to the chosen section`() = runComposeUiTest {
        showApp(wide)

        sidebarItem("Learn").performClick()

        sidebarItem("Learn").assertIsSelected()
        onNodeWithText("Planned for Phase 6").assertIsDisplayed()
    }

    @Test
    fun `dashboard shows counts from the database`() = runComposeUiTest {
        showApp(wide) { DashboardSummary(subjects = 11, notes = 22, documents = 33, flashcards = 44, reviewsDue = 55) }

        listOf("11", "22", "33", "44", "55").forEach { onNodeWithText(it).assertExists() }
    }

    @Test
    fun `dashboard offers a retry when loading fails`() = runComposeUiTest {
        var attempts = 0
        showApp(wide) {
            attempts++
            if (attempts == 1) error("disk unavailable")
            DashboardSummary(77, 0, 0, 0, 0)
        }

        onNodeWithText("disk unavailable", substring = true).assertIsDisplayed()
        onNodeWithText("Try again").performClick()

        onNodeWithText("77").assertExists()
    }

    @Test
    fun `narrow window keeps navigation as labelled icons`() = runComposeUiTest {
        showApp(narrow)

        onNodeWithContentDescription("Review").performClick()

        onNodeWithText("Planned for Phase 4").assertIsDisplayed()
    }

    private fun ComposeUiTest.sidebarItem(label: String) = onNode(isSelectable() and hasText(label))

    private fun ComposeUiTest.showApp(
        size: DpSize,
        repository: DashboardRepository = DashboardRepository { DashboardSummary(0, 0, 0, 0, 0) },
    ) = setContent {
        val scope = rememberCoroutineScope()
        val store = remember { KnowledgeStore(temporary.core.knowledge, scope) }
        val documents = remember { DocumentsStore(temporary.core.documents, temporary.core.knowledge, scope) }
        Box(Modifier.requiredSize(size)) { NexusApp(repository, store, documents, files = null) }
    }
}
