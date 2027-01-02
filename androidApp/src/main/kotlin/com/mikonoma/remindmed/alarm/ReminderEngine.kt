package com.mikonoma.remindmed.alarm

import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.Received
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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
    private val now: () -> Instant,
    private val zone: () -> ZoneId,
) {
    /** From when on recorded doses are in the state. */
    private var loadedSince = since(now(), zone())
    private val current = MutableStateFlow(store.load(loadedSince))

    /** The saved state. Sound, notification and screens follow it, and stop by themselves when nothing rings. */
    val state: StateFlow<AlarmState> = current.asStateFlow()

    /** Brings everything up to date. Only the scheduled alarm may start the sound ([fromAlarm], design decision 4). */
    fun wake(fromAlarm: Boolean = false) = update(fromAlarm) { state, _, _ -> state }

    /**
     * Changes schedules. First everything is brought up to date, so that a dose due by now comes due as it was planned. [before] gets
     * that state and the local time, and runs before the change is saved.
     */
    fun edit(before: (AlarmState, LocalDateTime) -> Unit = { _, _ -> }, change: ReminderRules.(AlarmState, Instant, ZoneId) -> AlarmState) =
        edit(Received(), before, change)

    /** The same for a change that was [received] from the account. */
    fun edit(received: Received, before: (AlarmState, LocalDateTime) -> Unit, change: ReminderRules.(AlarmState, Instant, ZoneId) -> AlarmState) =
        update(received = received) { state, now, zone ->
            val upToDate = rules().reconcile(state, now, zone).state
            before(upToDate, now.local(zone))
            rules().change(upToDate, now, zone)
        }

    fun answer(doses: Set<DoseId>, answer: Answer) = update { state, now, zone -> rules().answer(state, doses, answer, now, zone) }

    /** Every dose of [med] on record that was planned until [until], also those too old for [state]. */
    @Synchronized
    fun dosesOf(med: MedId, until: LocalDateTime): List<DoseId> = store.dosesOf(med, until)

    @Synchronized
    fun recorded(dose: DoseId): Dose? = store.recorded(dose)

    fun snooze() = update { state, now, _ -> rules().snooze(state, now) }

    /** From when on doses are in the [state]. */
    val keptSince: LocalDateTime @Synchronized get() = loadedSince

    /** Ends any ringing and forgets all reminders, unless [mayCancel] says no. Nothing is answered or edited between its answer and the end. */
    @Synchronized
    fun cancelAll(mayCancel: () -> Boolean = { true }): Boolean {
        if (!mayCancel()) return false
        // As if received, as it isn't a change for other phones.
        val all = current.value.run { Received(schedules.mapTo(mutableSetOf()) { it.med }, doses.mapTo(mutableSetOf()) { it.id }) }
        update(received = all) { _, _, _ -> AlarmState() }
        store.clear()
        return true
    }

    @Synchronized
    private fun update(fromAlarm: Boolean = false, received: Received = Received(), change: (AlarmState, Instant, ZoneId) -> AlarmState) {
        // One moment for all steps: a dose that came due between them would be lost.
        // As precise as it is stored, here and in the account: otherwise phones could disagree on which of two changes is later.
        val now = now().truncatedTo(ChronoUnit.MILLIS)
        val zone = zone()
        val outcome = rules().reconcile(change(latest(now, zone), now, zone), now, zone)
        store.save(outcome.state, now, received)
        val mustStart = outcome.isRinging && !device.isRinging
        device.schedule(if (mustStart && !fromAlarm) now else outcome.wakeAt)
        if (mustStart && fromAlarm) device.startRinging()
        current.value = outcome.state
    }

    /** The current state. After the clock was moved back, older doses are needed too, or they would come due again. */
    private fun latest(now: Instant, zone: ZoneId): AlarmState {
        val since = since(now, zone)
        if (since >= loadedSince) return current.value
        loadedSince = since
        return store.load(since)
    }

    /** From when doses are kept in mind: a little longer than they are looked for. */
    private fun since(now: Instant, zone: ZoneId) = now.local(zone).minusDays(RECENT_DAYS)

    companion object {
        private const val RECENT_DAYS = 33L
    }
}
