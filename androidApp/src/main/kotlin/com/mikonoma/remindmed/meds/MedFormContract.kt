package com.mikonoma.remindmed.meds

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import java.time.LocalDate

/** Kept when Android ends the process, except for what is worked out from the other meds. */
@Serializable
data class MedFormState(
    /** What the user has entered. Null until the med is known. */
    val draft: MedDraft? = null,
    /** What it was when the form opened. */
    val original: MedDraft? = null,
    val isAskingToDiscard: Boolean = false,
    val hasTriedToSave: Boolean = false,
    @Transient val today: LocalDate? = null,
    /** When each time would ring, by its ID. Null while the days or times don't make sense yet. */
    @Transient val proposals: Map<String, Proposal>? = null,
) : ViewState {
    val hasEdits get() = draft != original

    /** What is missing shows once the user tries to save. */
    val problems get() = if (hasTriedToSave) draft?.problems.orEmpty() else emptySet()
}

sealed interface MedFormIntent : ViewIntent {
    /** The screen is shown, and what Android kept of it is restored. */
    data object Show : MedFormIntent
    data class Change(val draft: MedDraft) : MedFormIntent
    data object Save : MedFormIntent

    /** Asks first if there are edits. */
    data object Leave : MedFormIntent
    data object KeepEditing : MedFormIntent
    data object Discard : MedFormIntent
}

sealed interface MedFormEffect : SideEffect {
    data object Close : MedFormEffect
}
