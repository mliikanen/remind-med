package com.mikonoma.remindmed.history

import com.mikonoma.remindmed.HistoryMonth
import com.mikonoma.remindmed.meds.DoseGroup
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.meds.LocalDateSerializer
import com.mikonoma.remindmed.meds.YearMonthSerializer
import com.mikonoma.remindmed.sync.AccountState
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import java.time.LocalDate
import java.time.YearMonth

/** The month, the day and the choice between calendar and list are kept when Android ends the process. */
@Serializable
data class HistoryState(
    /** The month that the user went to. Null is the present one, whichever that is. */
    @Serializable(YearMonthSerializer::class) val month: YearMonth? = null,
    /** Null is today, whichever day that is. */
    @Serializable(LocalDateSerializer::class) val chosen: LocalDate? = null,
    /** Whether the days are a list, and not a calendar. */
    val isList: Boolean = false,
    /** Null until it is known. While another month is read, it is still the one before. */
    @Transient val shown: HistoryMonth? = null,
    /** The same month as a list of days. */
    @Transient val entries: List<HistoryEntry> = emptyList(),
    @Transient val account: AccountState = AccountState.SignedOut(),
) : ViewState

/** How many of a day's doses are taken. */
data class Taken(val count: Int, val all: Int) {
    /** How much of the day's circle is filled. Any part is a half. */
    val part: Float get() = when (count) {
        0 -> 0f
        all -> 1f
        else -> HALF
    }

    private companion object {
        const val HALF = 0.5f
    }
}

fun List<DoseGroup>.taken(): Taken = flatMap { it.doses }.run { Taken(count { it.state == DoseState.TAKEN }, size) }

sealed interface HistoryIntent : ViewIntent {
    /** The screen is shown, and what Android kept of it is restored. */
    data object Show : HistoryIntent
    data object ShowEarlier : HistoryIntent
    data object ShowLater : HistoryIntent
    data class ShowAs(val isList: Boolean) : HistoryIntent
    data class Choose(val day: LocalDate) : HistoryIntent
    data object OpenSettings : HistoryIntent
}

sealed interface HistoryEffect : SideEffect {
    data object ShowSettings : HistoryEffect
}
