package com.mikonoma.remindmed.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.RingingScreen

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

/** The meds scroll under the panel. */
@ScreenshotTest
@LightAndDark
@Composable
fun RingingForMany() = Ringing(ringingForMany)

@ScreenshotTest
@LightAndDark
@Composable
fun RingingForManySnoozed() = Ringing(ringingForMany.copy(phase = snoozed(20)))

@ScreenshotTest
@Preview(fontScale = 2f)
@Composable
fun RingingWithLargeText() = Ringing(ringingForMany)

/** The least room that the meds get. */
@ScreenshotTest
@Preview(widthDp = 360, heightDp = 640, fontScale = 2f)
@Composable
fun RingingOnSmallPhone() = Ringing(ringingForMany.copy(phase = snoozed(20)))

/** After a night with the phone off. */
@ScreenshotTest
@LightAndDark
@Composable
fun RingingSinceYesterday() {
    val times = listOf(monday.minusDays(1).atTime(evening), monday.atTime(morning))
    val meds = ringing.meds.orEmpty().zip(times) { med, time -> med.copy(id = med.id.copy(planned = time)) }
    Ringing(ringing.copy(doses = meds.mapTo(mutableSetOf()) { it.id }, meds = meds, missedReminders = 1))
}

@Composable
private fun Ringing(reminder: ReminderView, choosing: SnoozeChoice? = null) = RemindMedTheme { RingingScreen(reminder, choosing, { _, _ -> }, {}) }
