package com.mikonoma.remindmed.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.meds.onOneLine
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.Phase
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

typealias OnAnswer = (Set<DoseId>, Answer) -> Unit

/** The unanswered meds, each with its answers. */
@Composable
fun DueMeds(reminder: ReminderView, openNotes: Set<DoseId>, onToggleNote: (DoseId) -> Unit, onAnswer: OnAnswer) {
    val meds = reminder.meds
    val count = reminder.doses.size
    if (meds == null) {
        Text(pluralStringResource(R.plurals.meds_due, count, count), style = MaterialTheme.typography.headlineMedium)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            meds.forEach { med ->
                DueMedCard(
                    med,
                    dueText(med.id.planned, reminder.today),
                    isNoteOpen = med.id in openNotes,
                    onToggleNote = { onToggleNote(med.id) },
                    onAnswer = { onAnswer(setOf(med.id), it) },
                )
            }
        }
    }
}

/** The width of "Skip all", so that both fit on one row of a small phone with the largest text, and the least width of "Take all", which gets the rest. */
private const val SKIP_LETTERS = 5.5f
private const val TAKE_LETTERS = 5f

/** One answer for all the meds that are left, which has to be held. A single med has its own, unless it can't be shown yet. */
@Composable
fun AnswersForAll(reminder: ReminderView, onAnswer: OnAnswer) {
    val doses = reminder.doses
    if (reminder.meds != null && doses.size <= 1) return
    // Grows with the text, as in SnoozeButtons.
    val letter = with(LocalDensity.current) { MaterialTheme.typography.titleMedium.fontSize.toDp() }
    val button = Modifier.heightIn(min = 64.dp)
    val colors = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HoldToActivateButton(
            stringResource(R.string.take_all),
            pluralStringResource(R.plurals.take_all_description, doses.size, doses.size),
            empty = FillColors(colors.primary, colors.onPrimary),
            full = FillColors(colors.primaryContainer, colors.onPrimaryContainer),
            button.widthIn(min = letter * TAKE_LETTERS).weight(1f).testTag("take-all"),
            subject = doses,
        ) { onAnswer(doses, Answer.TAKEN) }
        // Less prominent, so that it isn't hit by mistake.
        HoldToActivateButton(
            stringResource(R.string.skip_all),
            pluralStringResource(R.plurals.skip_all_description, doses.size, doses.size),
            empty = FillColors(Color.Transparent, colors.onSurfaceVariant),
            full = FillColors(colors.secondary, colors.onSecondary),
            button.widthIn(min = letter * SKIP_LETTERS).testTag("skip-all"),
            border = ButtonDefaults.outlinedButtonBorder(),
            subject = doses,
        ) { onAnswer(doses, Answer.SKIPPED) }
    }
}

/** When the reminder was due if the meds can't say so, when it rings again if it is quiet, and what was missed before it. */
@Composable
fun ReminderStatus(reminder: ReminderView, showsSnooze: Boolean = true) {
    val lines = buildList {
        if (reminder.meds == null) reminder.dueAt?.let { add(dueText(it, reminder.today)) }
        when (val phase = reminder.phase) {
            is Phase.Snoozed -> if (showsSnooze) {
                add(stringResource(R.string.snoozed_for, LocalResources.current.lengthText(phase.length)))
                add(stringResource(R.string.rings_again_at, timeText(phase.until)))
            }

            is Phase.Paused -> add(stringResource(R.string.rings_again_at, timeText(phase.until)))

            Phase.Held -> add(stringResource(R.string.waits_for_call))

            is Phase.Ringing, Phase.Idle -> Unit
        }
        val missed = reminder.missedReminders
        if (missed > 0) add(pluralStringResource(R.plurals.reminders_missed, missed, missed))
        waitingText(reminder)?.let { add(it) }
    }
    // An empty column would still get its space.
    if (lines.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        lines.forEach { Text(it, style = MaterialTheme.typography.titleMedium) }
    }
}

/** Such as "Due 08:00", or "Due yesterday at 22:00". */
@Composable
private fun dueText(due: LocalDateTime, today: LocalDate): String {
    val words = rememberWords(today)
    return stringResource(R.string.due_at, if (due.toLocalDate() == today) words.time(due.toLocalTime()) else words.moment(due))
}

/** Which meds wait for one taken on its own, and until when if that is known. */
@Composable
fun waitingText(reminder: ReminderView): String? {
    val (doses, until) = reminder.waiting
    val count = doses.size
    return when {
        count == 0 -> null
        until == null -> pluralStringResource(R.plurals.waiting_for_answer, count, count)
        else -> pluralStringResource(R.plurals.waiting_until, count, count, timeText(until))
    }
}

@Composable
fun LargeButton(text: String, tag: String, onClick: () -> Unit) {
    Button(onClick, Modifier.testTag(tag).fillMaxWidth().heightIn(min = 64.dp)) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

/** In the user's 12 or 24 hour format. */
@Composable
fun timeText(time: Instant): String = DateFormat.getTimeFormat(LocalContext.current).format(Date.from(time)).onOneLine()

@Composable
fun timeText(time: LocalDateTime): String = timeText(time.atZone(ZoneId.systemDefault()).toInstant())
