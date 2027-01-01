package com.mikonoma.remindmed

import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Waiting
import com.mikonoma.remindmed.store.DoseDetails
import java.time.Duration
import java.time.LocalDateTime

data class DueMed(val id: DoseId, val name: String, val amount: String)

/** What the screens and the notification show of the [AlarmState]. */
data class ReminderView(
    /** The doses the active reminder asks for. */
    val doses: Set<DoseId>,
    /** The same doses by name, or null before the phone is first unlocked. */
    val meds: List<DueMed>?,
    val dueAt: LocalDateTime?,
    val phase: Phase,
    val missedReminders: Int,
    /** When the next reminder rings that isn't due yet. */
    val next: LocalDateTime?,
    /** Meds that wait for one taken on its own. */
    val waiting: Waiting,
    val snoozeStep: Duration,
) {
    val isRinging get() = phase is Phase.Ringing
}

fun AlarmState.toView(details: Map<DoseId, DoseDetails>?, next: LocalDateTime?, snoozeStep: Duration): ReminderView {
    val ids = asked.map { it.id }
    return ReminderView(
        doses = ids.toSet(),
        meds = details?.let { ids.map { id -> DueMed(id, details[id]?.name.orEmpty(), details[id]?.amount.orEmpty()) } },
        dueAt = asked.maxOfOrNull { it.rings },
        phase = phase,
        missedReminders = missedReminders,
        next = next,
        waiting = waiting,
        snoozeStep = snoozeStep,
    )
}
