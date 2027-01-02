package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.meds.DoseGroup
import com.mikonoma.remindmed.meds.DoseItem
import com.mikonoma.remindmed.meds.DoseState

/** Doses that ring together. [describe] says what became of each. */
@Composable
fun Doses(group: DoseGroup, describe: @Composable (DoseItem) -> String = { stringResource(it.state.label) }) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(timeText(group.rings), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Card(Modifier.fillMaxWidth()) {
            group.doses.forEach { dose ->
                ListItem(
                    supportingContent = { if (dose.amount.isNotEmpty()) Text(dose.amount) },
                    leadingContent = { Icon(painterResource(dose.state.icon), contentDescription = null) },
                    trailingContent = { Text(describe(dose), Modifier.widthIn(max = 144.dp), textAlign = TextAlign.End) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                ) { Text(dose.name) }
            }
        }
    }
}

val DoseState.label get() = when (this) {
    DoseState.UPCOMING -> R.string.state_upcoming
    DoseState.DUE -> R.string.state_due
    DoseState.WAITING -> R.string.state_waiting
    DoseState.TAKEN -> R.string.state_taken
    DoseState.SKIPPED -> R.string.state_skipped
    DoseState.MISSED -> R.string.state_missed
}

private val DoseState.icon get() = when (this) {
    DoseState.TAKEN -> R.drawable.ic_check
    DoseState.SKIPPED, DoseState.MISSED -> R.drawable.ic_close
    DoseState.UPCOMING, DoseState.DUE, DoseState.WAITING -> R.drawable.ic_clock
}
