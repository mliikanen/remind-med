package com.mikonoma.remindmed.reminder

import java.time.Duration
import java.time.Instant

/** The lengths the alarm works with. Only the `fake` app changes them. */
@Suppress("MagicNumber") // The parameters are the names of these numbers.
data class Timing(
    val ring: Duration = Duration.ofMinutes(5),
    val pause: Duration = Duration.ofMinutes(5),
    val snoozeStep: Duration = Duration.ofMinutes(10),
    val watchdog: Duration = Duration.ofMinutes(1),
    /** A reminder first seen later than this after its due time came due while the app couldn't run. */
    val late: Duration = Duration.ofMinutes(3),
    /** Meds planned this close after the first one ring together with it. */
    val group: Duration = Duration.ofMinutes(30),
    /** Of the reminders that came due while the app couldn't run, those within this ring together with the newest. */
    val recent: Duration = Duration.ofHours(12),
    /** How long a call can keep reminders quiet. */
    val longestHold: Duration = Duration.ofHours(2),
)

/** What the active reminder, made of every unanswered dose, is doing. */
sealed interface Phase {
    data object Idle : Phase

    data class Ringing(val since: Instant) : Phase

    data class Paused(val until: Instant) : Phase

    /** It lasts while any of [doses] is unanswered: those that the user snoozed. What comes due meanwhile waits for its end. */
    data class Snoozed(val until: Instant, val length: Duration, val lastPress: Instant, val doses: Set<DoseId>) : Phase

    /** It would ring, but waits quietly for a call to end. */
    data object Held : Phase
}

/** Whether the alarm's service runs, as it also listens for the end of a call. */
val Phase.isRingingOrHeld: Boolean get() = this is Phase.Ringing || this == Phase.Held

/** Everything the alarm must remember. It is saved before anything acts on it, so losing the process loses nothing. */
data class AlarmState(
    val schedules: List<Schedule> = emptyList(),
    /** Doses that have come due. The unanswered ones that aren't held back make up the active reminder. */
    val doses: List<Dose> = emptyList(),
    val phase: Phase = Phase.Idle,
    /** How many older reminders became missed when the active one was recovered. */
    val missedReminders: Int = 0,
    /** When a reminder first had to wait for the call that is going on, if one did. */
    val heldSince: Instant? = null,
    /** What waits for a med taken on its own. Worked out anew each time, and not saved. */
    val waiting: Waiting = Waiting(),
) {
    val unanswered: List<Dose> get() = doses.filter { it.isUnanswered }

    /** The doses the active reminder asks for. */
    val asked: List<Dose> get() = unanswered.filter { it.id !in waiting.doses }

    /** When the wait after the last med taken on its own ends or ended. Nothing rings before that. */
    val waitEnd: Instant? get() = doses.mapNotNull { it.waitEnd }.maxOrNull()
}

/** Doses held back, and until when. That is unknown while the med they wait for is unanswered. */
data class Waiting(val doses: Set<DoseId> = emptySet(), val until: Instant? = null)

/** What to do now: be ringing or quiet, and when to look again. */
data class Outcome(val state: AlarmState, val wakeAt: Instant?)
