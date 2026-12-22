package app.nexus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.nexus.core.flashcards.Choice
import app.nexus.core.lessons.LessonContent
import app.nexus.core.lessons.LessonQuestion
import app.nexus.core.lessons.QuestionContent
import app.nexus.core.lessons.QuestionType
import app.nexus.core.lessons.Skill
import app.nexus.ui.learn.LearnScreen
import app.nexus.ui.learn.LearnStore
import app.nexus.ui.theme.NexusTheme
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

@OptIn(ExperimentalTestApi::class)
class LearnScreenTest {
    private val wide = DpSize(960.dp, 740.dp)
    private val narrow = DpSize(320.dp, 740.dp)
    private val temporary = TemporaryCore()
    private val core = temporary.core

    @AfterTest
    fun closeDatabase() = temporary.close()

    @Test
    fun `writes a lesson`() = runComposeUiTest {
        show(narrow)
        click(hasText("New lesson"))
        await(hasText("Title") and hasSetTextAction()).performTextInput("Sums")
        await(hasText("Lesson text") and hasSetTextAction()).performTextInput("How to add.")
        click(hasText("Add question"))
        click(hasText("Open question"))
        await(hasText("Question") and hasSetTextAction()).performScrollTo().performTextInput("5 + 7?")
        await(hasText("Answer") and hasSetTextAction()).performScrollTo().performTextInput("12")
        click(hasText("Save"))

        await(hasText("1 question", substring = true))
        val lesson = runBlocking { core.lessons.lesson(core.lessons.lessons(null).single().id) }
        assertEquals(listOf("5 + 7?" to "12"), lesson?.questions?.map { it.content.prompt to it.content.answer })
    }

    @Test
    fun `asks before throwing away a changed lesson`() = runComposeUiTest {
        show(wide)
        click(hasText("New lesson"))
        await(hasText("Title") and hasSetTextAction()).performTextInput("Sums")
        click(hasContentDescription("Back"))

        click(hasText("Cancel"))
        await(hasText("Sums") and hasSetTextAction())
        click(hasContentDescription("Back"))
        click(hasText("Discard"))

        await(hasText("No lessons here yet."))
    }

    @Test
    fun `learns a lesson and practises it`() = runComposeUiTest {
        createLesson()
        show(narrow)
        click(hasText("Sums"))
        await(hasText("How to add."))
        click(hasText("Practise"))

        await(hasText("2 + 2?"))
        click(hasText("4") and hasClickAction())
        click(hasText("Check"))
        await(hasText("Correct"))
        click(hasText("Next"))

        await(hasText("Add 5 and 7."))
        await(hasText("Your answer") and hasSetTextAction()).performTextInput("11")
        click(hasText("Show answer"))
        await(hasText("12"))
        click(hasText("Partly"))

        await(hasText("1.5 of 2 points"))
    }

    @Test
    fun `takes an exam and sees the result`() = runComposeUiTest {
        createLesson()
        show(wide)
        click(isSelectable() and hasText("Exams"))
        click(hasText("Start exam"))
        click(hasText("4") and hasClickAction())
        await(hasText("Your answer") and hasSetTextAction()).performScrollTo().performTextInput("12, I think")
        assertEquals(0, onAllNodes(hasText("Correct")).fetchSemanticsNodes().size)
        click(hasText("Hand in"))

        await(hasText("Correct"))
        click(hasText("Right"))
        click(hasText("Save result"))

        await(hasText("Earlier exams"))
        await(hasText("2 of 2 points"))
    }

    @Test
    fun `shows progress as an estimate`() = runComposeUiTest {
        createLesson()
        show(wide)
        click(isSelectable() and hasText("Progress"))

        await(hasText("This is an estimate from your answers, not a measurement of what you know."))
        await(hasText("Achievements"))
    }

    private fun createLesson() = runBlocking {
        val questions = listOf(
            QuestionContent(QuestionType.CHOICE, Skill.MEMORIZATION, "2 + 2?", choices = listOf(Choice("3", false), Choice("4", true))),
            QuestionContent(QuestionType.OPEN, Skill.APPLICATION, "Add 5 and 7.", answer = "12"),
        )
        core.lessons.create(LessonContent("Sums", "How to add.", questions.map { LessonQuestion(it) }), topicId = null)
    }

    private fun ComposeUiTest.show(size: DpSize) {
        setContent {
            val scope = rememberCoroutineScope()
            val store = remember { LearnStore(core.lessons, core.knowledge, core.documents, null, core.progress, scope) }
            NexusTheme { Box(Modifier.requiredSize(size)) { LearnScreen(store) } }
        }
    }

    private fun ComposeUiTest.await(matcher: SemanticsMatcher) = run {
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        onNode(matcher)
    }

    /** Scrolls first, because a click on something outside of the window does nothing. */
    private fun ComposeUiTest.click(matcher: SemanticsMatcher) {
        val node = await(matcher)
        val parents = generateSequence(node.fetchSemanticsNode().parent) { it.parent }
        if (parents.any { SemanticsActions.ScrollBy in it.config }) node.performScrollTo()
        node.performClick()
    }
}
