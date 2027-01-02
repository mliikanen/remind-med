package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.ringing.RingingIntent
import com.mikonoma.remindmed.ringing.RingingState

/** How tests tell that this screen is open (docs/test-strategy.md). */
const val RINGING_SCREEN = "ringing-screen"

private val PANEL_CORNER = 16.dp

@Composable
fun RingingScreen(state: RingingState, onIntent: (RingingIntent) -> Unit) {
    val reminder = state.reminder
    val onAnswer: OnAnswer = { doses, answer -> onIntent(RingingIntent.AnswerDoses(doses, answer)) }
    val onSnooze: OnSnooze = { onIntent(RingingIntent.Snooze(it)) }
    state.choosing?.let { SnoozeDialog(it, onSnooze) }
    Scaffold(
        Modifier.semantics { testTagsAsResourceId = true }.testTag(RINGING_SCREEN),
        bottomBar = { Panel(reminder, onAnswer, onSnooze) },
    ) { insets ->
        Column(
            // The meds go on only behind the corners of the panel, so that whatever is scrolled into view can also be tapped.
            Modifier
                .padding(bottom = insets.calculateBottomPadding() - PANEL_CORNER)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + PANEL_CORNER),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.reminder_due), style = MaterialTheme.typography.displayMedium)
            ReminderStatus(reminder, showsSnooze = false)
            DueMeds(reminder, state.openNotes, onToggleNote = { onIntent(RingingIntent.ToggleNote(it)) }, onAnswer)
        }
    }
}

/** What stays in view however many meds there are. It grows upwards, so that a snooze doesn't move the buttons. */
@Composable
private fun Panel(reminder: ReminderView, onAnswer: OnAnswer, onSnooze: OnSnooze) = Surface(
    Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(topStart = PANEL_CORNER, topEnd = PANEL_CORNER),
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column(
        Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        (reminder.phase as? Phase.Snoozed)?.let { SnoozeBar(it) }
        AnswersForAll(reminder, onAnswer)
        // Further from "Take all" than the rest, as they do something else.
        SnoozeButtons(reminder.snoozeStep, onSnooze, Modifier.padding(top = 8.dp))
    }
}
