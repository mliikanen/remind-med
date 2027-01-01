package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.DueMed
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Waiting
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

@Composable
fun RingingScreen(reminder: ReminderView, onAnswer: OnAnswer, onSnooze: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            // The meds scroll, so that snooze stays in reach however many there are.
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text(stringResource(R.string.reminder_due), style = MaterialTheme.typography.displayMedium)
                ReminderStatus(reminder)
                DueMeds(reminder, onAnswer)
            }
            SnoozeButton(reminder, onSnooze)
            Text(
                stringResource(R.string.snooze_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val previewTime = LocalDateTime.of(2027, 1, 11, 20, 0)
private val previewMeds = listOf("Vitamin D", "Magnesium").map { DueMed(DoseId(MedId(it), previewTime), it, "1 tablet") }
private val previewReminder = ReminderView(
    doses = previewMeds.mapTo(mutableSetOf()) { it.id },
    meds = previewMeds,
    dueAt = previewTime,
    phase = Phase.Ringing(Instant.EPOCH),
    missedReminders = 2,
    next = null,
    waiting = Waiting(),
    snoozeStep = Duration.ofMinutes(10),
)

@Preview
@Composable
private fun RingingPreview() = RemindMedTheme { RingingScreen(previewReminder, { _, _ -> }, {}) }

@Preview
@Composable
private fun RingingBeforeUnlockPreview() = RemindMedTheme { RingingScreen(previewReminder.copy(meds = null), { _, _ -> }, {}) }

@Preview
@Composable
private fun SnoozedPreview() = RemindMedTheme {
    RingingScreen(previewReminder.copy(phase = Phase.Snoozed(Instant.EPOCH, 2, Instant.EPOCH), missedReminders = 0), { _, _ -> }, {})
}
