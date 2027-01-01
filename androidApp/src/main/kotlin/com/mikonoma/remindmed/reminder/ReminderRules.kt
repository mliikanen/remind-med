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
        val corrected = state.copy(schedules = state.schedules.map { it.corrected(now) }, doses = state.doses.filterNot { it.isFromWrongClock(now, zone) })
        val plan = Plan(corrected.schedules, timing.group, zone)
        val current = corrected.withDueDoses(plan, now, zone)
        val phase = if (current.asked.isEmpty()) Phase.Idle else current.phase.at(now)
        val missed = if (current.unanswered.isEmpty()) 0 else current.missedReminders
        val settled = current.copy(phase = phase, missedReminders = missed)
        val nextDose = plan.next(now, settled.doses.mapTo(mutableSetOf()) { it.id }).firstOrNull()
        return Outcome(settled, listOfNotNull(phase.nextChange(now), settled.waiting.until, nextDose?.rings?.at(zone)).minOrNull())
    }

    /** Records [answer] for those of [doses] that take one. Call [reconcile] afterwards. */
    fun answer(state: AlarmState, doses: Set<DoseId>, answer: Answer, at: Instant): AlarmState {
        val asked = state.asked.mapTo(mutableSetOf()) { it.id }
        val answered = state.copy(doses = state.doses.map { if (it.id in doses) it.answered(answer, at) else it }).withWaiting(at)
        // Meds that no longer wait are a new reminder, whatever the one before them was doing.
        return if (answered.asked.all { it.id in asked }) answered else answered.copy(phase = Phase.Idle)
    }

    /** One press of a volume key or a snooze button. Call [reconcile] afterwards. */
    fun snooze(state: AlarmState, now: Instant): AlarmState {
        val presses = when (val phase = state.phase) {
            Phase.Idle -> return state
            is Phase.Ringing, is Phase.Paused -> 1
            is Phase.Snoozed -> if (phase.acceptsPress(now)) minOf(phase.presses + 1, MAX_SNOOZE_PRESSES) else return state
        }
        return state.copy(phase = Phase.Snoozed(now + timing.snoozeStep.multipliedBy(presses.toLong()), presses, now))
    }

    private fun AlarmState.withDueDoses(plan: Plan, now: Instant, zone: ZoneId): AlarmState {
        val known = doses.mapTo(mutableSetOf()) { it.id }
        val due = plan.due(now).filter { it.id !in known }
        if (due.isEmpty()) return withWaiting(now)

        val newest = due.maxOf { it.rings }
        val wasDown = due.any { it.isLate(now, zone) }
        // Of the reminders that came due while the app couldn't run, only the newest rings. Those due just now overlap.
        val (ringing, tooOld) = due.partition { it.rings == newest || !it.isLate(now, zone) }
        val latestOfMed = ringing.groupBy({ it.id.med }, { it.id.planned }).mapValues { (_, planned) -> planned.max() }

        val older = doses.map { if (wasDown || it.id.med in latestOfMed) it.missed() else it }
        val added = due.map { planned ->
            val dose = Dose(planned.id, rings = planned.rings, waitAfter = planned.waitAfter)
            if (planned in tooOld || latestOfMed[planned.id.med] != planned.id.planned) dose.missed() else dose
        }
        val missedNow = if (wasDown) (unanswered.map { it.rings } + tooOld.map { it.rings }).distinct().size else 0
        val updated = copy(doses = older + added, missedReminders = missedReminders + missedNow).withWaiting(now)
        // A dose that has to wait doesn't disturb the reminder it waits for.
        return if (updated.asked.any { it.id !in known }) updated.copy(phase = Phase.Ringing(now)) else updated
    }

    /** Works out what is held back by meds taken on their own (design decision 4). */
    private fun AlarmState.withWaiting(now: Instant): AlarmState {
        val until = doses.filter { it.status == DoseStatus.TAKEN && it.waitAfter != null }
            // An answer from the future was given before the clock moved back. It would hold the others for too long.
            .mapNotNull { dose -> dose.answeredAt?.takeIf { it <= now }?.plus(dose.waitAfter) }
            .filter { it > now }
            .maxOrNull()
        val first = unanswered.filter { it.waitAfter != null }.minByOrNull { it.rings }
        val held = when {
            until != null -> unanswered
            first != null -> unanswered - first
            else -> emptyList()
        }
        return copy(waiting = if (held.isEmpty()) Waiting() else Waiting(held.mapTo(mutableSetOf()) { it.id }, until))
    }

    /**
     * Whether the dose came due only because the clock was ahead. One that was missed then must still ring at its time. One that is being
     * asked for stays, unless it is days away: travel to the west also makes a due dose lie ahead.
     */
    private fun Dose.isFromWrongClock(now: Instant, zone: ZoneId) = when (status) {
        DoseStatus.MISSED -> rings.at(zone) > now
        DoseStatus.UNANSWERED -> rings.at(zone) > now + FARTHEST_TRAVEL
        DoseStatus.TAKEN, DoseStatus.SKIPPED -> false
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

    private fun PlannedDose.isLate(now: Instant, zone: ZoneId) = rings.at(zone) + timing.late < now

    private companion object {
        val FARTHEST_TRAVEL: Duration = Duration.ofHours(26)
    }
}

/** Whether another press still adds to this snooze. */
fun Phase.Snoozed.acceptsPress(now: Instant): Boolean = now in lastPress..lastPress + SNOOZE_WINDOW
