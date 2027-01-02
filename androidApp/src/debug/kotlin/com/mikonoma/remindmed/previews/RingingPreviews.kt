package com.mikonoma.remindmed.previews

import androidx.compose.runtime.Composable
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.RingingScreen
import java.time.Instant
import java.time.ZoneId

@ScreenshotTest
@LightAndDark
@Composable
fun Ringing() = Ringing(ringing)

@ScreenshotTest
@LightAndDark
@Composable
fun RingingBeforeUnlock() = Ringing(ringing.copy(meds = null, missedReminders = 2))

@ScreenshotTest
@LightAndDark
@Composable
fun RingingSnoozed() {
    // The same local time in every time zone.
    val until = monday.atTime(evening).plusMinutes(20).atZone(ZoneId.systemDefault()).toInstant()
    Ringing(ringing.copy(phase = Phase.Snoozed(until, 2, Instant.EPOCH)))
}

@Composable
private fun Ringing(reminder: ReminderView) = RemindMedTheme { RingingScreen(reminder, { _, _ -> }, {}) }
