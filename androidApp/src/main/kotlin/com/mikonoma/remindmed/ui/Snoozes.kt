package com.mikonoma.remindmed.ui

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalResources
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
private const val MINUTES_IN_HOUR = 60

typealias OnSnooze = (SnoozeIntent) -> Unit

/** The common snoozes with one tap, and a way to the others. [step] is the shortest of them. */
@Composable
fun SnoozeButtons(step: Duration, onSnooze: OnSnooze) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.snooze), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(step, HALF_HOUR, HOUR).forEach { length ->
            val description = stringResource(R.string.snooze_for, LocalResources.current.lengthText(length))
            FilledTonalButton(
                onClick = { onSnooze(SnoozeIntent.For(length)) },
                Modifier.weight(1f).heightIn(min = 64.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(shortText(length), Modifier.semantics { contentDescription = description }, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    OutlinedButton(onClick = { onSnooze(SnoozeIntent.Choose) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.snooze_other)) }
}

/** Any length, in two taps. */
@Composable
fun SnoozeDialog(choice: SnoozeChoice, onSnooze: OnSnooze) = AlertDialog(
    onDismissRequest = { onSnooze(SnoozeIntent.Cancel) },
    title = { Text(stringResource(R.string.snooze_for, LocalResources.current.lengthText(choice.length))) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val resources = LocalResources.current
            Text(stringResource(R.string.hours), style = MaterialTheme.typography.titleSmall)
            Numbers(SnoozeChoice.HOURS, choice.hours, { resources.hoursText(it) }) { onSnooze(SnoozeIntent.Pick(choice.withHours(it))) }
            Text(stringResource(R.string.minutes), style = MaterialTheme.typography.titleSmall)
            Numbers(SnoozeChoice.MINUTES, choice.minutes, { resources.minutesText(it) }, choice::canHave) {
                onSnooze(SnoozeIntent.Pick(choice.copy(minutes = it)))
            }
        }
    },
    confirmButton = { TextButton(onClick = { onSnooze(SnoozeIntent.Confirm) }) { Text(stringResource(R.string.snooze)) } },
    dismissButton = { TextButton(onClick = { onSnooze(SnoozeIntent.Cancel) }) { Text(stringResource(R.string.cancel)) } },
)

@Composable
private fun Numbers(numbers: List<Int>, chosen: Int, describe: (Int) -> String, canChoose: (Int) -> Boolean = { true }, onChoose: (Int) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        numbers.forEach { number ->
            FilterChip(
                number == chosen,
                onClick = { onChoose(number) },
                label = { Text("$number", Modifier.semantics { contentDescription = describe(number) }) },
                enabled = canChoose(number),
            )
        }
    }

@Composable
private fun shortText(length: Duration): String {
    val minutes = length.toMinutes()
    val isHours = minutes > 0 && minutes % MINUTES_IN_HOUR == 0L
    return if (isHours) stringResource(R.string.short_hours, length.toHours()) else stringResource(R.string.wait_minutes, minutes)
}

/** Such as "1 hour 30 minutes". */
fun Resources.lengthText(length: Duration): String {
    val hours = length.toHours().toInt()
    val minutes = length.toMinutesPart()
    return listOfNotNull(hoursText(hours).takeIf { hours > 0 }, minutesText(minutes).takeIf { minutes > 0 || hours == 0 }).joinToString(" ")
}

private fun Resources.hoursText(hours: Int) = getQuantityString(R.plurals.hours, hours, hours)

private fun Resources.minutesText(minutes: Int) = getQuantityString(R.plurals.minutes, minutes, minutes)
