package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikonoma.remindmed.HistoryMonth
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.history.HistoryEffect
import com.mikonoma.remindmed.history.HistoryIntent
import com.mikonoma.remindmed.history.HistoryProcessor
import com.mikonoma.remindmed.history.HistoryState
import com.mikonoma.remindmed.meds.DoseItem
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.meds.Words
import org.fuusio.kide.navigation.CollectSideEffects
import java.time.LocalDate

@Composable
fun HistoryScreen(processor: HistoryProcessor, onShowSettings: () -> Unit, navigationBar: @Composable () -> Unit) {
    val state by processor.states.collectAsStateWithLifecycle()
    CollectSideEffects(processor) { effect ->
        when (effect) {
            HistoryEffect.ShowSettings -> onShowSettings()
        }
    }
    LaunchedEffect(processor) { processor.dispatch(HistoryIntent.Show) }
    HistoryContent(state, processor::dispatch, navigationBar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryContent(state: HistoryState, onIntent: (HistoryIntent) -> Unit, navigationBar: @Composable () -> Unit) = Scaffold(
    Modifier.screenTag("history-screen"),
    topBar = {
        LargeTopAppBar(
            title = { Text(stringResource(R.string.history)) },
            actions = { AccountButton(state.account, onClick = { onIntent(HistoryIntent.OpenSettings) }) },
        )
    },
    bottomBar = navigationBar,
) { insets ->
    Column(
        Modifier.verticalScroll(key(state.isList) { rememberScrollState() }).padding(insets).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val shown = state.shown
        if (shown?.hasDoses == true) {
            CalendarOrList(state.isList, onShow = { onIntent(HistoryIntent.ShowAs(it)) })
            MonthSwitcher(shown, onEarlier = { onIntent(HistoryIntent.ShowEarlier) }, onLater = { onIntent(HistoryIntent.ShowLater) })
            if (state.isList) {
                DayList(state.entries, shown.today)
            } else {
                val chosen = state.chosen ?: shown.today
                MonthCalendar(shown, chosen, firstDayOfWeek(), onChoose = { onIntent(HistoryIntent.Choose(it)) })
                DosesOf(chosen, shown)
            }
        } else if (shown != null) {
            Text(stringResource(R.string.no_history), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.no_history_text), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun DosesOf(day: LocalDate, shown: HistoryMonth) {
    Text(dateWithYear(day), style = MaterialTheme.typography.titleLarge)
    val groups = shown.days[day].orEmpty()
    if (groups.isEmpty()) {
        Text(
            stringResource(
                if (day <
                    shown.today
                ) {
                    R.string.no_doses_recorded
                } else {
                    R.string.no_doses
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    val words = rememberWords(shown.today)
    groups.forEach { group -> Doses(group) { outcome(it, words) } }
}

/** What became of [dose], and when the user said so, with the day if it was another. */
@Composable
private fun outcome(dose: DoseItem, words: Words): String {
    val isTaken = dose.state == DoseState.TAKEN
    val answered = dose.answered?.takeIf { isTaken || dose.state == DoseState.SKIPPED } ?: return stringResource(dose.state.label)
    return if (answered.toLocalDate() == dose.id.planned.toLocalDate()) {
        stringResource(if (isTaken) R.string.taken_at else R.string.skipped_at, words.time(answered.toLocalTime()))
    } else {
        stringResource(if (isTaken) R.string.taken_on else R.string.skipped_on, words.moment(answered))
    }
}
