package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.mikonoma.remindmed.MedEditor
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.meds.DraftProblem
import com.mikonoma.remindmed.meds.DraftTime
import com.mikonoma.remindmed.meds.MedDraft
import com.mikonoma.remindmed.meds.Overview
import com.mikonoma.remindmed.meds.Proposal
import java.time.LocalDate

/** The form of the med with the ID [med], or of a new one. */
@Composable
fun MedFormScreen(med: String?, overview: Overview?, onEdit: (MedEditor.() -> Unit) -> Unit, onClose: () -> Unit) {
    // Null only for a moment after Android has ended the process.
    if (overview == null) return
    val original by rememberSaveable {
        val item = overview.meds.find { it.med.id.value == med }
        mutableStateOf(item?.let { MedDraft.of(it.med, it.schedule) } ?: MedDraft(start = LocalDate.now()))
    }
    var draft by rememberSaveable { mutableStateOf(original) }
    var isAskingToDiscard by rememberSaveable { mutableStateOf(false) }
    val leave = { if (draft == original) onClose() else isAskingToDiscard = true }

    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = draft != original, onBackCompleted = leave)
    MedForm(draft, overview, isNew = med == null, onChange = { draft = it }, onClose = leave) {
        val saved = draft
        onEdit { save(saved.toMed(), saved.toSchedule()) }
        onClose()
    }
    if (isAskingToDiscard) DiscardDialog(onKeep = { isAskingToDiscard = false }, onDiscard = onClose)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedForm(draft: MedDraft, overview: Overview, isNew: Boolean, onChange: (MedDraft) -> Unit, onClose: () -> Unit, onSave: () -> Unit) {
    // What is missing shows once the user tries to save.
    var hasTriedToSave by rememberSaveable { mutableStateOf(false) }
    val problems = if (hasTriedToSave) draft.problems else emptySet()
    Scaffold(
        Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (isNew) R.string.add_med else R.string.edit_med)) },
                navigationIcon = { IconButton(onClose) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) } },
                actions = {
                    TextButton(onClick = { if (draft.problems.isEmpty()) onSave() else hasTriedToSave = true }) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { insets ->
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            NameField(draft.name, isMissing = DraftProblem.NO_NAME in problems) { onChange(draft.copy(name = it)) }
            TimesSection(draft, problems, overview, onChange)
            DaysSection(draft, problems, onChange)
            DatesSection(draft, problems, onChange)
            AloneSection(draft, onChange)
        }
    }
}

@Composable
private fun NameField(name: String, isMissing: Boolean, onChange: (String) -> Unit) = OutlinedTextField(
    name,
    onChange,
    Modifier.fillMaxWidth(),
    label = { Text(stringResource(R.string.name)) },
    isError = isMissing,
    supportingText = if (isMissing) ({ Text(stringResource(R.string.problem_no_name)) }) else null,
    singleLine = true,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
)

@Composable
private fun TimesSection(draft: MedDraft, problems: Set<DraftProblem>, overview: Overview, onChange: (MedDraft) -> Unit) {
    // Nothing to propose while the days or times don't make sense yet.
    val schedule = if ((draft.problems - DraftProblem.NO_NAME).isEmpty()) draft.toSchedule() else null
    val proposals = remember(draft, overview) { schedule?.let(overview::proposals).orEmpty() }
    val words = rememberWords()
    FormSection(R.string.times, if (DraftProblem.SAME_TIME_TWICE in problems) R.string.problem_same_time else null) {
        for (time in draft.times) {
            TimeCard(
                time,
                proposal = schedule?.let { words.proposal(it, proposals[time.id]) },
                onChange = { onChange(draft.with(it)) },
                onRemove = if (draft.times.size > 1) ({ onChange(draft.without(time)) }) else null,
            )
        }
        TextButton(onClick = { onChange(draft.withAnotherTime()) }) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null)
            Text(stringResource(R.string.add_time), Modifier.padding(start = 8.dp))
        }
    }
}

/** A time with its amount, and when it would ring with which other meds: the [Proposal] in words. */
@Composable
private fun TimeCard(time: DraftTime, proposal: String?, onChange: (DraftTime) -> Unit, onRemove: (() -> Unit)?) {
    var isChoosing by rememberSaveable(time.id) { mutableStateOf(false) }
    val timeText = rememberWords().time(time.time)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { isChoosing = true }) { Text(timeText, style = MaterialTheme.typography.headlineSmall) }
                OutlinedTextField(
                    time.amount,
                    onValueChange = { onChange(time.copy(amount = it)) },
                    Modifier.weight(1f).padding(end = if (onRemove == null) 12.dp else 0.dp),
                    label = { Text(stringResource(R.string.amount)) },
                    placeholder = { Text(stringResource(R.string.amount_hint)) },
                    singleLine = true,
                )
                if (onRemove != null) {
                    IconButton(onRemove) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_time, timeText)) }
                }
            }
            if (proposal != null) {
                Text(
                    proposal,
                    Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (isChoosing) {
        TimeDialog(time.time, onDismiss = { isChoosing = false }) {
            isChoosing = false
            onChange(time.copy(time = it))
        }
    }
}

@Composable
private fun DiscardDialog(onKeep: () -> Unit, onDiscard: () -> Unit) = AlertDialog(
    onDismissRequest = onKeep,
    title = { Text(stringResource(R.string.discard_title)) },
    confirmButton = { TextButton(onDiscard) { Text(stringResource(R.string.discard)) } },
    dismissButton = { TextButton(onKeep) { Text(stringResource(R.string.keep_editing)) } },
)
