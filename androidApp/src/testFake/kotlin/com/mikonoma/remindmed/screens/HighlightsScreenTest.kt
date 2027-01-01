package com.mikonoma.remindmed.screens

import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ActivityScenario
import com.mikonoma.remindmed.MainActivity
import org.junit.Test
import kotlin.test.assertTrue

private const val FILLED_IN = "Filled in from the note"

/** What happens to the highlights of a form that was filled in with two times, every third day, a last day, and taken on its own. */
class HighlightsScreenTest : ScreenTest() {
    private val values = listOf("08:00", "20:00", "1 tabletti", "Every few days", "3", "Take on its own", "30 min")

    private fun fillIn(): ActivityScenario<MainActivity> {
        val app = openAppWithModel()
        tap("Add a med")
        type("Name", "Kefalex")
        type("Note", "1 tabletti aamulla ja illalla joka kolmas päivä")
        tap("Fill in from note")
        seeHighlighted()
        return app
    }

    private fun seeHighlighted(except: Set<String> = emptySet()) {
        for (value in values) if (value in except) dontSee(value, FILLED_IN) else see(value, FILLED_IN)
    }

    @Test
    fun `a tap clears only what was tapped, without a change, and undoing stays`() {
        fillIn()
        tap("08:00")
        tap("Cancel")
        seeHighlighted(except = setOf("08:00"))
        tap(Regex("Wed, January 20"))
        tap("Cancel")
        dontSee("Wed, January 20", FILLED_IN)
        tap("30 min")
        seeHighlighted(except = setOf("08:00", "Take on its own", "30 min"))
        tap("Every few days")
        seeHighlighted(except = setOf("08:00", "Take on its own", "30 min", "Every few days", "3"))
        tap("Undo")
        see("Every day")
        dontSee("20:00")
    }

    @Test
    fun `a screen reader's click clears it too`() {
        fillIn()
        click("20:00")
        tap("Cancel")
        click("Every few days")
        seeHighlighted(except = setOf("20:00", "Every few days", "3"))
    }

    @Test
    fun `a field loses it when the focus moves there`() {
        fillIn()
        focusOn("Days from one to the next")
        seeHighlighted(except = setOf("Every few days", "3"))
        focusOn("Amount", index = 0)
        focusOn("Amount", index = 1)
        dontSee("1 tabletti", FILLED_IN)
        see("08:00", FILLED_IN)
    }

    @Test
    fun `a field that has the focus keeps it until it is tapped, also when the screen is built again`() {
        val app = fillIn()
        type("Days from one to the next", "4")
        dontSee("4", FILLED_IN)
        tap("Fill in from note")
        seeHighlighted()
        app.recreate()
        seeHighlighted()
        tap("3")
        seeHighlighted(except = setOf("Every few days", "3"))
        app.recreate()
        seeHighlighted(except = setOf("Every few days", "3"))
    }

    @Test
    fun `got it clears them all and the list, and keeps the values`() {
        fillIn()
        tap("Got it")
        dontSee("Undo")
        dontSee("Got it")
        seeHighlighted(except = values.toSet())
        for (value in values) see(value)
    }

    @Test
    fun `a highlight is there at once, and fades`() {
        fillIn()
        see("20:00")
        val full = colorBehind("20:00")
        compose.mainClock.autoAdvance = false
        click("20:00")
        compose.mainClock.advanceTimeBy(FADE_MS / 2)
        val half = colorBehind("20:00")
        compose.mainClock.advanceTimeBy(FADE_MS)
        val none = colorBehind("20:00")
        compose.mainClock.autoAdvance = true
        assertTrue(full.distanceTo(none) > 0.05, "$full, $none")
        for (end in listOf(full, none)) assertTrue(half.distanceTo(end) in 0.01..full.distanceTo(none) - 0.01, "$full, $half, $none")
    }

    @Test
    fun `a highlight that comes back is whole at once`() {
        fillIn()
        see("20:00")
        val full = colorBehind("20:00")
        tap("Undo")
        dontSee("20:00")
        compose.mainClock.autoAdvance = false
        click("Fill in from note")
        waitForPhone("the highlight") {
            compose.mainClock.advanceTimeByFrame()
            exists("20:00", FILLED_IN)
        }
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        val first = colorBehind("20:00")
        compose.mainClock.autoAdvance = true
        assertTrue(first.distanceTo(full) < 0.01, "$first, $full")
    }

    @Test
    fun `what is typed while it fades is kept`() {
        fillIn()
        focusOn("Days from one to the next")
        compose.mainClock.autoAdvance = false
        for (digit in listOf("1", "2")) {
            append("Days from one to the next", digit)
            compose.mainClock.advanceTimeByFrame()
        }
        compose.mainClock.autoAdvance = true
        waitUntil("both digits") { listOf("312", "123").any { exists(it) } }
        dontSee("Every few days", FILLED_IN)
    }

    private fun Color.distanceTo(other: Color) = listOf(red - other.red, green - other.green, blue - other.blue).sumOf { kotlin.math.abs(it).toDouble() }

    private companion object {
        const val FADE_MS = 300L
    }
}
