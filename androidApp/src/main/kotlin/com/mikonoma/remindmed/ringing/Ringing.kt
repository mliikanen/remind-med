package com.mikonoma.remindmed.ringing

import com.mikonoma.remindmed.PhoneLock
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.Reminders
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.SnoozeIntent
import com.mikonoma.remindmed.after
import com.mikonoma.remindmed.during
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.Phase
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import org.fuusio.kide.presentation.async
import org.fuusio.kide.presentation.composite
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

/** [phase] is known at once. [reminder] follows a moment later, once the names have been read. */
data class RingingState(
    val phase: Phase,
    val reminder: ReminderView,
    /** What the user chose on a locked phone. It is recorded once they have unlocked it. */
    val pending: RingingIntent.AnswerDoses? = null,
    /** What the selector of other snoozes shows, if it is open. */
    val choosing: SnoozeChoice? = null,
) : ViewState

sealed interface RingingIntent : ViewIntent {
    data class AnswerDoses(val doses: Set<DoseId>, val answer: Answer) : RingingIntent
    data class Snooze(val intent: SnoozeIntent) : RingingIntent

    /** Android says that the phone is unlocked. */
    data object Unlocked : RingingIntent
    data object UnlockCancelled : RingingIntent
}

/** The screen closes without one, when [RingingState.phase] says so. */
sealed interface RingingEffect : SideEffect {
    data object AskToUnlock : RingingEffect
}

/** Anyone can snooze. Only who can unlock the phone can answer. */
class RingingProcessor(private val reminders: Reminders, private val lock: PhoneLock) :
    PresentationProcessor<RingingIntent, RingingState, RingingEffect>(RingingState(reminders.phase, reminders.reminder.value)) {

    init {
        observe("phase", reminders.phases) { phase -> reduce { copy(phase = phase, choosing = choosing.during(phase)) } }
        observe("reminder", reminders.reminder) { reminder -> reduce { copy(reminder = reminder) } }
    }

    override suspend fun map(intent: RingingIntent): Action<RingingState, RingingEffect> = when (intent) {
        is RingingIntent.AnswerDoses ->
            if (lock.isLocked()) composite(reduce { copy(pending = intent) }, sideEffect { RingingEffect.AskToUnlock }) else record(intent)

        RingingIntent.Unlocked -> recordPending()

        RingingIntent.UnlockCancelled -> reduce { copy(pending = null) }

        is RingingIntent.Snooze -> {
            val choice = state.choosing
            composite(reduce { copy(choosing = choosing.after(intent.intent)) }, async { reminders.snooze(intent.intent, choice) })
        }
    }

    private fun recordPending(): Action<RingingState, RingingEffect> {
        val pending = state.pending
        val forget = reduce<RingingState> { copy(pending = null) }
        return if (pending == null || lock.isLocked()) forget else composite(record(pending), forget)
    }

    private fun record(chosen: RingingIntent.AnswerDoses): Action<RingingState, RingingEffect> = async { reminders.answer(chosen.doses, chosen.answer) }
}
