package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.Problem
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.ReminderView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    reminder: ReminderView,
    problems: List<Problem>,
    onFix: (Problem) -> Unit,
    onAnswer: OnAnswer,
    onSnooze: () -> Unit,
    onRingInOneMinute: () -> Unit,
) {
    Scaffold(topBar = { LargeTopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { insets ->
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(insets).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            problems.forEach { ProblemCard(it, onFix = { onFix(it) }) }
            if (reminder.doses.isEmpty()) {
                Text(stringResource(R.string.nothing_due), style = MaterialTheme.typography.headlineMedium)
                Text(
                    reminder.nextPlanned?.let { stringResource(R.string.next_reminder, timeText(it)) } ?: stringResource(R.string.no_reminders),
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                Text(stringResource(R.string.reminder_due), style = MaterialTheme.typography.headlineMedium)
                ReminderStatus(reminder)
                DueMeds(reminder, onAnswer)
                if (reminder.isRinging) SnoozeButton(reminder, onSnooze)
            }
            OutlinedButton(onRingInOneMinute, Modifier.fillMaxWidth()) { Text(stringResource(R.string.ring_in_one_minute)) }
        }
    }
}

@Composable
private fun ProblemCard(problem: Problem, onFix: () -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    Card(Modifier.fillMaxWidth(), colors = colors) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 4.dp)) {
            Text(stringResource(problem.text), style = MaterialTheme.typography.bodyLarge)
            TextButton(onFix, Modifier.align(Alignment.End)) { Text(stringResource(R.string.fix)) }
        }
    }
}

/** Why notifications are needed, shown before Android asks for them. */
@Composable
fun NotificationsNeededDialog(onContinue: () -> Unit) = AlertDialog(
    onDismissRequest = onContinue,
    title = { Text(stringResource(R.string.notifications_needed_title)) },
    text = { Text(stringResource(R.string.notifications_needed_text)) },
    confirmButton = { TextButton(onContinue) { Text(stringResource(R.string.continue_button)) } },
)
