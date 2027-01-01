package com.mikonoma.remindmed.alarm

import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.store.AlarmStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** What the engine needs from Android. */
interface AlarmDevice {
    /** Whether the sound is on, or about to be. */
    val isRinging: Boolean

    /** Replaces the single scheduled wake-up, or removes it. */
    fun schedule(at: Instant?)

    fun startRinging()
}

/**
 * Runs every trigger through the rules, one at a time, and always in this order: save, schedule, then ring or go quiet.
 * Losing the process between any two steps therefore loses no reminder.
 */
class ReminderEngine(
    private val store: AlarmStore,
    private val device: AlarmDevice,
    private val rules: () -> ReminderRules,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
    private val current = MutableStateFlow(store.load(since()))

    /** The saved state. Sound, notification and screens follow it, and stop by themselves when nothing rings. */
    val state: StateFlow<AlarmState> = current.asStateFlow()

    /** Brings everything up to date. Only the scheduled alarm may start the sound ([fromAlarm], design decision 4). */
    fun wake(fromAlarm: Boolean = false) = update(fromAlarm) { it }

    /**
     * Changes schedules. First everything is brought up to date, so that a dose due by now comes due as it was planned. [before] gets
     * the doses that have come due, and runs before the change is saved.
     */
    fun edit(before: (Set<DoseId>) -> Unit = {}, change: ReminderRules.(AlarmState, Instant, ZoneId) -> AlarmState) = update { state ->
        val upToDate = rules().reconcile(state, now(), zone()).state
        before(upToDate.doses.mapTo(mutableSetOf()) { it.id })
        rules().change(upToDate, now(), zone())
    }

    fun answer(doses: Set<DoseId>, answer: Answer) = update { rules().answer(it, doses, answer, now()) }

    fun snooze() = update { rules().snooze(it, now()) }

    /** Ends any ringing and forgets all reminders. */
    @Synchronized
    fun cancelAll() {
        update { AlarmState() }
        store.clear()
    }

    @Synchronized
    private fun update(fromAlarm: Boolean = false, change: (AlarmState) -> AlarmState) {
        val outcome = rules().reconcile(change(current.value), now(), zone())
        store.save(outcome.state)
        val mustStart = outcome.isRinging && !device.isRinging
        device.schedule(if (mustStart && !fromAlarm) now() else outcome.wakeAt)
        if (mustStart && fromAlarm) device.startRinging()
        current.value = outcome.state
    }

    /** From when doses are kept in mind: a little longer than they are looked for. */
    private fun since(): LocalDateTime = LocalDateTime.ofInstant(now(), zone()).minusDays(RECENT_DAYS)

    companion object {
        const val RECENT_DAYS = 33L
    }
}
