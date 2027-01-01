package com.mikonoma.remindmed.reminder

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** How soon another press must follow to add to the snooze. */
val SNOOZE_WINDOW: Duration = Duration.ofSeconds(3)

const val MAX_SNOOZE_PRESSES = 6

/**
 * All the rules of when a reminder rings (design decision 1). Every trigger ends in [reconcile], which gives the same
 * result however often it runs.
 */
class ReminderRules(private val timing: Timing = Timing()) {

    fun reconcile(state: AlarmState, now: Instant, zone: ZoneId): Outcome {
        val current = state.withDueDoses(now, zone)
        val phase = if (current.unanswered.isEmpty()) Phase.Idle else current.phase.at(now)
        val settled = current.copy(phase = phase, missedReminders = if (phase == Phase.Idle) 0 else current.missedReminders)
        return Outcome(settled, listOfNotNull(phase.nextChange(now), settled.planned.minOfOrNull { it.dueAt(zone) }).minOrNull())
    }

    /** Records [answer] for those of [doses] that take one. Call [reconcile] afterwards. */
    fun answer(state: AlarmState, doses: Set<DoseId>, answer: Answer, at: Instant): AlarmState =
        state.copy(doses = state.doses.map { if (it.id in doses) it.answered(answer, at) else it })

    /** One press of a volume key or a snooze button. Call [reconcile] afterwards. */
    fun snooze(state: AlarmState, now: Instant): AlarmState {
        val presses = when (val phase = state.phase) {
            Phase.Idle -> return state
            is Phase.Ringing, is Phase.Paused -> 1
            is Phase.Snoozed -> if (phase.acceptsPress(now)) minOf(phase.presses + 1, MAX_SNOOZE_PRESSES) else return state
        }
        return state.copy(phase = Phase.Snoozed(now + timing.snoozeStep.multipliedBy(presses.toLong()), presses, now))
    }

    private fun AlarmState.withDueDoses(now: Instant, zone: ZoneId): AlarmState {
        val known = doses.mapTo(mutableSetOf()) { it.id }
        val (due, upcoming) = planned.distinct().filter { it !in known }.partition { it.dueAt(zone) <= now }
        if (due.isEmpty()) return copy(planned = upcoming)

        val newest = due.maxOf { it.planned }
        val wasDown = due.any { it.isLate(now, zone) }
        // Of the reminders that came due while the app couldn't run, only the newest rings. Those due just now overlap.
        val (ringing, tooOld) = due.partition { it.planned == newest || !it.isLate(now, zone) }
        val ringingMeds = ringing.associate { it.med to ringing.filter { other -> other.med == it.med }.maxOf { dose -> dose.planned } }

        val older = doses.map { if (wasDown || it.id.med in ringingMeds) it.missed() else it }
        val added = due.sortedBy { it.planned }.map { id ->
            Dose(id).let { if (id in tooOld || ringingMeds[id.med] != id.planned) it.missed() else it }
        }
        val missedNow = if (wasDown) (unanswered.map { it.id.planned } + tooOld.map { it.planned }).distinct().size else 0
        return copy(
            planned = upcoming,
            doses = older + added,
            phase = Phase.Ringing(now),
            missedReminders = missedReminders + missedNow,
        )
    }

    /** Moves the phase on to [now]. The limits matter after the clock was moved back. */
    private fun Phase.at(now: Instant): Phase = when (this) {
        Phase.Idle -> Phase.Ringing(now)

        is Phase.Ringing -> {
            val start = minOf(since, now)
            val quietUntil = start + timing.ring + timing.pause
            if (now < start + timing.ring) {
                Phase.Ringing(start)
            } else if (now < quietUntil) {
                Phase.Paused(quietUntil)
            } else {
                Phase.Ringing(now)
            }
        }

        is Phase.Paused -> if (now < until) Phase.Paused(minOf(until, now + timing.pause)) else Phase.Ringing(now)

        is Phase.Snoozed ->
            if (now < until) copy(until = minOf(until, now + timing.snoozeStep.multipliedBy(presses.toLong()))) else Phase.Ringing(now)
    }

    private fun Phase.nextChange(now: Instant): Instant? = when (this) {
        Phase.Idle -> null
        is Phase.Ringing -> minOf(since + timing.ring, now + timing.watchdog)
        is Phase.Paused -> until
        is Phase.Snoozed -> until
    }

    private fun DoseId.isLate(now: Instant, zone: ZoneId) = dueAt(zone) + timing.late < now
}

/** Whether another press still adds to this snooze. */
fun Phase.Snoozed.acceptsPress(now: Instant): Boolean = now in lastPress..lastPress + SNOOZE_WINDOW

/** When this dose comes due in [zone]. A time that daylight saving skips moves forward, and one it repeats counts once. */
fun DoseId.dueAt(zone: ZoneId): Instant = planned.atZone(zone).toInstant()
