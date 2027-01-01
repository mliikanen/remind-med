package com.mikonoma.remindmed.screens

import android.Manifest
import android.app.NotificationManager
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
        tap("Taken", under = "Iron")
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
        tap("Take all")
        see("Nothing due")
        see("Nothing more today.")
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
        tap("Fix", under = "Full-screen alarms are not allowed, so reminders can't show over the lock screen.")
        openedOutside()
    }

    @Test
    fun `notifications that are off show a warning that leads to the setting`() {
        shadowOf(phone.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        openApp()
        see("Notifications are off, so you may not see reminders.")
        tap("Fix", under = "Notifications are off, so you may not see reminders.")
        openedOutside()
    }
}
