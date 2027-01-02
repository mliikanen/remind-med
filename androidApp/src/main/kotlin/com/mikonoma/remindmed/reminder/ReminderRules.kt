package com.mikonoma.remindmed.reminder

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** How soon another press must follow to change the snooze. After that its length is settled. */
val SNOOZE_WINDOW: Duration = Duration.ofSeconds(2)

/** What a further press of a volume key adds or takes off. */
val PRESS_STEP: Duration = Duration.ofMinutes(5)

val SHORTEST_SNOOZE: Duration = Duration.ofMinutes(5)
val LONGEST_SNOOZE: Duration = Duration.ofHours(4)

/**
 * All the rules of when a reminder rings (design decision 1). Every trigger ends in [reconcile], which gives the same
 * result however often it runs.
 */
class ReminderRules(private val timing: Timing = Timing()) {

    /** [isInCall] is whether the user is in a call on this phone. */
    fun reconcile(state: AlarmState, now: Instant, zone: ZoneId, isInCall: Boolean): Outcome {
        val corrected = state.copy(
            schedules = state.schedules.map {
                it.corrected(now.local(zone))
            },
            doses = state.doses.filterNot { it.isFromWrongClock(now, zone) }.map { it.waitingFrom(now) },
        )
        val current = corrected.withDueDoses(now, zone, wasSilenced = corrected.wasSilenced(isInCall, timing, now))
        val phase = when {
            current.runningSnooze(now) != null -> current.phase.at(now)

            current.asked.isEmpty() -> Phase.Idle

            // It is over, or all that the user snoozed is answered.
            current.phase is Phase.Snoozed -> Phase.Ringing(now)

            else -> current.phase.at(now)
        }
        val missed = if (current.unanswered.isEmpty()) 0 else current.missedReminders
        val settled = current.copy(phase = phase, missedReminders = missed).heldBy(isInCall, timing.longestHold, now)
        val nextDose = Plan(settled.schedules, timing.group, zone, settled.doses).next(now).firstOrNull()
        return Outcome(settled, listOfNotNull(settled.nextChange(now), settled.waiting.until, nextDose?.rings?.at(zone)).minOrNull())
    }

    /** Records [answer], which the user gave [at] that time, for those of [doses] without a later one. Call [reconcile] afterwards. */
    fun answer(state: AlarmState, doses: Set<DoseId>, answer: Answer, at: Instant, zone: ZoneId, now: Instant = at): AlarmState =
        state.withDoses(state.doses.map { if (it.id in doses) it.answered(answer, at, zone) else it }, now, zone)

    /**
     * Records what was answered on other phones. Of two answers the later counts. A dose that isn't due here yet may have been answered in
     * another time zone. Call [reconcile] afterwards.
     */
    fun takeIn(state: AlarmState, answered: List<Dose>, now: Instant, zone: ZoneId): AlarmState {
        val others = answered.associateBy { it.id }
        val known = state.doses.mapTo(mutableSetOf()) { it.id }
        return state.withDoses(state.doses.map { it.combinedWith(others[it.id]) } + answered.filter { it.id !in known }, now, zone)
    }

    /** Stops asking for [med], which was paused or deleted on another phone. What became of its dose is for that phone to tell. */
    fun stopAsking(state: AlarmState, med: MedId, now: Instant, zone: ZoneId): AlarmState =
        state.withDoses(state.doses.map { if (it.id.med == med) it.missed() else it }, now, zone)

    private fun AlarmState.withDoses(doses: List<Dose>, now: Instant, zone: ZoneId): AlarmState {
        val before = asked.mapTo(mutableSetOf()) { it.id }
        val changed = copy(doses = doses).withWaiting(now, zone)
        // Meds that no longer wait are a new reminder, whatever the one before them was doing. A snooze knows itself when it is over.
        return if (phase is Phase.Snoozed || changed.asked.all { it.id in before }) changed else changed.copy(phase = Phase.Idle)
    }

    /** Snoozes for [length], whatever was set before. Without one it is the usual length, and a running snooze stays. Call [reconcile] afterwards. */
    fun snooze(state: AlarmState, now: Instant, length: Duration? = null): AlarmState {
        val running = state.phase as? Phase.Snoozed
        if (state.phase == Phase.Idle || (running != null && length == null)) return state
        // Only the fake app has a usual length shorter than the shortest snooze.
        val total = (length ?: timing.snoozeStep).coerceIn(minOf(timing.snoozeStep, SHORTEST_SNOOZE), LONGEST_SNOOZE)
        return state.copy(phase = Phase.Snoozed(now + total, total, now, running?.doses.orEmpty() + state.asked.map { it.id }))
    }

    /** A press of volume up or down: the first snoozes, and those that follow soon make it longer or shorter. Call [reconcile] afterwards. */
    fun press(state: AlarmState, now: Instant, isUp: Boolean): AlarmState {
        val running = state.phase as? Phase.Snoozed ?: return snooze(state, now)
        return if (running.acceptsPress(now)) snooze(state, now, if (isUp) running.length + PRESS_STEP else running.length - PRESS_STEP) else state
    }

    /**
     * Adds what came due. After the app couldn't run, or a call or a snooze kept it quiet, it also sorts out what is too old to ring, whether that had
     * rung before or not.
     */
    private fun AlarmState.withDueDoses(now: Instant, zone: ZoneId, wasSilenced: Boolean): AlarmState {
        val due = Plan(schedules, timing.group, zone, doses).due(now)
        if (due.isEmpty() && !wasSilenced) return withWaiting(now, zone)

        // Those due just now overlap, and so do all that were held back by the same wait.
        val notBefore = waitEnd ?: Instant.MIN
        fun ringTime(rings: LocalDateTime) = maxOf(rings.at(zone), notBefore)
        val newest = (due.map { it.rings } + unanswered.map { it.rings }).maxOf(::ringTime)
        val snooze = runningSnooze(now)
        // During a snooze nothing rings yet, so that is sorted out at its end.
        val isRecovering = wasSilenced || (snooze == null && due.any { ringTime(it.rings) + timing.late < now })

        // The newest reminder rings however old it is, and with it only recent ones.
        fun isTooOld(rings: LocalDateTime) = isRecovering && ringTime(rings) < newest && ringTime(rings) + timing.recent < now
        val latestOfMed = due.filterNot { isTooOld(it.rings) }.groupBy({ it.id.med }, { it.id.planned }).mapValues { (_, all) -> all.maxBy { it.at(zone) } }
        val (ringing, passed) = due.partition { latestOfMed[it.id.med] == it.id.planned }
        val replaced = unanswered.filter { it.id.med in latestOfMed || isTooOld(it.rings) }

        val older = doses.map { if (it in replaced) it.missed() else it }
        val added = due.map { planned ->
            val dose = Dose(planned.id, rings = planned.rings, waitAfter = planned.waitAfter)
            if (planned in ringing) dose else dose.missed()
        }
        val missedNow = if (isRecovering) (replaced.map { it.rings } + passed.map { it.rings }).map(::ringTime).distinct().count { it < newest } else 0
        val updated = copy(doses = older + added, missedReminders = missedReminders + missedNow).withWaiting(now, zone)
        return updated.joinedBy(due.mapTo(mutableSetOf()) { it.id }, snooze, now)
    }

    /** Works out what is held back by meds taken on their own (design decision 4). */
    private fun AlarmState.withWaiting(now: Instant, zone: ZoneId): AlarmState {
        val until = waitEnd?.takeIf { it > now }
        val first = unanswered.filter { it.waitAfter != null }.minByOrNull { it.rings.at(zone) }
        val held = when {
            until != null -> unanswered
            first != null -> unanswered - first
            else -> emptyList()
        }
        return copy(waiting = if (held.isEmpty()) Waiting() else Waiting(held.mapTo(mutableSetOf()) { it.id }, until))
    }

    /** Moves the phase on to [now]. The limits matter after the clock was moved back. */
    private fun Phase.at(now: Instant): Phase = when (this) {
        Phase.Idle, Phase.Held -> Phase.Ringing(now)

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
            if (now < until) copy(until = minOf(until, now + length)) else Phase.Ringing(now)
    }

    private fun AlarmState.nextChange(now: Instant): Instant? = when (val phase = phase) {
        Phase.Idle -> null
        is Phase.Ringing -> minOf(phase.since + timing.ring, now + timing.watchdog)
        is Phase.Paused -> phase.until
        is Phase.Snoozed -> phase.until
        Phase.Held -> minOf((heldSince ?: now) + timing.longestHold, now + timing.watchdog)
    }
}

/** The snooze that still keeps the reminder quiet, with those of its doses that are unanswered. */
private fun AlarmState.runningSnooze(now: Instant): Phase.Snoozed? {
    val snooze = phase as? Phase.Snoozed ?: return null
    val open = unanswered.map { it.id }.intersect(snooze.doses)
    return if (now < snooze.until && open.isNotEmpty()) snooze.copy(doses = open) else null
}

/** [new] doses ring at once, unless a [snooze] is running, or they have to wait for a med taken on its own. */
private fun AlarmState.joinedBy(new: Set<DoseId>, snooze: Phase.Snoozed?, now: Instant): AlarmState {
    if (snooze == null) return if (asked.any { it.id in new }) copy(phase = Phase.Ringing(now)) else this
    // The newer dose of a snoozed med takes its place.
    val meds = snooze.doses.mapTo(mutableSetOf()) { it.med }
    return copy(phase = snooze.copy(doses = snooze.doses + new.filter { it.med in meds }))
}

/** Whether another press still changes this snooze. */
fun Phase.Snoozed.acceptsPress(now: Instant): Boolean = now in lastPress..lastPress + SNOOZE_WINDOW

/**
 * After the clock was moved back, a wait counts from [now]: never longer than its full length, and not cut short by a small correction.
 * The time of the answer stays, as phones compare it.
 */
private fun Dose.waitingFrom(now: Instant): Dose {
    val from = waitFrom ?: answeredAt
    return if (waitAfter != null && from != null && from > now) copy(waitFrom = now) else this
}

/**
 * Turns ringing into waiting during a call, until that has lasted too long. From then on nothing waits until the call ends. Nobody
 * notices the end of a call while no reminder is active, so the time is forgotten with the reminder, or it would count in a later call.
 */
private fun AlarmState.heldBy(isInCall: Boolean, longest: Duration, now: Instant): AlarmState {
    if (!isInCall) return copy(heldSince = null)
    val since = heldSince?.let { minOf(it, now) }
    val isTooLong = since != null && since + longest <= now
    return when {
        isTooLong -> copy(heldSince = since)
        phase is Phase.Ringing -> copy(phase = Phase.Held, heldSince = since ?: now)
        else -> copy(heldSince = since.takeIf { asked.isNotEmpty() })
    }
}

/** Whether the reminder should have been ringing meanwhile, but the app wasn't running, or a call or a snooze has kept it quiet until now. */
private fun AlarmState.wasSilenced(isInCall: Boolean, timing: Timing, now: Instant): Boolean = unanswered.isNotEmpty() && when (val phase = phase) {
    Phase.Idle -> false
    is Phase.Ringing -> phase.since + timing.ring + timing.late < now
    is Phase.Paused -> phase.until + timing.late < now
    is Phase.Snoozed -> phase.until <= now
    Phase.Held -> !isInCall || (heldSince ?: now) + timing.longestHold <= now
}

private val FARTHEST_TRAVEL: Duration = Duration.ofHours(26)

/**
 * Whether the dose came due only because the clock was ahead. One that was missed then must still ring at its time. One that is being
 * asked for stays, unless it is days away: travel to the west also makes a due dose lie ahead.
 */
private fun Dose.isFromWrongClock(now: Instant, zone: ZoneId) = when (status) {
    DoseStatus.MISSED -> rings.at(zone) > now
    DoseStatus.UNANSWERED -> rings.at(zone) > now + FARTHEST_TRAVEL
    DoseStatus.TAKEN, DoseStatus.SKIPPED -> false
}
