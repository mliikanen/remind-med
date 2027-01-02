package com.mikonoma.remindmed.previews

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.ringing.RingingState
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.RingingScreen
import com.mikonoma.remindmed.ui.SnoozeBar
import com.mikonoma.remindmed.ui.SnoozeDialog
import java.time.Duration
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
fun RingingSnoozed() = Ringing(ringing.copy(phase = snoozed(20)))

@ScreenshotTest
@LightAndDark
@Composable
fun RingingHeldByCall() = Ringing(ringing.copy(phase = Phase.Held))

@ScreenshotTest
@Preview(fontScale = 2f)
@Composable
fun RingingWithLargeText() = Ringing(ringingForMany)

/** After a night with the phone off. */
@ScreenshotTest
@LightAndDark
@Composable
fun RingingSinceYesterday() {
    val times = listOf(monday.minusDays(1).atTime(evening), monday.atTime(morning))
    val meds = ringing.meds.orEmpty().zip(times) { med, time -> med.copy(id = med.id.copy(planned = time)) }
    Ringing(ringing.copy(doses = meds.mapTo(mutableSetOf()) { it.id }, meds = meds, missedReminders = 1))
}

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

@Composable
internal fun Ringing(reminder: ReminderView, choosing: SnoozeChoice? = null, openNotes: Set<DoseId> = emptySet()) = RemindMedTheme {
    RingingScreen(RingingState(reminder.phase, reminder, choosing = choosing, openNotes = openNotes), onIntent = {})
}
