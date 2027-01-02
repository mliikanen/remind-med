package com.mikonoma.remindmed.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.DueMed
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.reminder.Answer

/** An unanswered med with its answers. If it has a note, a tap anywhere but on the answers shows or hides it. */
@Composable
fun DueMedCard(med: DueMed, due: String, isNoteOpen: Boolean, onToggleNote: () -> Unit, onAnswer: (Answer) -> Unit) {
    val modifier = Modifier.fillMaxWidth().testTag("due-med")
    if (med.note.isEmpty()) {
        Card(modifier) { DueMedContent(med, due, isNoteOpen = false, onAnswer) }
    } else {
        Card(onToggleNote, modifier.opensNote(isNoteOpen, onToggleNote)) { DueMedContent(med, due, isNoteOpen, onAnswer) }
    }
}

@Composable
private fun DueMedContent(med: DueMed, due: String, isNoteOpen: Boolean, onAnswer: (Answer) -> Unit) = Column(
    // Only the size is animated. The text of a note that closes is gone at once, as the phone may be about to be locked.
    Modifier.animateContentSize(tween(SIZE_CHANGE_MS)).padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(med.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(R.string.amount_and_due, med.amount, due),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (med.note.isNotEmpty()) {
            val turn by animateFloatAsState(if (isNoteOpen) HALF_TURN else 0f, tween(SIZE_CHANGE_MS))
            Icon(painterResource(R.drawable.ic_expand), contentDescription = null, Modifier.rotate(turn))
        }
    }
    if (isNoteOpen) Text(med.note, style = MaterialTheme.typography.bodyLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(onClick = { onAnswer(Answer.TAKEN) }, Modifier.weight(1f).testTag("due-med-taken")) { Text(stringResource(R.string.taken)) }
        OutlinedButton(onClick = { onAnswer(Answer.SKIPPED) }, Modifier.weight(1f).testTag("due-med-skip")) { Text(stringResource(R.string.skip)) }
    }
}

/** What screen readers say of the tap, and of whether the note is open. */
@Composable
private fun Modifier.opensNote(isOpen: Boolean, onToggle: () -> Unit): Modifier {
    val label = stringResource(if (isOpen) R.string.hide_note else R.string.show_note)
    val toggle = {
        onToggle()
        true
    }
    return semantics {
        onClick(label, toggle)
        if (isOpen) collapse(action = toggle) else expand(action = toggle)
    }
}

private const val SIZE_CHANGE_MS = 200
private const val HALF_TURN = 180f
