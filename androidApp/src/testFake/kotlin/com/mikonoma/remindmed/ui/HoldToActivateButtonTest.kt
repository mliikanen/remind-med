package com.mikonoma.remindmed.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The time passes only when a test says so. It takes 600 ms to fill, and 1200 ms to empty. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [36])
class HoldToActivateButtonTest {
    private val compose = createComposeRule()

    /** The screen that shows the button isn't in the app's manifest. */
    private val screen = object : ExternalResource() {
        override fun before() {
            val app = RuntimeEnvironment.getApplication()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        }
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(screen).around(compose)

    private var subject by mutableStateOf("one")
    private val acted = mutableListOf<String>()
    private val hold = mutableListOf<Hold>()
    private val button get() = compose.onNodeWithText("Hold")
    private val part get() = hold.last().part

    @Before
    fun show() {
        compose.mainClock.autoAdvance = false
        val colors = FillColors(Color.White, Color.Black)
        compose.setContent {
            val current = subject
            val state = remember(current) { Hold().also(hold::add) }
            HoldToActivateButton("Hold", "act", colors, colors, subject = current, hold = state) { acted += current }
        }
        pass(100)
    }

    private fun pass(millis: Long) {
        // Lets the button notice what has just happened.
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(millis)
    }

    private fun press() = button.performTouchInput { down(center) }

    private fun release() = button.performTouchInput { up() }

    private fun assertPart(expected: Float) = assertTrue(part in expected - 0.1f..expected + 0.1f, "$part instead of $expected")

    @Test
    fun `it acts once, when it is full, and stays full until the finger is lifted`() {
        press()
        pass(500)
        assertEquals(emptyList(), acted)
        pass(200)
        assertEquals(listOf("one"), acted)
        pass(2_000)
        assertEquals(1f, part)
        release()
        pass(100)
        assertEquals(listOf("one"), acted)
        assertEquals(0f, part)
    }

    @Test
    fun `let go, it empties at half the speed, and held again it goes on from there`() {
        press()
        pass(450)
        assertPart(0.75f)
        release()
        pass(300)
        assertPart(0.5f)
        press()
        pass(200)
        assertEquals(emptyList(), acted)
        pass(200)
        assertEquals(listOf("one"), acted)
    }

    @Test
    fun `let go for long enough, it is empty`() {
        press()
        pass(450)
        release()
        pass(1_100)
        assertEquals(0f, part)
        press()
        pass(500)
        assertEquals(emptyList(), acted)
    }

    @Test
    fun `sliding off it counts as letting go`() {
        press()
        pass(450)
        assertPart(0.75f)
        button.performTouchInput { moveTo(Offset(center.x, height * 5f)) }
        pass(2_000)
        assertEquals(emptyList(), acted)
        assertEquals(0f, part)
    }

    @Test
    fun `when what it acts on changes, it has to be held again`() {
        press()
        pass(450)
        assertPart(0.75f)
        subject = "two"
        pass(2_000)
        assertEquals(emptyList(), acted)
        release()
        pass(100)
        press()
        pass(900)
        assertEquals(listOf("two"), acted)
    }

    @Test
    fun `a key acts at once`() {
        button.requestFocus()
        pass(100)
        button.performKeyInput { pressKey(Key.Enter) }
        pass(100)
        assertEquals(listOf("one"), acted)
    }
}
