package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.sync.AccountState
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import java.time.LocalDate

/** The question is kept when Android ends the process. */
@Serializable
data class MedsState(
    /** Null until it and the meds are known. */
    @Transient val today: LocalDate? = null,
    @Transient val meds: List<MedItem> = emptyList(),
    val question: MedQuestion? = null,
    @Transient val account: AccountState = AccountState.SignedOut(),
) : ViewState

/** What the user is asked before a med is paused or deleted. */
@Serializable
sealed interface MedQuestion {
    val med: MedId
    val name: String

    @Serializable
    data class Pause(
        override val med: MedId,
        override val name: String,
        @Serializable(LocalDateSerializer::class) val until: LocalDate = Schedule.UNTIL_FURTHER_NOTICE,
    ) : MedQuestion

    @Serializable
    data class Delete(override val med: MedId, override val name: String) : MedQuestion
}

sealed interface MedsIntent : ViewIntent {
    /** The screen is shown, and what Android kept of it is restored. */
    data object Show : MedsIntent
    data object Add : MedsIntent
    data object OpenSettings : MedsIntent
    data class Open(val med: MedId) : MedsIntent
    data class Resume(val med: MedId) : MedsIntent

    /** Also changes the answer to a question that is already shown. */
    data class Ask(val question: MedQuestion) : MedsIntent
    data object Confirm : MedsIntent
    data object Cancel : MedsIntent
}

sealed interface MedsEffect : SideEffect {
    /** Of a new med if [med] is null. */
    data class ShowForm(val med: MedId?) : MedsEffect
    data object ShowSettings : MedsEffect
}
