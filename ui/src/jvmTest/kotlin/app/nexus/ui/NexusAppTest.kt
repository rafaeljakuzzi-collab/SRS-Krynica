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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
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
import app.nexus.ui.language.LanguageStore
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.StudyStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class NexusAppTest {
    private val wide = DpSize(1200.dp, 800.dp)
    private val narrow = DpSize(380.dp, 800.dp)
    private val temporary = TemporaryCore()
    private val emptySummary = DashboardSummary(0, 0, 0, 0, 0, 0, 0, List(7) { 0L })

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
        showApp(wide) { DashboardSummary(11, 22, 33, 44, 55, reviewsToday = 66, streakDays = 77, List(7) { 80L + it }) }

        listOf("11", "22", "33", "44", "55", "66", "77", "80", "86").forEach { onNodeWithText(it).assertExists() }
    }

    @Test
    fun `dashboard offers a retry when loading fails`() = runComposeUiTest {
        var attempts = 0
        showApp(wide) {
            attempts++
            if (attempts == 1) error("disk unavailable")
            emptySummary.copy(subjects = 77)
        }

        onNodeWithText("disk unavailable", substring = true).assertIsDisplayed()
        onNodeWithText("Try again").performClick()

        onNodeWithText("77").assertExists()
    }

    @Test
    fun `narrow window keeps navigation as labelled icons`() = runComposeUiTest {
        showApp(narrow)

        onNodeWithContentDescription("Review").performClick()

        awaitReviewSection()
    }

    @Test
    fun `dashboard leads to the due reviews`() = runComposeUiTest {
        showApp(wide) { emptySummary.copy(reviewsDue = 3) }

        onNodeWithText("Review now").performClick()

        awaitReviewSection()
        sidebarItem("Review").assertIsSelected()
    }

    @Test
    fun `switches to Polish and remembers it`() = runComposeUiTest {
        showApp(wide)

        onNodeWithText("English").performClick()
        onNodeWithText("Polski").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Nauka").fetchSemanticsNodes().isNotEmpty() }
        sidebarItem("Nauka").performClick()

        onNodeWithText("Planowane w fazie 6").assertIsDisplayed()
        waitUntil(timeoutMillis = 5_000) { runBlocking { temporary.core.settings.get("language") } == "pl" }
    }

    @Test
    fun `starts in the language the user chose`() = runComposeUiTest {
        runBlocking { temporary.core.settings.set("language", "pl") }
        showApp(wide, systemLanguage = "en")

        sidebarItem("Pulpit").assertIsSelected()
    }

    @Test
    fun `starts in Polish on a Polish system`() = runComposeUiTest {
        showApp(wide, systemLanguage = "pl")

        sidebarItem("Pulpit").assertIsSelected()
    }

    @Test
    fun `says where the assistant works when it is not available`() = runComposeUiTest {
        showApp(wide)

        sidebarItem("AI assistant").performClick()

        onNodeWithText("The assistant is only available in the Windows app for now.").assertIsDisplayed()
    }

    private fun ComposeUiTest.awaitReviewSection() = waitUntil(timeoutMillis = 5_000) {
        onAllNodesWithText("No cards to study yet.").fetchSemanticsNodes().size == 1
    }

    private fun ComposeUiTest.sidebarItem(label: String) = onNode(isSelectable() and hasText(label))

    private fun ComposeUiTest.showApp(
        size: DpSize,
        systemLanguage: String = "en",
        repository: DashboardRepository = DashboardRepository { emptySummary },
    ) {
        setContent {
            val scope = rememberCoroutineScope()
            val language = remember { LanguageStore(temporary.core.settings, scope, systemLanguage) }
            val store = remember { KnowledgeStore(temporary.core.knowledge, scope) }
            val documents = remember { DocumentsStore(temporary.core.documents, temporary.core.knowledge, scope) }
            val study = remember { StudyStore(temporary.core.flashcards, scope) }
            val cards = remember { CardsStore(temporary.core.flashcards, temporary.core.knowledge, scope) }
            Box(Modifier.requiredSize(size)) {
                NexusApp(language, repository, store, documents, study, cards, assistant = null, files = null)
            }
        }
        // The interface appears once the stored language is loaded.
        waitUntil(timeoutMillis = 5_000) { onAllNodes(isSelectable()).fetchSemanticsNodes().isNotEmpty() }
    }
}
