package com.mikonoma.remindmed.screens

import android.Manifest
import android.app.NotificationManager
import android.media.AudioManager
import android.media.AudioManager.STREAM_ALARM
import org.junit.Test
import org.robolectric.Shadows.shadowOf

class TodayScreenTest : ScreenTest() {
    @Test
    fun `the first time there are no meds`() {
        openApp()
        see("Today")
        see("No meds yet")
        dontSee(Regex(".*(not allowed|are off|at its lowest).*"))
    }

    @Test
    fun `the day's doses show what became of them`() {
        openApp(reminders = "-1: Iron, Salt; 900: Zinc")
        see("Time for your meds")
        tapIn("due-med", "Iron", "due-med-taken")
        tap("Skip")
        see("Nothing due")
        see("Next reminder: today at 12:15")
        see("Taken")
        see("Skipped")
        see("Upcoming")
    }

    @Test
    fun `meds close in time are due together`() {
        openApp(reminders = "-1: Vitamin D; 20: Iron", "groupSeconds" to 30)
        see("Vitamin D")
        see("Iron")
        hold("Take all")
        see("Nothing due")
        see("Nothing more today.")
    }

    @Test
    fun `the meds that are left are skipped in one go`() {
        openApp(reminders = "-1: Vitamin D, Iron, Zinc")
        tapIn("due-med", "Iron", "due-med-taken")
        // Now in the list of the day, and no longer in what is held.
        see("11:59")
        hold("Skip all")
        see("Nothing due")
        see("Taken")
        see("Skipped")
    }

    @Test
    fun `others wait for a med taken on its own, and the alarm is set to when the wait is over`() {
        openApp(reminders = "-2: Thyroxine/1200; -1: Iron, Zinc")
        see("2 more meds wait until you have taken this one")
        dontSee("Take all")
        tap("Taken")
        see("2 meds are waiting until 12:20")
        see("Nothing due")
        seeAlarmAt("12:20")
    }

    @Test
    fun `why notifications are needed is explained before Android asks`() {
        shadowOf(phone).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        openApp()
        see("Allow reminders")
        tap("Continue")
        dontSee("Allow reminders")
        see("No meds yet")
    }

    @Test
    fun `full-screen alarms that aren't allowed show a warning that leads to the setting`() {
        NotificationsOfPhone.canUseFullScreen = false
        openApp()
        tapIn("problem", FULL_SCREEN, "problem-fix")
        openedOutside()
    }

    @Test
    fun `notifications that are off show a warning that leads to the setting`() {
        shadowOf(phone.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        openApp()
        see("Notifications are off, so you may not see reminders.")
        tapIn("problem", "Notifications are off, so you may not see reminders.", "problem-fix")
        openedOutside()
    }

    @Test
    fun `what can make the user miss a reminder comes first, and looks more serious`() {
        NotificationsOfPhone.canUseFullScreen = false
        shadowOf(phone.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        phone.getSystemService(AudioManager::class.java).run { setStreamVolume(STREAM_ALARM, getStreamMinVolume(STREAM_ALARM), 0) }
        openApp()
        seeInOrder(Regex("Notifications are off.*"), Regex("The alarm volume is at its lowest.*"), Regex("Full-screen alarms are not allowed.*"))
        val (notifications, volume, fullScreen) = List(3) { colorBehind("Fix", it) }
        check(notifications == volume) { "$notifications and $volume differ" }
        check(notifications != fullScreen) { "both are $fullScreen" }
    }

    private companion object {
        const val FULL_SCREEN = "Full-screen alarms are not allowed. Reminders still ring, but the screen stays dark, and the volume and power buttons " +
            "don't snooze until you tap the notification."
    }
}
