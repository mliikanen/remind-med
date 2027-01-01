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
)

/** What the active reminder, made of every unanswered dose, is doing. */
sealed interface Phase {
    data object Idle : Phase

    data class Ringing(val since: Instant) : Phase

    data class Paused(val until: Instant) : Phase

    data class Snoozed(val until: Instant, val presses: Int, val lastPress: Instant) : Phase
}

/** Everything the alarm must remember. It is saved before anything acts on it, so losing the process loses nothing. */
data class AlarmState(
    /** Doses that haven't come due yet. */
    val planned: List<DoseId> = emptyList(),
    /** Doses that have. The unanswered ones make up the active reminder. */
    val doses: List<Dose> = emptyList(),
    val phase: Phase = Phase.Idle,
    /** How many older reminders became missed when the active one was recovered. */
    val missedReminders: Int = 0,
) {
    val unanswered: List<Dose> get() = doses.filter { it.isUnanswered }
}

/** What to do now: be ringing or quiet, and when to look again. */
data class Outcome(val state: AlarmState, val wakeAt: Instant?) {
    val isRinging: Boolean get() = state.phase is Phase.Ringing
}
