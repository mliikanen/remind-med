package com.mikonoma.remindmed.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikonoma.remindmed.Problem
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.meds.DoseItem
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.today.Day
import com.mikonoma.remindmed.today.TodayEffect
import com.mikonoma.remindmed.today.TodayIntent
import com.mikonoma.remindmed.today.TodayProcessor
import com.mikonoma.remindmed.today.TodayState
import org.fuusio.kide.navigation.CollectSideEffects
import java.time.LocalDateTime

@Composable
fun TodayScreen(processor: TodayProcessor, onAddMed: () -> Unit, onShowAccount: () -> Unit, navigationBar: @Composable () -> Unit) {
    val state by processor.states.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { processor.dispatch(TodayIntent.CheckPhone) }
    CollectSideEffects(processor) { effect ->
        when (effect) {
            TodayEffect.AskForNotifications -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            is TodayEffect.ShowSettings -> context.startActivity(effect.problem.settings(context))
            TodayEffect.ShowMedForm -> onAddMed()
            TodayEffect.ShowAccount -> onShowAccount()
        }
    }
    // Also after coming back from the phone's settings.
    LifecycleResumeEffect(processor) {
        processor.dispatch(TodayIntent.CheckPhone)
        onPauseOrDispose { }
    }
    TodayContent(state, processor::dispatch, navigationBar)
    if (state.isExplainingNotifications) NotificationsNeededDialog(onContinue = { processor.dispatch(TodayIntent.AllowNotifications) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodayContent(state: TodayState, onIntent: (TodayIntent) -> Unit, navigationBar: @Composable () -> Unit) {
    val (reminder, day) = state
    state.choosing?.let { choice -> SnoozeDialog(choice, onSnooze = { onIntent(TodayIntent.Snooze(it)) }) }
    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.today)) },
                actions = { AccountButton(state.account, onClick = { onIntent(TodayIntent.OpenAccount) }) },
            )
        },
        bottomBar = navigationBar,
    ) { insets ->
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(insets).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.problems.forEach { ProblemCard(it, onFix = { onIntent(TodayIntent.Fix(it)) }) }
            if (state.needsUpdate) UpdateCard()
            if (reminder.doses.isNotEmpty()) {
                Text(stringResource(R.string.reminder_due), style = MaterialTheme.typography.headlineMedium)
                ReminderStatus(reminder)
                DueMeds(reminder, onAnswer = { doses, answer -> onIntent(TodayIntent.AnswerDoses(doses, answer)) })
                if (reminder.canSnooze) SnoozeButtons(reminder.snoozeStep, onSnooze = { onIntent(TodayIntent.Snooze(it)) })
            } else if (day != null) {
                if (day.hasMeds) {
                    NothingDue(reminder, day)
                } else {
                    NoMeds(onAddMed = { onIntent(TodayIntent.AddMed) })
                    if (state.isSignInOffered) SignInOffer(onSignIn = { onIntent(TodayIntent.OpenAccount) })
                }
            }
            day?.groups?.forEach { Doses(it.rings, it.doses) }
        }
    }
}

@Composable
private fun NothingDue(reminder: ReminderView, day: Day) {
    val words = rememberWords(day.date)
    Text(stringResource(R.string.nothing_due), style = MaterialTheme.typography.headlineMedium)
    waitingText(reminder)?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    if (!day.hasMore) Text(stringResource(R.string.nothing_more_today), style = MaterialTheme.typography.bodyLarge)
    Text(
        day.next?.let { stringResource(R.string.next_reminder, words.moment(it)) } ?: stringResource(R.string.no_reminders),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
fun NoMeds(onAddMed: () -> Unit) {
    Text(stringResource(R.string.no_meds), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.no_meds_text), style = MaterialTheme.typography.bodyLarge)
    LargeButton(stringResource(R.string.add_med), onAddMed)
}

@Composable
private fun SignInOffer(onSignIn: () -> Unit) {
    Text(stringResource(R.string.sign_in_offer), style = MaterialTheme.typography.bodyLarge)
    TextButton(onSignIn) { Text(stringResource(R.string.sign_in)) }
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
    val color = with(MaterialTheme.colorScheme) { if (problem.canMissReminder) errorContainer else secondaryContainer }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(color)) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 4.dp)) {
            Text(stringResource(problem.text), style = MaterialTheme.typography.bodyLarge)
            // The theme's own button color can't be read on every card.
            val buttonColors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current)
            TextButton(onFix, Modifier.align(Alignment.End), colors = buttonColors) { Text(stringResource(R.string.fix)) }
        }
    }
}

@Composable
private fun UpdateCard() = Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.secondaryContainer)) {
    Text(stringResource(R.string.needs_update), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
}

/** Why notifications are needed, shown before Android asks for them. */
@Composable
fun NotificationsNeededDialog(onContinue: () -> Unit) = AlertDialog(
    onDismissRequest = onContinue,
    title = { Text(stringResource(R.string.notifications_needed_title)) },
    text = { Text(stringResource(R.string.notifications_needed_text)) },
    confirmButton = { TextButton(onContinue) { Text(stringResource(R.string.continue_button)) } },
)
