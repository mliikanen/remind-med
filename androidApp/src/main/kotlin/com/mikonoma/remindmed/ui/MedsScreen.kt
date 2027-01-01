package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.MedEditor
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.meds.MedItem
import com.mikonoma.remindmed.meds.Overview
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedsScreen(overview: Overview?, onOpen: (MedId?) -> Unit, onEdit: (MedEditor.() -> Unit) -> Unit, navigationBar: @Composable () -> Unit) {
    val meds = overview?.meds.orEmpty()
    Scaffold(
        topBar = { LargeTopAppBar(title = { Text(stringResource(R.string.meds)) }) },
        bottomBar = navigationBar,
        floatingActionButton = {
            if (meds.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.add_med)) },
                    // Screen readers get the icon's description: the button hides its text from them.
                    icon = { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_med)) },
                    onClick = { onOpen(null) },
                )
            }
        },
    ) { insets ->
        LazyColumn(
            Modifier.padding(insets),
            // Room for the button below the last med.
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(meds, key = { it.med.id.value }) { MedCard(it, onOpen = { onOpen(it.med.id) }, onEdit) }
            if (overview != null && meds.isEmpty()) {
                item { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { NoMeds(onAddMed = { onOpen(null) }) } }
            }
        }
    }
}

@Composable
private fun MedCard(item: MedItem, onOpen: () -> Unit, onEdit: (MedEditor.() -> Unit) -> Unit) {
    val words = rememberWords()
    Card(onOpen, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 16.dp)) {
            Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.med.name, style = MaterialTheme.typography.titleLarge)
                Text(words.schedule(item.schedule), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(words.status(item.schedule, item.next), style = MaterialTheme.typography.titleSmall)
            }
            MedMenu(item, onEdit)
        }
    }
}

private enum class Asking { PAUSE, DELETE }

@Composable
private fun MedMenu(item: MedItem, onEdit: (MedEditor.() -> Unit) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf<Asking?>(null) }
    val (med, schedule) = item
    Box {
        IconButton(onClick = { isOpen = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_for, med.name)) }
        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
            val choose = { action: () -> Unit ->
                isOpen = false
                action()
            }
            if (schedule.isPaused(LocalDate.now())) {
                DropdownMenuItem({ Text(stringResource(R.string.resume)) }, onClick = { choose { onEdit { resume(med.id) } } })
            } else {
                DropdownMenuItem({ Text(stringResource(R.string.pause)) }, onClick = { choose { asking = Asking.PAUSE } })
            }
            DropdownMenuItem({ Text(stringResource(R.string.delete)) }, onClick = { choose { asking = Asking.DELETE } })
        }
    }
    when (asking) {
        Asking.PAUSE -> PauseDialog(med.name, onDismiss = { asking = null }) { until ->
            asking = null
            onEdit { pause(med.id, until) }
        }

        Asking.DELETE -> DeleteDialog(med.name, onDismiss = { asking = null }) {
            asking = null
            onEdit { delete(med.id) }
        }

        null -> Unit
    }
}

@Composable
private fun PauseDialog(name: String, onDismiss: () -> Unit, onPause: (LocalDate) -> Unit) {
    var until by rememberSaveable { mutableStateOf(Schedule.UNTIL_FURTHER_NOTICE) }
    var isChoosingDate by rememberSaveable { mutableStateOf(false) }
    val hasDate = until != Schedule.UNTIL_FURTHER_NOTICE
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pause_title, name)) },
        text = {
            Column {
                Choice(stringResource(R.string.until_further_notice), isSelected = !hasDate) { until = Schedule.UNTIL_FURTHER_NOTICE }
                Choice(
                    if (hasDate) stringResource(R.string.resumes_on, rememberWords().day(until)) else stringResource(R.string.until_a_date),
                    isSelected = hasDate,
                ) { isChoosingDate = true }
            }
        },
        confirmButton = { TextButton(onClick = { onPause(until) }) { Text(stringResource(R.string.pause)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (isChoosingDate) {
        val tomorrow = LocalDate.now().plusDays(1)
        DateDialog(if (hasDate) until else tomorrow, earliest = tomorrow, onDismiss = { isChoosingDate = false }) {
            until = it
            isChoosingDate = false
        }
    }
}

@Composable
private fun DeleteDialog(name: String, onDismiss: () -> Unit, onDelete: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.delete_title, name)) },
    text = { Text(stringResource(R.string.delete_text)) },
    confirmButton = { TextButton(onDelete) { Text(stringResource(R.string.delete)) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)
