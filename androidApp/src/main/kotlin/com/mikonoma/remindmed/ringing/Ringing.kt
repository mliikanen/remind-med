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
import com.mikonoma.remindmed.toggled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import org.fuusio.kide.presentation.async
import org.fuusio.kide.presentation.composite
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect
import java.time.Instant

/** [phase] is known at once. [reminder] follows a moment later, once the names have been read. */
data class RingingState(
    val phase: Phase,
    val reminder: ReminderView,
    /** What the user chose on a locked phone. It is recorded once they have unlocked it. */
    val pending: PendingAnswer? = null,
    /** What the selector of other snoozes shows, if it is open. */
    val choosing: SnoozeChoice? = null,
    /** The doses whose notes are shown. */
    val openNotes: Set<DoseId> = emptySet(),
    /** Whose note the user asked for on a locked phone. */
    val pendingNote: DoseId? = null,
) : ViewState {
    val needsUnlocking get() = pending != null || pendingNote != null
}

/** [at] is when the user chose it, not when they have unlocked the phone. */
data class PendingAnswer(val doses: Set<DoseId>, val answer: Answer, val at: Instant)

sealed interface RingingIntent : ViewIntent {
    data class AnswerDoses(val doses: Set<DoseId>, val answer: Answer) : RingingIntent
    data class Snooze(val intent: SnoozeIntent) : RingingIntent

    data class ToggleNote(val dose: DoseId) : RingingIntent

    /** The phone may be locked when it is seen next. */
    data object ScreenLeft : RingingIntent

    /** Android says that the phone is unlocked. */
    data object Unlocked : RingingIntent
    data object UnlockCancelled : RingingIntent
}

/** The screen closes without one, when [RingingState.phase] says so. */
sealed interface RingingEffect : SideEffect {
    data object AskToUnlock : RingingEffect
}

/** Anyone can snooze. Only who can unlock the phone can answer, or read notes. */
class RingingProcessor(private val reminders: Reminders, private val lock: PhoneLock) :
    PresentationProcessor<RingingIntent, RingingState, RingingEffect>(RingingState(reminders.phase, reminders.reminder.value)) {

    init {
        observe("phase", reminders.phases) { phase -> reduce { copy(phase = phase, choosing = choosing.during(phase)) } }
        observe("reminder", reminders.reminder) { reminder ->
            reduce { copy(reminder = reminder, openNotes = openNotes.intersect(reminder.doses)) }
        }
    }

    override suspend fun map(intent: RingingIntent): Action<RingingState, RingingEffect>? = when (intent) {
        is RingingIntent.AnswerDoses -> {
            stopObserving(UNLOCKING)
            if (lock.isLocked()) {
                val pending = PendingAnswer(intent.doses, intent.answer, reminders.now())
                composite(reduce { copy(pending = pending) }, sideEffect { RingingEffect.AskToUnlock })
            } else {
                // Another answer may still be waiting, and the screen stays open while one is.
                composite(async { reminders.answer(intent.doses, intent.answer) }, reduce { copy(pending = null, pendingNote = null) })
            }
        }

        is RingingIntent.ToggleNote -> if (intent.dose !in state.openNotes && lock.isLocked()) {
            composite(reduce { copy(pendingNote = intent.dose) }, sideEffect { RingingEffect.AskToUnlock })
        } else {
            reduce { copy(openNotes = openNotes.toggled(intent.dose)) }
        }

        RingingIntent.ScreenLeft -> reduce { copy(openNotes = emptySet()) }

        RingingIntent.Unlocked -> {
            finishOnceUnlocked()
            null
        }

        RingingIntent.UnlockCancelled -> {
            stopObserving(UNLOCKING)
            reduce { copy(pending = null, pendingNote = null) }
        }

        is RingingIntent.Snooze -> {
            val choice = state.choosing
            composite(reduce { copy(choosing = choosing.after(intent.intent)) }, async { reminders.snooze(intent.intent, choice) })
        }
    }

    /**
     * Android can say that the phone is unlocked a moment before it is, above all after a restart. Snoozing and cancelling go on working
     * meanwhile. If the phone stays locked, what the user asked for is forgotten.
     */
    private fun finishOnceUnlocked() {
        val unlocking = flow {
            emit(withTimeoutOrNull(UNLOCKING_TAKES_MS) { while (lock.isLocked()) delay(CHECK_EVERY_MS) } != null)
        }
        observe(UNLOCKING, unlocking) { isUnlocked ->
            val pending = state.pending
            if (isUnlocked && pending != null) reminders.answer(pending.doses, pending.answer, pending.at)
            reduce { copy(pending = null, pendingNote = null, openNotes = if (isUnlocked) openNotes + setOfNotNull(pendingNote) else openNotes) }
        }
    }

    private companion object {
        const val UNLOCKING = "unlocking"
        const val UNLOCKING_TAKES_MS = 5_000L
        const val CHECK_EVERY_MS = 100L
    }
}
