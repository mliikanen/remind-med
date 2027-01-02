package com.mikonoma.remindmed

import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Waiting
import com.mikonoma.remindmed.reminder.isRingingOrHeld
import com.mikonoma.remindmed.store.DoseDetails
import java.time.Duration
import java.time.LocalDate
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
    /** Meds that wait for one taken on its own. */
    val waiting: Waiting,
    val snoozeStep: Duration,
    /** The day when this was worked out. */
    val today: LocalDate,
) {
    /** While it is quiet, it can only be answered. */
    val canSnooze get() = phase.isRingingOrHeld
}

fun AlarmState.toView(details: Map<DoseId, DoseDetails>?, snoozeStep: Duration, today: LocalDate): ReminderView {
    val ids = asked.map { it.id }
    return ReminderView(
        doses = ids.toSet(),
        meds = details?.let { ids.map { id -> DueMed(id, details[id]?.name.orEmpty(), details[id]?.amount.orEmpty()) } },
        dueAt = asked.maxOfOrNull { it.rings },
        phase = phase,
        missedReminders = missedReminders,
        // During a snooze they don't ring before its end either.
        waiting = (phase as? Phase.Snoozed)?.let { snooze -> waiting.copy(until = waiting.until?.let { maxOf(it, snooze.until) }) } ?: waiting,
        snoozeStep = snoozeStep,
        today = today,
    )
}
