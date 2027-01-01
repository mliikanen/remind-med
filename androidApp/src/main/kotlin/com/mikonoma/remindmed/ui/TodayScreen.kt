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
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.Problem
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.meds.DoseItem
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.meds.Overview
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    reminder: ReminderView,
    overview: Overview?,
    problems: List<Problem>,
    onFix: (Problem) -> Unit,
    onAnswer: OnAnswer,
    onSnooze: () -> Unit,
    onAddMed: () -> Unit,
    navigationBar: @Composable () -> Unit,
) {
    Scaffold(topBar = { LargeTopAppBar(title = { Text(stringResource(R.string.today)) }) }, bottomBar = navigationBar) { insets ->
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(insets).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            problems.forEach { ProblemCard(it, onFix = { onFix(it) }) }
            if (reminder.doses.isNotEmpty()) {
                Text(stringResource(R.string.reminder_due), style = MaterialTheme.typography.headlineMedium)
                ReminderStatus(reminder)
                DueMeds(reminder, onAnswer)
                if (reminder.isRinging) SnoozeButton(reminder, onSnooze)
            } else if (overview != null) {
                if (overview.meds.isEmpty()) NoMeds(onAddMed) else NothingDue(reminder, overview)
            }
            // The active reminder above has the doses that are due.
            overview?.today?.forEach { group ->
                val doses = group.doses.filter { it.state != DoseState.DUE }
                if (doses.isNotEmpty()) Doses(group.rings, doses)
            }
        }
    }
}

@Composable
private fun NothingDue(reminder: ReminderView, overview: Overview) {
    val words = rememberWords()
    Text(stringResource(R.string.nothing_due), style = MaterialTheme.typography.headlineMedium)
    waitingText(reminder)?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    val isDone = overview.today.none { group -> group.doses.any { it.state == DoseState.UPCOMING || it.state == DoseState.WAITING } }
    if (isDone) Text(stringResource(R.string.nothing_more_today), style = MaterialTheme.typography.bodyLarge)
    Text(
        overview.next?.let { stringResource(R.string.next_reminder, words.moment(it)) } ?: stringResource(R.string.no_reminders),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
fun NoMeds(onAddMed: () -> Unit) {
    Text(stringResource(R.string.no_meds), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.no_meds_text), style = MaterialTheme.typography.bodyLarge)
    LargeButton(stringResource(R.string.add_med), onAddMed)
}

/** Doses of the day that ring together. */
@Composable
private fun Doses(rings: LocalDateTime, doses: List<DoseItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(timeText(rings), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Card(Modifier.fillMaxWidth()) {
            doses.forEach { dose ->
                ListItem(
                    supportingContent = { if (dose.amount.isNotEmpty()) Text(dose.amount) },
                    leadingContent = { Icon(painterResource(dose.state.icon), contentDescription = null) },
                    trailingContent = { Text(stringResource(dose.state.label)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                ) { Text(dose.name) }
            }
        }
    }
}

private val DoseState.label get() = when (this) {
    DoseState.UPCOMING -> R.string.state_upcoming
    DoseState.DUE -> R.string.state_due
    DoseState.WAITING -> R.string.state_waiting
    DoseState.TAKEN -> R.string.state_taken
    DoseState.SKIPPED -> R.string.state_skipped
    DoseState.MISSED -> R.string.state_missed
}

private val DoseState.icon get() = when (this) {
    DoseState.TAKEN -> R.drawable.ic_check
    DoseState.SKIPPED, DoseState.MISSED -> R.drawable.ic_close
    DoseState.UPCOMING, DoseState.DUE, DoseState.WAITING -> R.drawable.ic_clock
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
