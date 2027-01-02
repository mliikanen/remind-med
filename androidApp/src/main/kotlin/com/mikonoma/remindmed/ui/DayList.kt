package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.HistoryMonth
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.history.HistoryEntry
import com.mikonoma.remindmed.history.MedTimes
import com.mikonoma.remindmed.history.Outcome
import com.mikonoma.remindmed.history.entries
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.meds.Words

/** The two ways to look at a month. */
@Composable
fun CalendarOrList(isList: Boolean, onShow: (isList: Boolean) -> Unit) = SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
    val choices = listOf(R.string.history_calendar to false, R.string.history_list to true)
    choices.forEachIndexed { index, (label, choice) ->
        SegmentedButton(isList == choice, onClick = { onShow(choice) }, SegmentedButtonDefaults.itemShape(index, choices.size)) {
            Text(stringResource(label))
        }
    }
}

/** The days of a month to read from top to bottom. */
@Composable
fun DayList(shown: HistoryMonth) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val entries = shown.entries()
    val words = rememberWords(shown.today)
    if (entries.isEmpty()) Text(stringResource(R.string.no_doses_recorded), style = MaterialTheme.typography.bodyLarge)
    entries.forEach { entry ->
        when (entry) {
            is HistoryEntry.Day -> DayCard(entry, isToday = entry.date == shown.today, words)

            is HistoryEntry.Gap -> Text(
                stringResource(R.string.no_doses_on, datesText(entry.first, entry.last)),
                Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DayCard(day: HistoryEntry.Day, isToday: Boolean, words: Words) = Card(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val date = dateWithWeekday(day.date)
        Column {
            Text(
                if (isToday) stringResource(R.string.date_and_note, date, stringResource(R.string.today)) else date,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                day.taken.run { pluralStringResource(R.plurals.taken_of, all, count, all) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        day.outcomes.forEach { OutcomeLine(it, words) }
    }
}

/** Such as "Missed  Magnesium 8:00 PM". */
@Composable
private fun OutcomeLine(outcome: Outcome, words: Words) {
    val color = when (outcome.state) {
        DoseState.MISSED -> MaterialTheme.colorScheme.error
        DoseState.TAKEN -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(outcome.state.icon), contentDescription = null, tint = color)
        val label = stringResource(outcome.state.label)
        val meds = outcome.meds.map { medText(it, words) }.joinToString()
        val text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(label) }
            append("  ")
            append(meds)
        }
        Text(text, color = color, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A time stays on one line: "8:00 PM" isn't broken before "PM". */
@Composable
private fun medText(med: MedTimes, words: Words) =
    stringResource(R.string.med_at_times, med.name, listText(med.times.map { words.time(it).replace(' ', NO_BREAK_SPACE) }))

private const val NO_BREAK_SPACE = '\u00A0'
