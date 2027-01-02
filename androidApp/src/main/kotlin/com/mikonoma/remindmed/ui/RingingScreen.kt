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
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.reminder.Phase

@Composable
fun RingingScreen(reminder: ReminderView, choosing: SnoozeChoice?, onAnswer: OnAnswer, onSnooze: OnSnooze) {
    if (choosing != null) SnoozeDialog(choosing, onSnooze)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            val snooze = reminder.phase as? Phase.Snoozed
            if (snooze != null) SnoozePanel(snooze)
            // The meds scroll, so that snooze stays in reach however many there are.
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                if (snooze == null) Text(stringResource(R.string.reminder_due), style = MaterialTheme.typography.displayMedium)
                ReminderStatus(reminder, showsSnooze = false)
                DueMeds(reminder, onAnswer)
            }
            SnoozeButtons(reminder.snoozeStep, onSnooze)
            // During a call the buttons are the call's.
            if (reminder.phase != Phase.Held) {
                Text(
                    stringResource(R.string.snooze_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
