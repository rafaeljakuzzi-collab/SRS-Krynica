package app.nexus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.nexus.core.dashboard.DashboardRepository
import app.nexus.core.dashboard.DashboardSummary
import app.nexus.core.lessons.AnswerResult
import app.nexus.core.lessons.GivenAnswer
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.ui.documents.DocumentsStore
import app.nexus.ui.knowledge.KnowledgeStore
import app.nexus.ui.language.LanguageStore
import app.nexus.ui.learn.LearnStore
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.StudyStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class NexusAppTest {
    private val wide = DpSize(1200.dp, 800.dp)
    private val narrow = DpSize(480.dp, 800.dp)
    private val phone = DpSize(360.dp, 740.dp)
    private val temporary = TemporaryCore()
    private val emptySummary = DashboardSummary(0, 0, 0, 0, 0, 0, 0, List(7) { 0L })

    private val files = PlatformFiles(
        pickDocuments = { _, _ -> },
        open = {},
        pickImage = { _, _ -> },
        loadImage = { error("not used") },
    )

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
        awaitText("No lessons here yet.")
    }

    @Test
    fun `dashboard shows counts from the database`() = runComposeUiTest {
        showApp(wide) { DashboardSummary(11, 22, 33, 44, 55, reviewsToday = 66, streakDays = 77, List(7) { 80L + it }) }

        awaitText("11")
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

        awaitText("The dashboard could not be loaded: disk unavailable")
        onNodeWithText("Try again").performClick()

        awaitText("77")
    }

    @Test
    fun `narrow window keeps navigation as labelled icons`() = runComposeUiTest {
        showApp(narrow)

        onNodeWithContentDescription("Review").performClick()

        awaitReviewSection()
    }

    @Test
    fun `phone has the sections below and the language on the dashboard`() = runComposeUiTest {
        showApp(phone)
        awaitText("Weak areas")
        onNodeWithText("N").assertDoesNotExist()

        onNodeWithText("English").performScrollTo().performClick()
        onNodeWithText("Polski").performClick()
        awaitText("Wiedza")
        sidebarItem("Powtórki").performClick()

        awaitText("Nie ma jeszcze fiszek do nauki.")
        sidebarItem("Powtórki").assertIsSelected()
    }

    @Test
    fun `dashboard leads to the due reviews`() = runComposeUiTest {
        showApp(wide) { emptySummary.copy(reviewsDue = 3) }

        awaitText("Review now")
        onNodeWithText("Review now").performClick()

        awaitReviewSection()
        sidebarItem("Review").assertIsSelected()
    }

    @Test
    fun `switches to Polish and remembers it`() = runComposeUiTest {
        showApp(wide)

        onNodeWithText("English").performClick()
        onNodeWithText("Polski").performClick()
        awaitText("Nauka")
        sidebarItem("Nauka").performClick()

        awaitText("Nie ma tu jeszcze lekcji.")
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
    fun `leaves out the assistant where it is not available`() = runComposeUiTest {
        showApp(wide)

        sidebarItem("AI assistant").assertDoesNotExist()
    }

    @Test
    fun `dashboard names weak areas and leads to the lessons`() = runComposeUiTest {
        runBlocking {
            val topic = temporary.core.knowledge.createTopic(temporary.core.knowledge.createSubject("Python"), null, "Lists")
            val question = LessonQuestion(QuestionContent(QuestionType.OPEN, Skill.APPLICATION, "Question", "Answer"))
            val lessons = temporary.core.lessons
            val id = lessons.create(LessonContent("Lesson", "", List(3) { question }), topic)
            lessons.lesson(id)?.questions?.forEach {
                lessons.answer(GivenAnswer(it.id, "", AnswerResult.WRONG), Clock.System.now(), 1.seconds)
            }
        }
        showApp(wide)

        awaitText("Python / Lists")
        onNodeWithText("Practical application: 0 of 3 points").assertExists()
        onNodeWithText("Go to lessons").performScrollTo().performClick()

        sidebarItem("Learn").assertIsSelected()
        awaitText("Lesson")
    }

    private fun ComposeUiTest.awaitReviewSection() = awaitText("No cards to study yet.")

    private fun ComposeUiTest.awaitText(text: String) = waitUntil(timeoutMillis = 5_000) {
        onAllNodesWithText(text).fetchSemanticsNodes().size == 1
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
            val learn = remember {
                temporary.core.run { LearnStore(lessons, knowledge, this.documents, null, progress, scope) }
            }
            Box(Modifier.requiredSize(size)) {
                NexusApp(language, repository, store, documents, study, cards, learn, assistant = null, files)
            }
        }
        // The interface appears once the stored language is loaded.
        waitUntil(timeoutMillis = 5_000) { onAllNodes(isSelectable()).fetchSemanticsNodes().isNotEmpty() }
    }
}
