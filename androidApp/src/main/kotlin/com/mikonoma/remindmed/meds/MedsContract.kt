package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import java.time.LocalDate

data class MedsState(
    /** Null until it and the meds are known. */
    val today: LocalDate? = null,
    val meds: List<MedItem> = emptyList(),
    val question: MedQuestion? = null,
) : ViewState

/** What the user is asked before a med is paused or deleted. */
sealed interface MedQuestion {
    val med: MedId
    val name: String

    data class Pause(override val med: MedId, override val name: String, val until: LocalDate = Schedule.UNTIL_FURTHER_NOTICE) : MedQuestion
    data class Delete(override val med: MedId, override val name: String) : MedQuestion
}

sealed interface MedsIntent : ViewIntent {
    data object Add : MedsIntent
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
}
