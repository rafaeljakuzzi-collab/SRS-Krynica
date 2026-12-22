package app.nexus.android

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.nexus.ui.language.Strings
import app.nexus.ui.language.languageOf
import app.nexus.ui.navigation.Destination
import java.util.Locale
import kotlin.test.Test
import org.junit.runner.RunWith

/** Android replaces the activity when the phone is turned. The phone must be unlocked for this test. */
@RunWith(AndroidJUnit4::class)
class RotationTest {
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val strings = Strings(languageOf(Locale.getDefault().language))

    @Test
    fun staysInTheSameSectionWhenThePhoneIsTurned() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor(strings.shortLabel(Destination.KnowledgeBase)).clickable().performAction(AccessibilityNodeInfo.ACTION_CLICK)
            waitFor(strings.newSubject)

            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            waitUntil("the phone is turned") { scenario.isLandscape().takeIf { it } }

            waitFor(strings.newSubject)
        }
    }

    private fun ActivityScenario<MainActivity>.isLandscape(): Boolean {
        var landscape = false
        onActivity { landscape = it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
        return landscape
    }

    private fun waitFor(text: String): AccessibilityNodeInfo = waitUntil("\"$text\" is shown") {
        automation.rootInActiveWindow?.descendants()?.firstOrNull { it.text?.toString() == text && it.isVisibleToUser }
    }

    /** Compose does not answer Android's own search for a text. */
    private fun AccessibilityNodeInfo.descendants(): Sequence<AccessibilityNodeInfo> = sequence {
        yield(this@descendants)
        for (index in 0 until childCount) getChild(index)?.let { yieldAll(it.descendants()) }
    }

    private fun AccessibilityNodeInfo.clickable(): AccessibilityNodeInfo =
        generateSequence(this) { it.parent }.first { it.isClickable }

    private fun <T : Any> waitUntil(what: String, find: () -> T?): T {
        val end = System.nanoTime() + 10_000_000_000
        while (System.nanoTime() < end) {
            find()?.let { return it }
            Thread.sleep(100)
        }
        throw AssertionError("Waited 10 seconds, but not: $what")
    }
}
