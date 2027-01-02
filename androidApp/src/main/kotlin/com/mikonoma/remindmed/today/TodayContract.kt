package com.mikonoma.remindmed.today

import com.mikonoma.remindmed.Problem
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.SnoozeIntent
import com.mikonoma.remindmed.meds.DoseGroup
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.sync.AccountState
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import java.time.LocalDate
import java.time.LocalDateTime

data class TodayState(
    /** The active reminder, or one without doses. */
    val reminder: ReminderView,
    /** Null until it is known. */
    val day: Day? = null,
    val problems: List<Problem> = emptyList(),
    /** Whether the need for notifications is explained, before Android asks for them. */
    val isExplainingNotifications: Boolean = false,
    val account: AccountState = AccountState.SignedOut(),
    /** What the selector of other snoozes shows, if it is open. */
    val choosing: SnoozeChoice? = null,
    /** The due doses whose notes are shown. */
    val openNotes: Set<DoseId> = emptySet(),
) : ViewState {
    /** Shown only if there are no meds. */
    val isSignInOffered get() = account is AccountState.SignedOut

    val needsUpdate get() = (account as? AccountState.SignedIn)?.needsUpdate == true
}

data class Day(
    val date: LocalDate,
    val hasMeds: Boolean,
    /** Without the doses that the active reminder asks for. */
    val groups: List<DoseGroup>,
    /** Whether something is still to come today. */
    val hasMore: Boolean,
    /** When the next reminder rings, today or later. */
    val next: LocalDateTime?,
)

sealed interface TodayIntent : ViewIntent {
    /** The user may have changed the phone's settings meanwhile. */
    data object CheckPhone : TodayIntent
    data object AllowNotifications : TodayIntent
    data class Fix(val problem: Problem) : TodayIntent
    data class AnswerDoses(val doses: Set<DoseId>, val answer: Answer) : TodayIntent
    data class ToggleNote(val dose: DoseId) : TodayIntent
    data class Snooze(val intent: SnoozeIntent) : TodayIntent
    data object AddMed : TodayIntent
    data object OpenAccount : TodayIntent
}

sealed interface TodayEffect : SideEffect {
    data object AskForNotifications : TodayEffect
    data class ShowSettings(val problem: Problem) : TodayEffect
    data object ShowMedForm : TodayEffect
    data object ShowAccount : TodayEffect
}
