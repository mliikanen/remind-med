package com.mikonoma.remindmed.ui

import android.text.format.DateFormat
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(time: LocalTime, onDismiss: () -> Unit, onChoose: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
    var mode by remember { mutableStateOf(TimePickerDisplayMode.Picker) }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.screenTag("time-dialog"),
        title = { TimePickerDialogDefaults.Title(mode) },
        confirmButton = {
            TextButton(onClick = {
                onChoose(LocalTime.of(state.hour, state.minute))
            }, Modifier.testTag("time-dialog-confirm")) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onDismiss, Modifier.testTag("time-dialog-cancel")) { Text(stringResource(R.string.cancel)) } },
        modeToggleButton = {
            TimePickerDialogDefaults.DisplayModeToggle(
                onDisplayModeChange = { mode = if (mode == TimePickerDisplayMode.Picker) TimePickerDisplayMode.Input else TimePickerDisplayMode.Picker },
                displayMode = mode,
                modifier = Modifier.testTag("time-dialog-mode"),
            )
        },
    ) {
        if (mode == TimePickerDisplayMode.Picker) TimePicker(state, Modifier.testTag("time-picker")) else TimeInput(state, Modifier.testTag("time-picker"))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(date: LocalDate, earliest: LocalDate?, onDismiss: () -> Unit, onChoose: (LocalDate) -> Unit) {
    val selectable = remember(earliest) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = earliest == null || utcTimeMillis.toDate() >= earliest
        }
    }
    val state = rememberDatePickerState(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), selectableDates = selectable)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.screenTag("date-dialog"),
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onChoose(it.toDate()) } },
                Modifier.testTag("date-dialog-confirm"),
                enabled =
                state.selectedDateMillis != null,
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = { TextButton(onDismiss, Modifier.testTag("date-dialog-cancel")) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(state, Modifier.testTag("date-picker")) }
}

/** The date picker's dates are the start of the day in UTC. */
private fun Long.toDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** One of several choices, with the whole row to tap. */
@Composable
fun Choice(text: String, tag: String, isSelected: Boolean, highlight: ValueHighlight = rememberHighlight(isOn = false) {}, onSelect: () -> Unit) =
    Highlight(highlight.level, padding = 0.dp) {
        Row(
            Modifier.testTag(tag).fillMaxWidth().heightIn(
                min = 48.dp,
            ).selectable(isSelected, highlight.interactions, LocalIndication.current, role = Role.RadioButton, onClick = highlight.turningTo(onSelect)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(isSelected, onClick = null)
            Text(text, Modifier.weight(1f).padding(start = 16.dp))
            RowIcon(highlight)
        }
    }
