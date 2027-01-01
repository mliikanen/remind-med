package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.mikonoma.noteparser.Suggestion
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.meds.FillIn
import com.mikonoma.remindmed.meds.MedDraft
import com.mikonoma.remindmed.meds.MedFormIntent
import com.mikonoma.remindmed.meds.MedFormState
import com.mikonoma.remindmed.meds.Words
import com.mikonoma.remindmed.notes.DraftChange

/** The med's note, and filling in the rest of the form from it. */
@Composable
fun NoteSection(draft: MedDraft, state: MedFormState, words: Words, onChange: (MedDraft) -> Unit, onIntent: (MedFormIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            draft.note,
            onValueChange = { onChange(draft.copy(note = it)) },
            Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.note)) },
            supportingText = { Text(stringResource(R.string.note_hint)) },
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        if (state.isFillingIn) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Text(stringResource(R.string.filling_in, state.service?.model?.name.orEmpty()), Modifier.weight(1f))
                TextButton(onClick = { onIntent(MedFormIntent.CancelFillIn) }) { Text(stringResource(R.string.cancel)) }
            }
        } else {
            FilledTonalButton(onClick = {
                onIntent(MedFormIntent.FillInFromNote)
            }, enabled = draft.note.isNotBlank()) { Text(stringResource(R.string.fill_in)) }
        }
        // Until then, connecting tells it.
        if (state.service?.isConnected == true) {
            Text(
                stringResource(R.string.fill_in_goes_to, state.service.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FillInCard(state, words, onIntent)
    }
}

/** How filling in went. Screen readers say it when it appears. */
@Composable
private fun FillInCard(state: MedFormState, words: Words, onIntent: (MedFormIntent) -> Unit) {
    val fillIn = state.fillIn ?: return
    // The same as the values' own, which shows what that means.
    val hasChanges = !state.changes.isNullOrEmpty()
    ColorsOnHighlight(hasChanges) {
        val colors = if (hasChanges) {
            CardDefaults.cardColors(
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
            )
        } else {
            CardDefaults.cardColors()
        }
        Card(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, colors = colors) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (fillIn) {
                    is FillIn.Done -> {
                        state.service?.let { ModelWarning(it) }
                        Changes(state.changes.orEmpty(), words, onUndo = { onIntent(MedFormIntent.UndoFillIn) })
                    }

                    is FillIn.NotPossible -> Text(stringResource(fillIn.reason.text))

                    is FillIn.Failed -> {
                        Text(failureText(fillIn.kind, state.service))
                        WaysOn(
                            fillIn.kind,
                            state.service,
                            state.connecting,
                            onConnect = { onIntent(MedFormIntent.Connect) },
                            onChooseModel = { onIntent(MedFormIntent.ChooseModel) },
                        )
                    }

                    FillIn.NoService -> {
                        Text(stringResource(R.string.no_engine))
                        TextButton(onClick = { onIntent(MedFormIntent.OpenSettings) }) { Text(stringResource(R.string.open_settings)) }
                    }

                    FillIn.NeedsConnecting -> state.service?.let { service ->
                        Text(stringResource(R.string.connect_text, service.name))
                        ConnectButton(service, state.connecting, stringResource(R.string.connect, service.name)) { onIntent(MedFormIntent.Connect) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Changes(changes: List<DraftChange>, words: Words, onUndo: () -> Unit) {
    if (changes.isEmpty()) {
        Text(stringResource(R.string.filled_in_nothing))
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledInIcon(description = null)
        Text(stringResource(R.string.filled_in), style = MaterialTheme.typography.titleSmall)
    }
    changes.forEach { Text(words.change(it)) }
    TextButton(onUndo, Modifier.align(Alignment.End)) { Text(stringResource(R.string.undo)) }
}

private val Suggestion.None.text get() = when (this) {
    Suggestion.None.WHEN_NEEDED -> R.string.note_when_needed
    Suggestion.None.CHANGES_OVER_TIME -> R.string.note_changes
    Suggestion.None.NO_SCHEDULE -> R.string.note_no_schedule
}
