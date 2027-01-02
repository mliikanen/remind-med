package com.mikonoma.remindmed.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.ui.platform.testTag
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
fun DaysSection(draft: MedDraft, problems: Set<DraftProblem>, highlights: FormHighlights, words: Words, onChange: (MedDraft) -> Unit) {
    val problem = when {
        DraftProblem.NO_WEEKDAY in problems -> R.string.problem_no_weekday
        DraftProblem.BAD_INTERVAL in problems -> R.string.problem_interval
        DraftProblem.BAD_CYCLE in problems -> R.string.problem_cycle
        else -> null
    }
    FormSection(R.string.days, problem) {
        DaysKind.entries.forEach { kind ->
            val isChosen = draft.kind == kind
            Choice(
                stringResource(kind.label),
                "days-kind",
                isChosen,
                highlights.of(Field.DAYS, isChosen),
            ) { onChange(draft.copy(kind = kind)) }
        }
        if (draft.kind != DaysKind.EVERY_DAY) Highlight(highlights.of(Field.DAYS).level) { WhichDays(draft, highlights, words, onChange) }
    }
}

/** What else there is to know about days of the chosen kind. */
@Composable
private fun WhichDays(draft: MedDraft, highlights: FormHighlights, words: Words, onChange: (MedDraft) -> Unit) {
    when (draft.kind) {
        DaysKind.EVERY_DAY -> Unit

        DaysKind.WEEKDAYS -> Weekdays(draft.weekdays, highlights, words) { onChange(draft.copy(weekdays = it)) }

        DaysKind.INTERVAL -> NumberField(R.string.interval_label, draft.interval, highlights.of(Field.DAYS), Modifier.fillMaxWidth().testTag("days-interval")) {
            onChange(draft.copy(interval = it))
        }

        DaysKind.CYCLE -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(R.string.days_on_label, draft.daysOn, highlights.of(Field.DAYS), Modifier.weight(1f).testTag("days-on")) {
                onChange(draft.copy(daysOn = it))
            }
            NumberField(R.string.days_off_label, draft.daysOff, highlights.of(Field.DAYS), Modifier.weight(1f).testTag("days-off")) {
                onChange(draft.copy(daysOff = it))
            }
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
private fun Weekdays(chosen: Set<DayOfWeek>, highlights: FormHighlights, words: Words, onChange: (Set<DayOfWeek>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { day ->
            val isChosen = day in chosen
            ValueChip(words.weekday(day), "weekday", isChosen, highlights.of(Field.DAYS, isChosen)) { onChange(if (isChosen) chosen - day else chosen + day) }
        }
    }
}

@Composable
private fun NumberField(@StringRes label: Int, number: String, highlight: ValueHighlight, modifier: Modifier, onChange: (String) -> Unit) =
    HighlightedField(highlight.level) {
        OutlinedTextField(
            number,
            onChange,
            modifier.filledInState(highlight),
            label = { Text(stringResource(label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            interactionSource = highlight.interactions,
        )
    }

private enum class EditedDate { FIRST, LAST }

@Composable
fun DatesSection(draft: MedDraft, problems: Set<DraftProblem>, highlights: FormHighlights, today: LocalDate, onChange: (MedDraft) -> Unit) {
    var edited by rememberSaveable { mutableStateOf<EditedDate?>(null) }
    val words = rememberWords(today)
    Column {
        DateRow(R.string.first_day, "first-day", words.day(draft.start), onChoose = { edited = EditedDate.FIRST })
        val end = draft.end
        DateRow(
            R.string.last_day,
            "last-day",
            end?.let { words.day(it) } ?: stringResource(R.string.no_last_day),
            highlights.of(Field.LAST_DAY),
            onChoose = { edited = EditedDate.LAST },
            onRemove = if (end == null) null else ({ onChange(draft.copy(end = null)) }),
        )
        if (DraftProblem.ENDS_BEFORE_START in problems) Text(stringResource(R.string.problem_end), color = MaterialTheme.colorScheme.error)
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
private fun DateRow(
    @StringRes label: Int,
    tag: String,
    date: String,
    highlight: ValueHighlight = rememberHighlight(isOn = false) {},
    onChoose: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        ValueButton(date, tag, highlight, onClick = onChoose)
        if (onRemove !=
            null
        ) {
            IconButton(onRemove, Modifier.testTag("last-day-remove")) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_last_day))
            }
        }
    }
}

@Composable
fun AloneSection(draft: MedDraft, highlights: FormHighlights, onChange: (MedDraft) -> Unit) {
    val highlight = highlights.of(Field.ALONE)
    Highlight(highlight.level) {
        Row(
            Modifier.fillMaxWidth().testTag("take-alone").toggleable(draft.isAlone, highlight.interactions, LocalIndication.current, role = Role.Switch) {
                highlight.turningTo { onChange(draft.copy(isAlone = it)) }()
            },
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
            RowIcon(highlight)
            Switch(draft.isAlone, onCheckedChange = null)
        }
        if (draft.isAlone) {
            Text(stringResource(R.string.wait_label), style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // A note can give another wait than these.
                (MedDraft.WAITS + draft.waitMinutes).distinct().sorted().forEach { minutes ->
                    val label = if (minutes == 0L) stringResource(R.string.no_wait) else stringResource(R.string.wait_minutes, minutes)
                    ValueChip(label, "wait", draft.waitMinutes == minutes, highlights.of(Field.ALONE, draft.waitMinutes == minutes)) {
                        onChange(draft.copy(waitMinutes = minutes))
                    }
                }
            }
        }
    }
}
