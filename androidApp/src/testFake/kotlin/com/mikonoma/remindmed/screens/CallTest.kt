package com.mikonoma.remindmed.screens

import android.app.Activity
import android.app.Notification
import android.media.AudioManager.MODE_IN_CALL
import android.media.AudioManager.MODE_IN_COMMUNICATION
import android.media.AudioManager.MODE_NORMAL
import android.media.AudioManager.MODE_RINGTONE
import android.view.KeyEvent
import androidx.test.core.app.ActivityScenario
import org.junit.Test
import org.robolectric.Shadows.shadowOf

/** Reminders during a call, as Android tells the app about one. */
class CallTest : ScreenTest() {
    private fun dueDuring(mode: Int) {
        openApp("-1: Iron").close()
        callMode(mode)
        soundAlarm()
    }

    private fun openReminder(): ActivityScenario<Activity> = open(shadowOf(notification().contentIntent).savedIntent)

    private fun rings() = waitForPhone("the alarm") { isAlarmOn && notification().fullScreenIntent != null }

    private fun isQuiet() {
        idleFor(seconds = 5)
        check(!isAlarmOn) { "the alarm is on" }
        waitForPhone("a notification that doesn't open the ringing screen") {
            notification().run { fullScreenIntent == null && extras.getString(Notification.EXTRA_SUB_TEXT) == WAITS }
        }
    }

    @Test
    fun `due during a phone call it is quiet, and rings after it`() {
        dueDuring(MODE_IN_CALL)
        isQuiet()
        callMode(MODE_NORMAL)
        idleFor(seconds = 2)
        check(!isAlarmOn) { "it rings at once" }
        idleFor(seconds = 2)
        rings()
    }

    @Test
    fun `due during an app's call it is quiet`() {
        dueDuring(MODE_IN_COMMUNICATION)
        isQuiet()
    }

    @Test
    fun `an incoming call doesn't hold it, and answering that call silences it`() {
        dueDuring(MODE_RINGTONE)
        rings()
        callMode(MODE_IN_CALL)
        isQuiet()
        callMode(MODE_NORMAL)
        idleFor(seconds = 4)
        rings()
    }

    @Test
    fun `a call that follows at once keeps it quiet`() {
        dueDuring(MODE_IN_CALL)
        callMode(MODE_NORMAL)
        idleFor(seconds = 1)
        callMode(MODE_IN_COMMUNICATION)
        isQuiet()
    }

    @Test
    fun `its screen says that it waits, and leaves the volume buttons to the call`() {
        dueDuring(MODE_IN_CALL)
        val ringing = openReminder()
        see(WAITS)
        dontSee(Regex("The volume and power buttons.*"))
        ringing.onActivity { it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP)) }
        idleFor(seconds = 1)
        see(WAITS)
        tap("Snooze 10 minutes")
        see("Rings again at 12:10")
    }

    @Test
    fun `answered in the app during the call, nothing rings after it`() {
        dueDuring(MODE_IN_CALL)
        openApp()
        see(WAITS)
        tap("Taken")
        see("Nothing due")
        callMode(MODE_NORMAL)
        idleFor(seconds = 5)
        check(!isAlarmOn) { "the alarm is on" }
    }

    private companion object {
        const val WAITS = "Waits for your call to end"
    }
}
