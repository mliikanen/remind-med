package com.mikonoma.remindmed.ui

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.SnoozeIntent
import java.time.Duration

private val HALF_HOUR = Duration.ofMinutes(30)
private val HOUR = Duration.ofHours(1)

/** The least width of a button, which has room for "30 min". */
private const val BUTTON_LETTERS = 4.5f

typealias OnSnooze = (SnoozeIntent) -> Unit

/** The common snoozes with one tap, and a way to the others. [step] is the shortest of them. */
@Composable
fun SnoozeButtons(step: Duration, onSnooze: OnSnooze, modifier: Modifier = Modifier) {
    // Grows with the text, so that the buttons go to more rows instead of breaking their words. The size of the text itself is
    // used, as Android enlarges longer measures less.
    val letter = with(LocalDensity.current) { MaterialTheme.typography.titleMedium.fontSize.toDp() }
    val button = Modifier.sizeIn(minWidth = letter * BUTTON_LETTERS, minHeight = 64.dp)
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(step, HALF_HOUR, HOUR).forEach { length ->
            val description = stringResource(R.string.snooze_for, LocalResources.current.lengthText(length))
            FilledTonalButton(
                onClick = { onSnooze(SnoozeIntent.For(length)) },
                button.weight(1f).testTag("snooze"),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(shortText(length), Modifier.semantics { contentDescription = description }, style = MaterialTheme.typography.titleMedium)
            }
        }
        OutlinedButton(
            onClick = { onSnooze(SnoozeIntent.Choose) },
            button.weight(1f).testTag("snooze-other"),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            val description = stringResource(R.string.snooze_other_description)
            Text(stringResource(R.string.snooze_other), Modifier.semantics { contentDescription = description }, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Any length, in two taps. */
@Composable
fun SnoozeDialog(choice: SnoozeChoice, onSnooze: OnSnooze) = AlertDialog(
    onDismissRequest = { onSnooze(SnoozeIntent.Cancel) },
    modifier = Modifier.screenTag("snooze-dialog"),
    title = { Text(stringResource(R.string.snooze_for, LocalResources.current.lengthText(choice.length))) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val resources = LocalResources.current
            Text(stringResource(R.string.hours), style = MaterialTheme.typography.titleSmall)
            Numbers("snooze-hours", SnoozeChoice.HOURS, choice.hours, { resources.hoursText(it) }) { onSnooze(SnoozeIntent.PickHours(it)) }
            Text(stringResource(R.string.minutes), style = MaterialTheme.typography.titleSmall)
            Numbers("snooze-minutes", SnoozeChoice.MINUTES, choice.minutes, { resources.minutesText(it) }, choice::canHave) {
                onSnooze(SnoozeIntent.PickMinutes(it))
            }
        }
    },
    confirmButton = {
        TextButton(onClick = { onSnooze(SnoozeIntent.Confirm) }, Modifier.testTag("snooze-dialog-confirm")) { Text(stringResource(R.string.snooze)) }
    },
    dismissButton = {
        TextButton(onClick = { onSnooze(SnoozeIntent.Cancel) }, Modifier.testTag("snooze-dialog-cancel")) { Text(stringResource(R.string.cancel)) }
    },
)

@Composable
private fun Numbers(tag: String, numbers: List<Int>, chosen: Int, describe: (Int) -> String, canChoose: (Int) -> Boolean = { true }, onChoose: (Int) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        numbers.forEach { number ->
            FilterChip(
                number == chosen,
                onClick = { onChoose(number) },
                label = { Text("$number", Modifier.semantics { contentDescription = describe(number) }) },
                modifier = Modifier.testTag(tag),
                enabled = canChoose(number),
            )
        }
    }

@Composable
fun shortText(length: Duration): String {
    val hours = length.toHours()
    val minutes = length.toMinutesPart()
    return listOfNotNull(
        if (hours > 0) stringResource(R.string.short_hours, hours) else null,
        if (minutes > 0 || hours == 0L) stringResource(R.string.wait_minutes, minutes) else null,
    ).joinToString(" ")
}

/** Such as "1 hour 30 minutes". */
fun Resources.lengthText(length: Duration): String {
    val hours = length.toHours().toInt()
    val minutes = length.toMinutesPart()
    return listOfNotNull(hoursText(hours).takeIf { hours > 0 }, minutesText(minutes).takeIf { minutes > 0 || hours == 0 }).joinToString(" ")
}

private fun Resources.hoursText(hours: Int) = getQuantityString(R.plurals.hours, hours, hours)

private fun Resources.minutesText(minutes: Int) = getQuantityString(R.plurals.minutes, minutes, minutes)
