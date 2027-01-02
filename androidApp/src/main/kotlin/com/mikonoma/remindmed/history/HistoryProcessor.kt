package com.mikonoma.remindmed.history

import com.mikonoma.remindmed.History
import com.mikonoma.remindmed.HistoryMonth
import com.mikonoma.remindmed.sync.Accounts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect
import java.time.YearMonth

class HistoryProcessor(private val history: History, private val accounts: Accounts) :
    PresentationProcessor<HistoryIntent, HistoryState, HistoryEffect>(HistoryState()) {

    private val wanted = MutableStateFlow<YearMonth?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun map(intent: HistoryIntent): Action<HistoryState, HistoryEffect>? = when (intent) {
        HistoryIntent.Show -> {
            // Not earlier: a restored state would replace what was observed by then.
            if (!isObserving(HISTORY)) {
                wanted.value = state.month
                observe(HISTORY, wanted.flatMapLatest(history::month)) { month -> reduce { showing(month) } }
                observe("account", accounts.state) { account -> reduce { copy(account = account) } }
            }
            null
        }

        HistoryIntent.ShowEarlier -> goTo { it.minusMonths(1) }

        HistoryIntent.ShowLater -> goTo { it.plusMonths(1) }

        is HistoryIntent.ShowAs -> reduce { copy(isList = intent.isList) }

        is HistoryIntent.Choose -> reduce {
            if (shown == null || YearMonth.from(intent.day) != shown.month) this else copy(chosen = intent.day.takeIf { it != shown.today })
        }

        HistoryIntent.OpenSettings -> sideEffect { HistoryEffect.ShowSettings }
    }

    /** Only to a month between the first on record and the present one. */
    private fun goTo(step: (YearMonth) -> YearMonth): Action<HistoryState, HistoryEffect>? {
        val shown = state.shown ?: return null
        val present = YearMonth.from(shown.today)
        val month = step(state.month ?: present)
        if (month !in shown.first..present) return null
        val target = month.takeIf { it != present }
        wanted.value = target
        return reduce { copy(month = target) }
    }

    private fun HistoryState.showing(month: HistoryMonth) = copy(
        shown = month,
        entries = month.entries(),
        chosen = when {
            chosen != null && YearMonth.from(chosen) == month.month -> chosen

            // Today.
            month.month == YearMonth.from(month.today) -> null

            else -> month.days.keys.maxOrNull() ?: month.month.atEndOfMonth()
        },
    )

    private companion object {
        const val HISTORY = "history"
    }
}
