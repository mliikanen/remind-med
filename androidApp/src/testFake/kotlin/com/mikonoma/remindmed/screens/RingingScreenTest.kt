package com.mikonoma.remindmed.screens

import android.app.Activity
import android.content.Intent
import android.view.KeyEvent
import androidx.test.core.app.ActivityScenario
import org.junit.Test
import java.time.Duration

class RingingScreenTest : ScreenTest() {
    /** Waits until the ringing screen has closed itself, and removes it as Android does then. */
    private fun ActivityScenario<Activity>.awaitClosed() {
        lateinit var activity: Activity
        onActivity { activity = it }
        waitForPhone("the ringing screen closed") { activity.isFinishing }
        close()
    }

    private fun ActivityScenario<Activity>.press(key: Int) = onActivity { activity ->
        listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { activity.dispatchKeyEvent(KeyEvent(it, key)) }
    }

    /** Opens the app with these meds due, and lets the alarm ring. */
    private fun ringFor(reminders: String): ActivityScenario<Activity> {
        openApp(reminders).close()
        return ring().also { see(HINT) }
    }

    @Test
    fun `take all ends the reminder`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium")
        see("Vitamin D")
        see("Magnesium")
        tap("Take all")
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
    }

    @Test
    fun `each med takes its own answer`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium")
        tap("Taken", under = "Vitamin D")
        dontSee("Vitamin D")
        see("Magnesium")
        tap("Skip")
        ringing.awaitClosed()
        openApp()
        see("Taken")
        see("Skipped")
    }

    @Test
    fun `volume presses add up, and the snoozed reminder can be answered`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium")
        ringing.press(KeyEvent.KEYCODE_VOLUME_DOWN)
        see("Snoozed 10 minutes")
        ringing.press(KeyEvent.KEYCODE_VOLUME_UP)
        see("Snoozed 20 minutes")
        ringing.awaitClosed()
        openApp()
        see("Snoozed 20 minutes")
        see(Regex("Rings again at .*"))
        tap("Take all")
        see("Nothing due")
    }

    @Test
    fun `snoozed it rings again, asking only for what is unanswered`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium")
        tap("Taken", under = "Vitamin D")
        dontSee("Vitamin D")
        tap("Snooze 10 minutes")
        see("Rings again at 12:10")
        ringing.awaitClosed()
        pass(Duration.ofMinutes(10))
        ring()
        see("Due 11:59")
        see("Magnesium")
        dontSee("Vitamin D")
        dontSee("Rings again at 12:10")
    }

    @Test
    fun `the power button snoozes`() {
        ringFor("-1: Iron")
        phone.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        see("Snoozed 10 minutes")
    }

    @Test
    fun `the notification snoozes`() {
        ringFor("-1: Iron")
        val button = notification().actions.single()
        check(button.title == "Snooze 10 minutes")
        button.actionIntent.send()
        see("Snoozed 10 minutes")
    }

    private companion object {
        const val HINT = "Or press the volume or power button. Each volume press adds the same again."
    }
}
