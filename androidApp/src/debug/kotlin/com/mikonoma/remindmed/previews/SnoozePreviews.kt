package com.mikonoma.remindmed.previews

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.SnoozeBar
import com.mikonoma.remindmed.ui.SnoozeDialog
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Halfway to settling. The screen's own pictures show it settled. */
@ScreenshotTest
@LightAndDark
@Composable
fun SnoozeBarHalfway() = RemindMedTheme { Surface { SnoozeBar(snoozed(225)) { 0.5f } } }

@ScreenshotTest
@LightAndDark
@Composable
fun SnoozeSelector() = RemindMedTheme { SnoozeDialog(SnoozeChoice(hours = 1, minutes = 30)) {} }

/** The same local time in every time zone. */
internal fun snoozed(minutes: Long): Phase.Snoozed {
    val until = monday.atTime(evening).plusMinutes(minutes).atZone(ZoneId.systemDefault()).toInstant()
    return Phase.Snoozed(until, Duration.ofMinutes(minutes), Instant.EPOCH, ringing.doses)
}
