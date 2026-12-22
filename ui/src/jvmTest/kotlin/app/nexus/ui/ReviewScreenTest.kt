package app.nexus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.nexus.core.flashcards.CardContent
import app.nexus.core.flashcards.CardType
import app.nexus.core.flashcards.Rating
import app.nexus.ui.review.CardsStore
import app.nexus.ui.review.ReviewScreen
import app.nexus.ui.review.StudyStore
import app.nexus.ui.theme.NexusTheme
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class ReviewScreenTest {
    private val wide = DpSize(960.dp, 740.dp)
    private val narrow = DpSize(320.dp, 740.dp)
    private val temporary = TemporaryCore()
    private val cards = temporary.core.flashcards
    private val image = temporary.directory.resolve("map.png").also { it.writeText("image") }.toString()
    private val files = PlatformFiles(
        pickDocuments = { _, _ -> },
        open = {},
        pickImage = { _, onPicked -> onPicked(image) },
        loadImage = { ImageBitmap(8, 8) },
    )

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `creates a card and studies it`() = runComposeUiTest {
        show(narrow)
        await(hasText("No cards to study yet.")).assertIsDisplayed()

        click(hasText("Cards"))
        click(hasText("New card"))
        await(hasText("Question") and hasSetTextAction()).performTextInput("Capital of Poland?")
        await(hasText("Answer") and hasSetTextAction()).performTextInput("Warsaw")
        click(hasText("Save"))
        await(hasText("Capital of Poland?")).assertIsDisplayed()
        click(hasText("Study"))
        click(hasText("Show answer"))
        await(hasText("Warsaw")).assertIsDisplayed()
        click(hasText("Easy"))

        await(hasText("Nothing to review now.")).assertIsDisplayed()
    }

    @Test
    fun `can be used with the keyboard`() = runComposeUiTest {
        val id = runBlocking { cards.create(CardContent(CardType.BASIC, "Question 1", "Answer 1"), null) }
        show(wide)
        await(hasText("Question 1"))

        press(Key.Spacebar)
        await(hasText("Answer 1"))
        press(Key.Four)

        await(hasText("Nothing to review now."))
        assertEquals(Rating.EASY, runBlocking { cards.reviews(id).single().rating })
    }

    @Test
    fun `typing an answer does not trigger the shortcuts`() = runComposeUiTest {
        runBlocking { cards.create(CardContent(CardType.SHORT_ANSWER, "Largest planet?", "Jupiter"), null) }
        show(wide)

        await(hasSetTextAction()).performTextInput("the planet 4")
        press(Key.Spacebar)
        await(hasText("Show answer")).assertIsDisplayed()
        press(Key.Enter)

        await(hasText("Jupiter")).assertIsDisplayed()
        await(hasText("the planet 4", substring = true)).assertIsDisplayed()
    }

    @Test
    fun `picks and shows an image`() = runComposeUiTest {
        show(wide)
        click(hasText("Cards"))
        click(hasText("New card"))
        click(hasText("Image"))
        click(hasText("Choose image"))
        await(hasContentDescription("Card image")).assertExists()
        await(hasText("Answer") and hasSetTextAction()).performTextInput("Poland")
        click(hasText("Save"))
        await(hasText("(Image)"))

        click(hasText("Study"))
        await(hasContentDescription("Card image")).assertIsDisplayed()
    }

    @Test
    fun `suspends, reschedules, shows history and deletes from the menu`() = runComposeUiTest {
        val id = runBlocking { cards.create(CardContent(CardType.BASIC, "Q", "A"), null) }
        show(wide)
        click(hasText("Cards"))

        menu("Suspend")
        await(hasText("Suspended", substring = true)).assertIsDisplayed()
        menu("Resume")
        menu("Set due date")
        await(hasText("Days from now") and hasSetTextAction()).performTextInput("5")
        click(hasText("Set"))
        await(hasText("Due in 5 days", substring = true)).assertIsDisplayed()
        menu("Review history")
        await(hasText("This card has not been reviewed yet.")).assertIsDisplayed()
        click(hasText("Close"))
        menu("Delete")
        click(hasText("Delete"))

        await(hasText("No cards here yet."))
        assertEquals(null, runBlocking { cards.card(id) })
    }

    private fun ComposeUiTest.menu(action: String) {
        click(hasContentDescription("Actions for Q"))
        click(hasText(action))
    }

    private fun ComposeUiTest.press(key: Key) {
        onNode(isRoot()).performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(size: DpSize) = setContent {
        val scope = rememberCoroutineScope()
        val study = remember { StudyStore(cards, scope) }
        val list = remember { CardsStore(cards, temporary.core.knowledge, scope) }
        NexusTheme { Box(Modifier.requiredSize(size)) { ReviewScreen(study, list, files) } }
    }

    private fun ComposeUiTest.await(matcher: SemanticsMatcher) = run {
        waitUntil(timeoutMillis = 5_000) { onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        onNode(matcher)
    }

    private fun ComposeUiTest.click(matcher: SemanticsMatcher) {
        await(matcher).performClick()
        waitForIdle()
    }
}
