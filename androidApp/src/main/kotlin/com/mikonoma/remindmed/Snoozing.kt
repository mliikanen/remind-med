package com.mikonoma.remindmed

import com.mikonoma.remindmed.reminder.LONGEST_SNOOZE
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.SHORTEST_SNOOZE
import java.time.Duration

/** What the user can do about snoozing. The ringing screen and the home screen share it. */
sealed interface SnoozeIntent {
    /** One press of volume up or down. */
    data class Press(val isUp: Boolean) : SnoozeIntent

    data class For(val length: Duration) : SnoozeIntent

    /** Opens the selector of other lengths. */
    data object Choose : SnoozeIntent

    data class PickHours(val hours: Int) : SnoozeIntent

    data class PickMinutes(val minutes: Int) : SnoozeIntent

    data object Confirm : SnoozeIntent

    data object Cancel : SnoozeIntent
}

/** What the selector shows after [intent]. Null is closed. */
fun SnoozeChoice?.after(intent: SnoozeIntent): SnoozeChoice? = when (intent) {
    SnoozeIntent.Choose -> SnoozeChoice()
    is SnoozeIntent.PickHours -> this?.withHours(intent.hours)
    is SnoozeIntent.PickMinutes -> this?.withMinutes(intent.minutes)
    is SnoozeIntent.Press, is SnoozeIntent.For, SnoozeIntent.Confirm, SnoozeIntent.Cancel -> null
}

/** The selector closes with the snooze that it was opened in: when the reminder rings again, or was answered elsewhere. */
fun SnoozeChoice?.during(phase: Phase): SnoozeChoice? = takeIf { phase is Phase.Snoozed }

/** The hours and minutes chosen so far. */
data class SnoozeChoice(val hours: Int = 2, val minutes: Int = 0) {
    val length: Duration get() = Duration.ofHours(hours.toLong()).plusMinutes(minutes.toLong())

    private val isPossible get() = length in SHORTEST_SNOOZE..LONGEST_SNOOZE

    fun canHave(minutes: Int) = copy(minutes = minutes).isPossible

    /** Keeps the minutes if that is possible. */
    fun withHours(hours: Int): SnoozeChoice {
        val kept = copy(hours = hours)
        return if (kept.isPossible) kept else kept.copy(minutes = MINUTES.first { kept.canHave(it) })
    }

    /** Ignores minutes that the hours can't have. */
    fun withMinutes(minutes: Int): SnoozeChoice = if (canHave(minutes)) copy(minutes = minutes) else this

    companion object {
        val HOURS = (0..LONGEST_SNOOZE.toHours().toInt()).toList()
        val MINUTES = (0..59 step SHORTEST_SNOOZE.toMinutes().toInt()).toList()
    }
}
