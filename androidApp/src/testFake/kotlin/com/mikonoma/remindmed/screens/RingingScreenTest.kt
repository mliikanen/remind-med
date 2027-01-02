package com.mikonoma.remindmed.screens

import android.app.Activity
import android.app.Notification
import android.content.Intent
import android.os.VibratorManager
import android.view.KeyEvent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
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
        return ring().also { seeScreen("ringing-screen") }
    }

    /** As [ringFor], but the user hasn't allowed full-screen alarms. */
    private fun ringAsNotification(reminders: String) {
        NotificationsOfPhone.canUseFullScreen = false
        openApp(reminders).close()
        soundAlarm()
    }

    @Test
    fun `take all ends the reminder`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium")
        see("Vitamin D")
        see("Magnesium")
        hold("Take all")
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
    }

    @Test
    fun `skip all ends the reminder`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium")
        hold("Skip all")
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
        see("Skipped")
        dontSee("Taken")
    }

    @Test
    fun `the rest is answered in one go, and a single med has only its own answers`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium, Zinc")
        tapIn("due-med", "Vitamin D", "due-med-skip")
        dontSee("Vitamin D")
        see("Take all")
        tapIn("due-med", "Zinc", "due-med-skip")
        dontSee("Take all")
        dontSee("Skip all")
        tap("Taken")
        ringing.awaitClosed()
    }

    @Test
    fun `each med takes its own answer`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium")
        tapIn("due-med", "Vitamin D", "due-med-taken")
        dontSee("Vitamin D")
        see("Magnesium")
        tap("Skip")
        ringing.awaitClosed()
        openApp()
        see("Taken")
        see("Skipped")
    }

    @Test
    fun `volume presses set the length, and the snoozed reminder can be answered`() {
        val ringing = ringFor("-1: Vitamin D, Magnesium")
        ringing.press(KeyEvent.KEYCODE_VOLUME_DOWN)
        see("Snoozed 10 minutes")
        ringing.press(KeyEvent.KEYCODE_VOLUME_UP)
        see("Snoozed 15 minutes")
        ringing.awaitClosed()
        openApp()
        see("Snoozed 15 minutes")
        see(Regex("Rings again at .*"))
        hold("Take all")
        see("Nothing due")
    }

    @Test
    fun `the alarm rings for what is due`() {
        ringFor("-1: Iron; 900: Zinc")
        see("1 tablet · Due 11:59")
        see("Iron")
        dontSee("Zinc")
        check(notification().extras.getString(Notification.EXTRA_TEXT) == "Iron")
    }

    @Test
    fun `each med shows when it was due`() {
        ringFor("-1: Iron; -7200: Zinc")
        see("1 tablet · Due 10:00")
        see("1 tablet · Due 11:59")
    }

    @Test
    fun `a med from the day before says so`() {
        ringFor("-50000: Iron")
        see("1 tablet · Due yesterday at 22:06")
    }

    @Test
    fun `an answer from another phone ends the alarm`() {
        openApp("-1: Iron").also {
            tap("Account and settings")
            tap("Sign in with Google")
            see("Signed in as anna@example.com")
        }.close()
        val ringing = ring()
        seeScreen("ringing-screen")
        runBlocking { otherPhone.take("Iron") }
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
        see("Taken")
    }

    @Test
    fun `a snooze sets the alarm to when it ends`() {
        ringFor("-1: Iron")
        tap("Snooze 10 minutes")
        see("Rings again at 12:10")
        seeAlarmAt("12:10")
    }

    @Test
    fun `another length is chosen on a locked phone, and turning it keeps the choice`() {
        isLocked = true
        val ringing = ringFor("-1: Iron")
        tap("Other")
        seeAlarmAt("12:10")
        tap("1 hour")
        tap("30 minutes")
        see("Snooze 1 hour 30 minutes")
        // Longer than the screen stays after a snooze.
        idleFor(seconds = 10)
        ringing.recreate()
        see("Snooze 1 hour 30 minutes")
        tap("Snooze")
        seeAlarmAt("13:30")
        see("Snoozed 1 hour 30 minutes")
        ringing.awaitClosed()
    }

    /** What is outside the scrolling part is only seen if it is in view (`see`). */
    private fun seeAnswersAndSnoozes() = listOf("Take all", "Skip all", "Snooze 10 minutes", "Snooze 30 minutes", "Snooze 1 hour", "Other").forEach(::see)

    @Test
    fun `with many meds on a small phone, each can be answered and the rest stays in view`() {
        RuntimeEnvironment.setQualifiers(SMALL)
        ringFor("-1: ${MANY.joinToString()}")
        MANY.dropLast(1).forEach {
            seeAnswersAndSnoozes()
            tapIn("due-med", it, "due-med-taken")
            dontSee(it)
        }
        see(MANY.last())
    }

    @Test
    fun `a snooze doesn't move the buttons`() {
        RuntimeEnvironment.setQualifiers(SMALL)
        val ringing = ringFor("-1: ${MANY.joinToString()}")
        val before = listOf("Take all", "Other").map(::topOf)
        ringing.press(KeyEvent.KEYCODE_VOLUME_UP)
        see("Snoozed 10 minutes")
        seeAnswersAndSnoozes()
        assertEquals(before, listOf("Take all", "Other").map(::topOf))
    }

    @Test
    fun `large text on a small phone leaves room for the meds`() {
        RuntimeEnvironment.setQualifiers(SMALL)
        RuntimeEnvironment.setFontScale(2f)
        ringFor("-1: Vitamin D, Magnesium")
        seeAnswersAndSnoozes()
        tapIn("due-med", "Magnesium", "due-med-skip")
        dontSee("Magnesium")
        see("Vitamin D")
    }

    @Test
    fun `half an hour and an hour take one tap`() {
        ringFor("-1: Iron")
        tap("Snooze 30 minutes")
        seeAlarmAt("12:30")
        tap("Snooze 1 hour")
        seeAlarmAt("13:00")
    }

    @Test
    fun `the power button snoozes`() {
        ringFor("-1: Iron")
        phone.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        see("Snoozed 10 minutes")
    }

    @Test
    fun `the power button keeps a longer snooze of the volume keys`() {
        val ringing = ringFor("-1: Iron")
        repeat(2) { ringing.press(KeyEvent.KEYCODE_VOLUME_UP) }
        seeAlarmAt("12:15")
        phone.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        ringing.awaitClosed()
        openApp()
        see("Snoozed 15 minutes")
        seeAlarmAt("12:15")
    }

    @Test
    fun `a press that can't change the length vibrates twice`() {
        val ringing = ringFor("-1: Iron")
        ringing.press(KeyEvent.KEYCODE_VOLUME_DOWN)
        see("Snoozed 10 minutes")
        vibrates(times = 1)
        ringing.press(KeyEvent.KEYCODE_VOLUME_DOWN)
        see("Snoozed 5 minutes")
        vibrates(times = 1)
        AppAtNoon.afterNoon = Duration.ofMillis(500)
        ringing.press(KeyEvent.KEYCODE_VOLUME_DOWN)
        vibrates(times = 2)
        see("Snoozed 5 minutes")
    }

    @Test
    fun `a note is shown where the med is answered, with its line breaks`() {
        ringFor("-1: Iron, Magnesium [$NOTE]")
        see("Magnesium")
        check(!exists(NOTE)) { "the note shows before it is asked for" }
        tap(Regex("Magnesium"))
        see(NOTE)
        tapIn("due-med", "Magnesium", "due-med-taken")
        dontSee(NOTE)
        openApp()
        see("Iron")
    }

    @Test
    fun `on a locked phone a note needs unlocking, and closes when the screen is left`() {
        val ringing = ringFor("-1: Magnesium [$NOTE]")
        isLocked = true
        tap(Regex("Magnesium"))
        compose.waitForIdle()
        check(!exists(NOTE)) { "the note shows on a locked phone" }
        isLocked = false
        see(NOTE)
        ringing.recreate()
        see(NOTE)
        ringing.moveToState(Lifecycle.State.CREATED)
        ringing.moveToState(Lifecycle.State.RESUMED)
        see("Magnesium")
        dontSee(NOTE)
    }

    @Test
    fun `the notification doesn't say what the note is`() {
        ringAsNotification("-1: Magnesium [$NOTE]")
        val said = "${notification().extras}"
        check("Magnesium" in said && "With food" !in said) { said }
    }

    @Test
    fun `Today shows the note of a due med too`() {
        openApp("-1: Iron, Magnesium [$NOTE]")
        tap(Regex("Magnesium"))
        see(NOTE)
        tap(Regex("Magnesium"))
        dontSee(NOTE)
    }

    @Test
    fun `the notification snoozes`() {
        ringFor("-1: Iron")
        val button = notification().actions.single()
        check(button.title == "Snooze 10 minutes")
        button.actionIntent.send()
        see("Snoozed 10 minutes")
    }

    @Test
    fun `without full-screen alarms the notification rings and snoozes`() {
        ringAsNotification("-1: Iron, Zinc")
        check(notification().extras.getString(Notification.EXTRA_TEXT) == "Iron, Zinc")
        check(notification().flags and Notification.FLAG_ONGOING_EVENT != 0)
        notification().actions.single().actionIntent.send()
        openApp()
        see("Snoozed 10 minutes")
    }

    @Test
    fun `without full-screen alarms a tap on the notification opens the ringing screen, where the keys snooze`() {
        ringAsNotification("-1: Iron")
        val ringing = open<Activity>(shadowOf(notification().contentIntent).savedIntent)
        seeScreen("ringing-screen")
        ringing.press(KeyEvent.KEYCODE_VOLUME_DOWN)
        see("Snoozed 10 minutes")
    }

    @Test
    fun `without the ringing screen, turning the screen off doesn't snooze`() {
        ringAsNotification("-1: Iron")
        phone.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        openApp()
        see("Time for your meds")
        see("Snooze 10 minutes")
    }

    @Test
    fun `on a locked phone an answer is recorded once it is unlocked`() {
        isLocked = true
        val ringing = ringFor("-1: Iron, Zinc")
        hold("Take all")
        see("Iron")
        see("Zinc")
        isLocked = false
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
    }

    @Test
    fun `an answer is recorded even if Android says too early that the phone is unlocked`() {
        isLocked = true
        val ringing = ringFor("-1: Iron")
        tap("Taken")
        sayUnlockedTooEarly()
        idleFor(seconds = 1)
        see("Iron")
        isLocked = false
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
    }

    @Test
    fun `an answer is forgotten when unlocking is cancelled`() {
        isLocked = true
        val ringing = ringFor("-1: Iron")
        tap("Taken")
        cancelUnlocking()
        see("Iron")
        seeScreen("ringing-screen")
        ringing.press(KeyEvent.KEYCODE_VOLUME_DOWN)
        see("Snoozed 10 minutes")
    }

    @Test
    fun `the ringing screen waits for the PIN even if the reminder goes quiet`() {
        isLocked = true
        val ringing = ringFor("-1: Iron")
        tap("Taken")
        notification().actions.single().actionIntent.send()
        see("Snoozed 10 minutes")
        // Longer than the screen stays after a snooze.
        idleFor(seconds = 10)
        ringing.onActivity { check(!it.isFinishing) { "the ringing screen closed with an answer waiting" } }
        isLocked = false
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
    }

    @Test
    fun `a screen that is built again while the phone asks for the PIN still records the answer`() {
        isLocked = true
        val ringing = ringFor("-1: Iron")
        tap("Taken")
        compose.waitForIdle()
        ringing.recreate()
        isLocked = false
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
    }

    @Test
    fun `a screen that is built again as the phone is unlocked still records the answer`() {
        isLocked = true
        val ringing = ringFor("-1: Iron")
        tap("Taken")
        compose.waitForIdle()
        unlockUnnoticed()
        ringing.recreate()
        ringing.awaitClosed()
        openApp()
        see("Nothing due")
    }

    private fun vibrates(times: Int) {
        val vibrator = shadowOf(phone.getSystemService(VibratorManager::class.java).defaultVibrator)
        waitForPhone("$times short vibrations") {
            if (times == 1) vibrator.milliseconds == 80L else vibrator.pattern.contentEquals(longArrayOf(0, 80, 80, 80))
        }
    }

    private companion object {
        const val NOTE = "With food.\nNot with milk."
        const val SMALL = "w360dp-h640dp"
        val MANY = listOf("Vitamin D", "Magnesium", "Iron", "Zinc", "Calcium", "Folic acid")
    }
}
