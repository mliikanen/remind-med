package com.mikonoma.remindmed.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.meds.DaysKind
import com.mikonoma.remindmed.meds.DraftProblem
import com.mikonoma.remindmed.meds.Highlights.Field
import com.mikonoma.remindmed.meds.MedDraft
import com.mikonoma.remindmed.meds.MedFormState
import com.mikonoma.remindmed.meds.Words
import java.time.DayOfWeek
import java.time.LocalDate

/** A part of the form with its title, and what is wrong with it. */
@Composable
fun FormSection(@StringRes title: Int, @StringRes problem: Int?, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        content()
        if (problem != null) Text(stringResource(problem), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun DaysSection(draft: MedDraft, state: MedFormState, words: Words, onChange: (MedDraft) -> Unit) {
    val problem = when {
        DraftProblem.NO_WEEKDAY in state.problems -> R.string.problem_no_weekday
        DraftProblem.BAD_INTERVAL in state.problems -> R.string.problem_interval
        DraftProblem.BAD_CYCLE in state.problems -> R.string.problem_cycle
        else -> null
    }
    FormSection(R.string.days, problem) {
        val isHighlighted = Field.DAYS in state.highlights.fields
        DaysKind.entries.forEach { kind ->
            val isChosen = draft.kind == kind
            Choice(stringResource(kind.label), isChosen, isHighlighted && isChosen) { onChange(draft.copy(kind = kind)) }
        }
        if (draft.kind != DaysKind.EVERY_DAY) Highlight(isHighlighted) { WhichDays(draft, isHighlighted, words, onChange) }
    }
}

/** What else there is to know about days of the chosen kind. */
@Composable
private fun WhichDays(draft: MedDraft, isHighlighted: Boolean, words: Words, onChange: (MedDraft) -> Unit) {
    when (draft.kind) {
        DaysKind.EVERY_DAY -> Unit

        DaysKind.WEEKDAYS -> Weekdays(draft.weekdays, isHighlighted, words) { onChange(draft.copy(weekdays = it)) }

        DaysKind.INTERVAL -> NumberField(R.string.interval_label, draft.interval, Modifier.fillMaxWidth().filledInState(isHighlighted)) {
            onChange(draft.copy(interval = it))
        }

        DaysKind.CYCLE -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(R.string.days_on_label, draft.daysOn, Modifier.weight(1f).filledInState(isHighlighted)) { onChange(draft.copy(daysOn = it)) }
            NumberField(R.string.days_off_label, draft.daysOff, Modifier.weight(1f).filledInState(isHighlighted)) { onChange(draft.copy(daysOff = it)) }
        }
    }
}

private val DaysKind.label get() = when (this) {
    DaysKind.EVERY_DAY -> R.string.every_day
    DaysKind.WEEKDAYS -> R.string.kind_weekdays
    DaysKind.INTERVAL -> R.string.kind_interval
    DaysKind.CYCLE -> R.string.kind_cycle
}

@Composable
private fun Weekdays(chosen: Set<DayOfWeek>, isHighlighted: Boolean, words: Words, onChange: (Set<DayOfWeek>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { day ->
            val isChosen = day in chosen
            ValueChip(words.weekday(day), isChosen, isHighlighted) { onChange(if (isChosen) chosen - day else chosen + day) }
        }
    }
}

@Composable
private fun NumberField(@StringRes label: Int, number: String, modifier: Modifier, onChange: (String) -> Unit) = OutlinedTextField(
    number,
    onChange,
    modifier,
    label = { Text(stringResource(label)) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
)

private enum class EditedDate { FIRST, LAST }

@Composable
fun DatesSection(draft: MedDraft, state: MedFormState, today: LocalDate, onChange: (MedDraft) -> Unit) {
    var edited by rememberSaveable { mutableStateOf<EditedDate?>(null) }
    val words = rememberWords(today)
    Column {
        DateRow(R.string.first_day, words.day(draft.start), onChoose = { edited = EditedDate.FIRST })
        val end = draft.end
        DateRow(
            R.string.last_day,
            end?.let { words.day(it) } ?: stringResource(R.string.no_last_day),
            isHighlighted = Field.LAST_DAY in state.highlights.fields,
            onChoose = { edited = EditedDate.LAST },
            onRemove = if (end == null) null else ({ onChange(draft.copy(end = null)) }),
        )
        if (DraftProblem.ENDS_BEFORE_START in state.problems) Text(stringResource(R.string.problem_end), color = MaterialTheme.colorScheme.error)
    }
    when (edited) {
        EditedDate.FIRST -> DateDialog(draft.start, earliest = null, onDismiss = { edited = null }) {
            edited = null
            onChange(draft.copy(start = it))
        }

        EditedDate.LAST -> DateDialog(draft.end ?: maxOf(draft.start, today), earliest = draft.start, onDismiss = { edited = null }) {
            edited = null
            onChange(draft.copy(end = it))
        }

        null -> Unit
    }
}

@Composable
private fun DateRow(@StringRes label: Int, date: String, isHighlighted: Boolean = false, onChoose: () -> Unit, onRemove: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        ValueButton(date, isHighlighted, onClick = onChoose)
        if (onRemove != null) IconButton(onRemove) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_last_day)) }
    }
}

@Composable
fun AloneSection(draft: MedDraft, isHighlighted: Boolean, onChange: (MedDraft) -> Unit) {
    Highlight(isHighlighted) {
        Row(
            Modifier.fillMaxWidth().toggleable(draft.isAlone, role = Role.Switch) { onChange(draft.copy(isAlone = it)) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 16.dp)) {
                Text(stringResource(R.string.take_alone), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.take_alone_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isHighlighted) FilledInIcon(Modifier.padding(end = 12.dp))
            Switch(draft.isAlone, onCheckedChange = null)
        }
        if (draft.isAlone) {
            Text(stringResource(R.string.wait_label), style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // A note can give another wait than these.
                (MedDraft.WAITS + draft.waitMinutes).distinct().sorted().forEach { minutes ->
                    val label = if (minutes == 0L) stringResource(R.string.no_wait) else stringResource(R.string.wait_minutes, minutes)
                    ValueChip(label, draft.waitMinutes == minutes, isHighlighted) { onChange(draft.copy(waitMinutes = minutes)) }
                }
            }
        }
    }
}
