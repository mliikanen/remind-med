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
import com.mikonoma.noteparser.FailureKind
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
                Text(stringResource(R.string.filling_in, state.engine.orEmpty()), Modifier.weight(1f))
                TextButton(onClick = { onIntent(MedFormIntent.CancelFillIn) }) { Text(stringResource(R.string.cancel)) }
            }
        } else {
            FilledTonalButton(onClick = {
                onIntent(MedFormIntent.FillInFromNote)
            }, enabled = draft.note.isNotBlank()) { Text(stringResource(R.string.fill_in)) }
        }
        if (state.engine != null) {
            Text(
                stringResource(R.string.fill_in_goes_to, state.engine),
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
    Card(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (fillIn) {
                is FillIn.Done -> Changes(state.changes.orEmpty(), words, onUndo = { onIntent(MedFormIntent.UndoFillIn) })
                is FillIn.NotPossible -> Text(stringResource(fillIn.reason.text))
                is FillIn.Failed -> Text(failureText(fillIn.kind, state.engine.orEmpty()))
                FillIn.NoEngine -> Text(stringResource(R.string.no_engine))
            }
            if (fillIn == FillIn.NoEngine || fillIn == FillIn.Failed(FailureKind.KEY_REFUSED)) {
                TextButton(onClick = { onIntent(MedFormIntent.OpenSettings) }) { Text(stringResource(R.string.open_settings)) }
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
    Text(stringResource(R.string.filled_in), style = MaterialTheme.typography.titleSmall)
    changes.forEach { Text(words.change(it)) }
    TextButton(onUndo, Modifier.align(Alignment.End)) { Text(stringResource(R.string.undo)) }
}

private val Suggestion.None.text get() = when (this) {
    Suggestion.None.WHEN_NEEDED -> R.string.note_when_needed
    Suggestion.None.CHANGES_OVER_TIME -> R.string.note_changes
    Suggestion.None.NO_SCHEDULE -> R.string.note_no_schedule
}

@Composable
fun failureText(kind: FailureKind, engine: String): String = stringResource(
    when (kind) {
        FailureKind.NO_CONNECTION -> R.string.failed_no_connection
        FailureKind.KEY_REFUSED -> R.string.failed_key
        FailureKind.NO_CREDIT -> R.string.failed_credit
        FailureKind.TOO_MANY_REQUESTS -> R.string.failed_too_many
        FailureKind.TIMED_OUT -> R.string.failed_timeout
        FailureKind.UNREADABLE -> R.string.failed_unreadable
        FailureKind.OTHER -> R.string.failed_other
    },
    engine,
)
