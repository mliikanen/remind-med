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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.meds.MedItem
import com.mikonoma.remindmed.meds.MedQuestion
import com.mikonoma.remindmed.meds.MedsEffect
import com.mikonoma.remindmed.meds.MedsIntent
import com.mikonoma.remindmed.meds.MedsProcessor
import com.mikonoma.remindmed.meds.MedsState
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import org.fuusio.kide.navigation.CollectSideEffects
import java.time.LocalDate

@Composable
fun MedsScreen(processor: MedsProcessor, onShowForm: (MedId?) -> Unit, onShowSettings: () -> Unit, navigationBar: @Composable () -> Unit) {
    val state by processor.states.collectAsStateWithLifecycle()
    CollectSideEffects(processor) { effect ->
        when (effect) {
            is MedsEffect.ShowForm -> onShowForm(effect.med)
            MedsEffect.ShowSettings -> onShowSettings()
        }
    }
    LaunchedEffect(processor) { processor.dispatch(MedsIntent.Show) }
    MedsContent(state, processor::dispatch, navigationBar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedsContent(state: MedsState, onIntent: (MedsIntent) -> Unit, navigationBar: @Composable () -> Unit) {
    val (today, meds, question) = state
    Scaffold(
        Modifier.screenTag("meds-screen"),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.meds)) },
                actions = { AccountButton(state.account, onClick = { onIntent(MedsIntent.OpenSettings) }) },
            )
        },
        bottomBar = navigationBar,
        floatingActionButton = {
            if (meds.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.add_med)) },
                    // Screen readers get the icon's description: the button hides its text from them.
                    icon = { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_med)) },
                    onClick = { onIntent(MedsIntent.Add) },
                    modifier = Modifier.testTag("add-med"),
                )
            }
        },
    ) { insets ->
        if (today != null) {
            LazyColumn(
                Modifier.padding(insets),
                // Room for the button below the last med.
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(meds, key = { it.med.id.value }) { MedCard(it, today, onIntent) }
                if (meds.isEmpty()) {
                    item { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { NoMeds(onAddMed = { onIntent(MedsIntent.Add) }) } }
                }
            }
        }
    }
    if (today != null) Question(question, today, onIntent)
}

@Composable
private fun Question(question: MedQuestion?, today: LocalDate, onIntent: (MedsIntent) -> Unit) {
    val onCancel = { onIntent(MedsIntent.Cancel) }
    val onConfirm = { onIntent(MedsIntent.Confirm) }
    when (question) {
        is MedQuestion.Pause -> PauseDialog(question, today, onChange = { onIntent(MedsIntent.Ask(it)) }, onCancel, onConfirm)
        is MedQuestion.Delete -> DeleteDialog(question.name, onCancel, onConfirm)
        null -> Unit
    }
}

@Composable
private fun MedCard(item: MedItem, today: LocalDate, onIntent: (MedsIntent) -> Unit) {
    val words = rememberWords(today)
    Card(onClick = { onIntent(MedsIntent.Open(item.med.id)) }, Modifier.fillMaxWidth().testTag("med")) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 16.dp)) {
            Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.med.name, style = MaterialTheme.typography.titleLarge)
                Text(words.schedule(item.schedule), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(words.status(item.schedule, item.next), style = MaterialTheme.typography.titleSmall)
                if (item.needsUpdate) Text(stringResource(R.string.med_needs_update), color = MaterialTheme.colorScheme.error)
            }
            if (!item.needsUpdate) MedMenu(item, today, onIntent)
        }
    }
}

@Composable
private fun MedMenu(item: MedItem, today: LocalDate, onIntent: (MedsIntent) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val (med, schedule) = item
    Box {
        IconButton(onClick = {
            isOpen = true
        }, Modifier.testTag("med-more")) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more_for, med.name)) }
        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }, Modifier.screenTag("med-menu")) {
            val choose = { intent: MedsIntent ->
                isOpen = false
                onIntent(intent)
            }
            if (schedule.isPaused(today)) {
                DropdownMenuItem({
                    Text(stringResource(R.string.resume))
                }, onClick = { choose(MedsIntent.Resume(med.id)) }, Modifier.testTag("med-menu-resume"))
            } else {
                DropdownMenuItem({
                    Text(stringResource(R.string.pause))
                }, onClick = { choose(MedsIntent.Ask(MedQuestion.Pause(med.id, med.name))) }, Modifier.testTag("med-menu-pause"))
            }
            DropdownMenuItem({
                Text(stringResource(R.string.delete))
            }, onClick = { choose(MedsIntent.Ask(MedQuestion.Delete(med.id, med.name))) }, Modifier.testTag("med-menu-delete"))
        }
    }
}

@Composable
private fun PauseDialog(question: MedQuestion.Pause, today: LocalDate, onChange: (MedQuestion) -> Unit, onDismiss: () -> Unit, onPause: () -> Unit) {
    var isChoosingDate by rememberSaveable { mutableStateOf(false) }
    val until = question.until
    val hasDate = until != Schedule.UNTIL_FURTHER_NOTICE
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.screenTag("pause-dialog"),
        title = { Text(stringResource(R.string.pause_title, question.name)) },
        text = {
            Column {
                Choice(stringResource(R.string.until_further_notice), "pause-until-notice", isSelected = !hasDate) {
                    onChange(question.copy(until = Schedule.UNTIL_FURTHER_NOTICE))
                }
                Choice(
                    if (hasDate) stringResource(R.string.resumes_on, rememberWords(today).day(until)) else stringResource(R.string.until_a_date),
                    "pause-until-date",
                    isSelected = hasDate,
                ) { isChoosingDate = true }
            }
        },
        confirmButton = { TextButton(onPause, Modifier.testTag("pause-dialog-confirm")) { Text(stringResource(R.string.pause)) } },
        dismissButton = { TextButton(onDismiss, Modifier.testTag("pause-dialog-cancel")) { Text(stringResource(R.string.cancel)) } },
    )
    if (isChoosingDate) {
        val tomorrow = today.plusDays(1)
        DateDialog(if (hasDate) until else tomorrow, earliest = tomorrow, onDismiss = { isChoosingDate = false }) {
            isChoosingDate = false
            onChange(question.copy(until = it))
        }
    }
}

@Composable
private fun DeleteDialog(name: String, onDismiss: () -> Unit, onDelete: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.screenTag("delete-dialog"),
    title = { Text(stringResource(R.string.delete_title, name)) },
    text = { Text(stringResource(R.string.delete_text)) },
    confirmButton = { TextButton(onDelete, Modifier.testTag("delete-dialog-confirm")) { Text(stringResource(R.string.delete)) } },
    dismissButton = { TextButton(onDismiss, Modifier.testTag("delete-dialog-cancel")) { Text(stringResource(R.string.cancel)) } },
)
