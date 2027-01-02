package com.mikonoma.remindmed.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.meds.DraftProblem
import com.mikonoma.remindmed.meds.DraftTime
import com.mikonoma.remindmed.meds.Highlights.Field
import com.mikonoma.remindmed.meds.MedDraft
import com.mikonoma.remindmed.meds.MedFormEffect
import com.mikonoma.remindmed.meds.MedFormIntent
import com.mikonoma.remindmed.meds.MedFormProcessor
import com.mikonoma.remindmed.meds.MedFormState
import com.mikonoma.remindmed.meds.Proposal
import com.mikonoma.remindmed.meds.Words
import org.fuusio.kide.navigation.CollectSideEffects

@Composable
fun MedFormScreen(processor: MedFormProcessor, isNew: Boolean, onClose: () -> Unit, onShowSettings: () -> Unit, onShowModels: () -> Unit) {
    val context = LocalContext.current
    val state by processor.states.collectAsStateWithLifecycle()
    val camera = rememberLauncherForActivityResult(TakePhoto()) { processor.dispatch(MedFormIntent.Photographed(it)) }
    CollectSideEffects(processor) { effect ->
        when (effect) {
            MedFormEffect.Close -> onClose()
            MedFormEffect.ShowSettings -> onShowSettings()
            MedFormEffect.ShowModels -> onShowModels()
            is MedFormEffect.OpenPage -> context.openPage(effect.url)
            is MedFormEffect.TakePhoto -> if (!camera.takePhoto(context, effect.file)) processor.dispatch(MedFormIntent.Photographed(isTaken = false))
        }
    }
    LaunchedEffect(processor) { processor.dispatch(MedFormIntent.Show) }
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.hasEdits,
        onBackCompleted = { processor.dispatch(MedFormIntent.Leave) },
    )
    MedForm(state, isNew, processor::dispatch)
    if (state.isAskingToDiscard) {
        DiscardDialog(onKeep = { processor.dispatch(MedFormIntent.KeepEditing) }, onDiscard = { processor.dispatch(MedFormIntent.Discard) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedForm(state: MedFormState, isNew: Boolean, onIntent: (MedFormIntent) -> Unit) {
    Scaffold(
        Modifier.imePadding().screenTag("med-form-screen"),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (isNew) R.string.add_med else R.string.edit_med)) },
                navigationIcon = {
                    IconButton(onClick = {
                        onIntent(MedFormIntent.Leave)
                    }, Modifier.testTag("med-form-close")) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
                },
                actions = {
                    TextButton(onClick = {
                        onIntent(MedFormIntent.Save)
                    }, Modifier.testTag("med-form-save"), enabled = !state.needsUpdate) { Text(stringResource(R.string.save)) }
                },
            )
        },
    ) { insets ->
        val (draft, today) = (state.draft ?: return@Scaffold) to (state.today ?: return@Scaffold)
        val highlights = FormHighlights(state.highlights) { onIntent(MedFormIntent.TurnTo(it)) }
        val onChange = { changed: MedDraft -> onIntent(MedFormIntent.Change(changed)) }
        Column(
            // Below the top bar, not behind it, or what gets the focus could be scrolled there.
            Modifier.padding(insets.withoutBottom()).verticalScroll(rememberScrollState())
                .padding(bottom = insets.calculateBottomPadding()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (state.needsUpdate) Text(stringResource(R.string.med_needs_update), color = MaterialTheme.colorScheme.error)
            LabelSection(state, onIntent)
            NameField(draft.name, highlights.of(Field.NAME), isMissing = DraftProblem.NO_NAME in state.problems) { onChange(draft.copy(name = it)) }
            NoteSection(draft, state, rememberWords(today), onChange, onIntent)
            TimesSection(draft, state, highlights, rememberWords(today), onChange)
            DaysSection(draft, state.problems, highlights, rememberWords(today), onChange)
            DatesSection(draft, state.problems, highlights, today, onChange)
            AloneSection(draft, highlights, onChange)
        }
    }
}

@Composable
private fun PaddingValues.withoutBottom(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(calculateStartPadding(direction), calculateTopPadding(), calculateEndPadding(direction))
}

@Composable
private fun NameField(name: String, highlight: ValueHighlight, isMissing: Boolean, onChange: (String) -> Unit) = HighlightedField(highlight.level) {
    OutlinedTextField(
        name,
        onChange,
        Modifier.fillMaxWidth().testTag("name").filledInState(highlight),
        label = { Text(stringResource(R.string.name)) },
        suffix = highlightIcon(highlight),
        interactionSource = highlight.interactions,
        colors = highlightColors(highlight.level),
        isError = isMissing,
        supportingText = if (isMissing) ({ Text(stringResource(R.string.problem_no_name)) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    )
}

@Composable
private fun TimesSection(draft: MedDraft, state: MedFormState, highlights: FormHighlights, words: Words, onChange: (MedDraft) -> Unit) {
    FormSection(R.string.times, if (DraftProblem.SAME_TIME_TWICE in state.problems) R.string.problem_same_time else null) {
        for (time in draft.times) {
            key(time.id) {
                TimeCard(
                    time,
                    words.time(time.time),
                    highlights,
                    proposal = state.proposals?.let { words.proposal(draft.toSchedule(), it[time.id]) },
                    onChange = { onChange(draft.with(it)) },
                    onRemove = if (draft.times.size > 1) ({ onChange(draft.without(time)) }) else null,
                )
            }
        }
        TextButton(onClick = { onChange(draft.withAnotherTime()) }, Modifier.testTag("add-time")) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null)
            Text(stringResource(R.string.add_time), Modifier.padding(start = 8.dp))
        }
    }
}

/** A time with its amount, and when it would ring with which other meds: the [Proposal] in words. */
@Composable
private fun TimeCard(time: DraftTime, timeText: String, highlights: FormHighlights, proposal: String?, onChange: (DraftTime) -> Unit, onRemove: (() -> Unit)?) {
    var isChoosing by rememberSaveable(time.id) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().testTag("dose-time")) {
        Column(Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ValueButton(timeText, "dose-time-clock", highlights.ofClockTime(time.id), MaterialTheme.typography.headlineSmall) { isChoosing = true }
                AmountField(
                    time.amount,
                    highlights.ofAmount(time.id),
                    Modifier.weight(1f).padding(start = 8.dp, end = if (onRemove == null) 12.dp else 0.dp),
                ) { onChange(time.copy(amount = it)) }
                if (onRemove != null) {
                    IconButton(onRemove, Modifier.testTag("dose-time-remove")) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_time, timeText))
                    }
                }
            }
            if (time.isChosenByApp) {
                Text(
                    stringResource(R.string.time_chosen_by_app),
                    Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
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
            onChange(time.at(it))
        }
    }
}

@Composable
private fun AmountField(amount: String, highlight: ValueHighlight, modifier: Modifier, onChange: (String) -> Unit) = HighlightedField(highlight.level) {
    OutlinedTextField(
        amount,
        onChange,
        modifier.testTag("dose-time-amount").filledInState(highlight),
        label = { Text(stringResource(R.string.amount)) },
        placeholder = { Text(stringResource(R.string.amount_hint)) },
        suffix = highlightIcon(highlight),
        singleLine = true,
        interactionSource = highlight.interactions,
        colors = highlightColors(highlight.level),
    )
}

@Composable
private fun DiscardDialog(onKeep: () -> Unit, onDiscard: () -> Unit) = AlertDialog(
    onDismissRequest = onKeep,
    modifier = Modifier.screenTag("discard-dialog"),
    title = { Text(stringResource(R.string.discard_title)) },
    confirmButton = { TextButton(onDiscard, Modifier.testTag("discard-dialog-confirm")) { Text(stringResource(R.string.discard)) } },
    dismissButton = { TextButton(onKeep, Modifier.testTag("discard-dialog-cancel")) { Text(stringResource(R.string.keep_editing)) } },
)
