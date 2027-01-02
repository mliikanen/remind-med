package com.mikonoma.remindmed.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.platform.testTag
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
    Column {
        NoteField(draft, state, onChange, onIntent)
        FillInResult(state, words, onIntent)
    }
}

@Composable
private fun NoteField(draft: MedDraft, state: MedFormState, onChange: (MedDraft) -> Unit, onIntent: (MedFormIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            draft.note,
            onValueChange = { onChange(draft.copy(note = it)) },
            Modifier.fillMaxWidth().testTag("note"),
            label = { Text(stringResource(R.string.note)) },
            supportingText = { Text(stringResource(R.string.note_hint)) },
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        if (state.isFillingIn) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Text(stringResource(R.string.filling_in, state.service.readerName), Modifier.weight(1f))
                TextButton(onClick = { onIntent(MedFormIntent.CancelFillIn) }, Modifier.testTag("fill-in-cancel")) { Text(stringResource(R.string.cancel)) }
            }
        } else {
            FilledTonalButton(onClick = {
                onIntent(MedFormIntent.FillInFromNote)
            }, Modifier.testTag("fill-in"), enabled = draft.note.isNotBlank()) { Text(stringResource(R.string.fill_in)) }
        }
        // Until then, connecting tells it.
        if (state.service?.isConnected == true) {
            Text(
                goesTo(state.service),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** How filling in went, at once when there is something to tell. It goes away like the highlights, as it was until then. */
@Composable
private fun FillInResult(state: MedFormState, words: Words, onIntent: (MedFormIntent) -> Unit) = Passing(state, { it.fillIn != null }) { shown ->
    if (shown.fillIn != null) FillInCard(shown, shown.fillIn, words, onIntent)
}

/** What [content] makes of a [state] that [has] something to tell, for as long as it does. */
@Composable
fun <S> Passing(state: S, has: (S) -> Boolean, content: @Composable (S) -> Unit) = AnimatedContent(
    state,
    transitionSpec = {
        val isNew = has(targetState)
        EnterTransition.None togetherWith (if (isNew) ExitTransition.None else fadeOut(fading())) using
            SizeTransform { _, _ -> if (isNew) snap() else fading() }
    },
    contentKey = has,
) { shown ->
    if (has(shown)) content(shown) else Spacer(Modifier.fillMaxWidth())
}

/** Screen readers say it when it appears. */
@Composable
private fun FillInCard(state: MedFormState, fillIn: FillIn, words: Words, onIntent: (MedFormIntent) -> Unit) {
    // The same as the values' own, which shows what that means.
    val hasChanges = !state.changes.isNullOrEmpty()
    ColorsOnHighlight(if (hasChanges) 1f else 0f) {
        val colors = if (hasChanges) {
            CardDefaults.cardColors(
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
            )
        } else {
            CardDefaults.cardColors()
        }
        Card(Modifier.fillMaxWidth().padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, colors = colors) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (fillIn) {
                    is FillIn.Done -> {
                        // Where it was read says enough about a way of reading.
                        if (fillIn.place == null) state.service?.let { ModelWarning(it) }
                        fillIn.place?.let { Text(placeText(it)) }
                        Changes(state.changes.orEmpty(), words, onIntent)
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
                            onOpenSettings = { onIntent(MedFormIntent.OpenSettings) },
                        )
                    }

                    FillIn.NoService -> {
                        Text(stringResource(R.string.no_engine))
                        state.services.forEach { service ->
                            FilledTonalButton(onClick = {
                                onIntent(MedFormIntent.ChooseService(service.id))
                            }, Modifier.testTag("service")) { Text(service.name) }
                        }
                    }

                    FillIn.NeedsConnecting -> state.service?.let { service ->
                        if (service.usesAppAccount) return@let AboutGemini { onIntent(MedFormIntent.Connect) }
                        Text(stringResource(R.string.connect_text, service.name))
                        ConnectButton(service, state.connecting, stringResource(R.string.connect, service.name)) { onIntent(MedFormIntent.Connect) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Changes(changes: List<DraftChange>, words: Words, onIntent: (MedFormIntent) -> Unit) {
    if (changes.isEmpty()) {
        Text(stringResource(R.string.filled_in_nothing))
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledInIcon(description = null)
            Text(stringResource(R.string.filled_in), style = MaterialTheme.typography.titleSmall)
        }
        changes.forEach { Text(words.change(it)) }
    }
    Row(Modifier.align(Alignment.End)) {
        if (changes.isNotEmpty()) {
            TextButton(onClick = {
                onIntent(MedFormIntent.UndoFillIn)
            }, Modifier.testTag("fill-in-undo")) { Text(stringResource(R.string.undo)) }
        }
        TextButton(onClick = { onIntent(MedFormIntent.GotIt) }, Modifier.testTag("fill-in-close")) { Text(stringResource(R.string.got_it)) }
    }
}

private val Suggestion.None.text get() = when (this) {
    Suggestion.None.WHEN_NEEDED -> R.string.note_when_needed
    Suggestion.None.CHANGES_OVER_TIME -> R.string.note_changes
    Suggestion.None.NO_SCHEDULE -> R.string.note_no_schedule
}
