package com.mikonoma.remindmed.ringing

import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.Phase
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import org.fuusio.kide.presentation.async

/** [phase] is known at once. [reminder] follows a moment later, once the names have been read. */
data class RingingState(val phase: Phase, val reminder: ReminderView) : ViewState

sealed interface RingingIntent : ViewIntent {
    data class AnswerDoses(val doses: Set<DoseId>, val answer: Answer) : RingingIntent
    data object Snooze : RingingIntent
}

/** There are none: the screen closes when [RingingState.phase] says so. */
sealed interface RingingEffect : SideEffect

class RingingProcessor(private val reminders: Reminders) :
    PresentationProcessor<RingingIntent, RingingState, RingingEffect>(RingingState(reminders.phase.value, reminders.reminder.value)) {

    init {
        observe("phase", reminders.phase) { phase -> reduce { copy(phase = phase) } }
        observe("reminder", reminders.reminder) { reminder -> reduce { copy(reminder = reminder) } }
    }

    override suspend fun map(intent: RingingIntent): Action<RingingState, RingingEffect> = when (intent) {
        is RingingIntent.AnswerDoses -> async { reminders.answer(intent.doses, intent.answer) }
        RingingIntent.Snooze -> async { reminders.snooze() }
    }
}
