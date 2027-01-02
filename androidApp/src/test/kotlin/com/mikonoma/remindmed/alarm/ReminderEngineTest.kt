package com.mikonoma.remindmed.alarm

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.save
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ReminderEngineTest {
    private val dose = DoseId(MedId("a"), LocalDateTime.of(2027, 1, 11, 20, 0))
    private val due = dose.planned.toInstant(ZoneOffset.UTC)
    private var now: Instant = due.minusSeconds(60)
    private val store = AlarmStore(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { AlarmDatabase.Schema.create(it) })

    /** Notes each step together with the phase that was saved by then. */
    private val device = object : AlarmDevice {
        val steps = mutableListOf<String>()
        var scheduled: Instant? = null
        override var isRunning = false
        override var isInCall = false

        override fun schedule(at: Instant?) {
            scheduled = at
            steps += "schedule, saved ${store.load(LocalDateTime.MIN).phase::class.simpleName}"
        }

        override fun start() {
            isRunning = true
            steps += "ring"
        }
    }

    private fun ReminderEngine.plan(dose: DoseId) = edit { state, _, _ ->
        val day = dose.planned.toLocalDate()
        state.copy(schedules = listOf(Schedule(dose.med, listOf(DoseTime("t", dose.planned.toLocalTime())), day, day)))
    }

    private fun engine() = ReminderEngine(store, device, { ReminderRules() }, { now }, { ZoneOffset.UTC })

    @Test
    fun `saves, then schedules, then rings`() {
        val engine = engine().apply { plan(dose) }
        assertEquals(due, device.scheduled)
        device.steps.clear()
        now = due
        engine.wake(fromAlarm = true)
        assertEquals(listOf("schedule, saved Ringing", "ring"), device.steps)
        assertEquals(due.plusSeconds(60), device.scheduled)
    }

    @Test
    fun `two triggers at once cause one ring`() {
        val engine = engine().apply { plan(dose) }
        now = due
        List(8) { thread { engine.wake(fromAlarm = true) } }.forEach { it.join() }
        assertEquals(1, device.steps.count { it == "ring" })
        assertEquals(1, store.load(LocalDateTime.MIN).doses.size)
    }

    @Test
    fun `another trigger than the alarm schedules the alarm at once instead of ringing`() {
        engine().plan(dose)
        now = due.plusSeconds(600)
        engine().wake()
        assertEquals(now, device.scheduled)
        assertEquals(0, device.steps.count { it == "ring" })
    }

    @Test
    fun `during a call what waits for its end is started, once`() {
        engine().plan(dose)
        device.isInCall = true
        now = due
        val engine = engine().apply { wake(fromAlarm = true) }
        assertEquals(Phase.Held, engine.state.value.phase)
        assertEquals(due.plusSeconds(60), device.scheduled)
        device.isInCall = false
        engine.wake()
        assertIs<Phase.Ringing>(engine.state.value.phase)
        assertEquals(1, device.steps.count { it == "ring" })
    }

    @Test
    fun `an edit during a call doesn't start the 2 hours again`() {
        val engine = engine().apply { plan(dose) }
        device.isInCall = true
        now = due
        engine.wake(fromAlarm = true)
        now = due.plusSeconds(600)
        engine.edit { state, _, _ -> state }
        assertEquals(due, engine.state.value.heldSince)
    }

    @Test
    fun `a new process continues from the saved state`() {
        engine().plan(dose)
        now = due
        engine().wake(fromAlarm = true)
        now = due.plusSeconds(5)
        engine().snooze()
        assertIs<Phase.Snoozed>(engine().state.value.phase)
        engine().answer(setOf(dose), Answer.TAKEN)
        assertEquals(Phase.Idle, engine().state.value.phase)
        assertNull(device.scheduled)
    }

    @Test
    fun `an answer is remembered when the app started while the clock was ahead`() {
        engine().plan(dose)
        now = due
        engine().apply { wake() }.answer(setOf(dose), Answer.TAKEN)
        now = due.plus(Duration.ofDays(60))
        val engine = engine().apply { wake() }
        now = due.plusSeconds(60)
        engine.wake()
        assertEquals(listOf(DoseStatus.TAKEN), engine.state.value.doses.map { it.status })
        assertEquals(Phase.Idle, engine.state.value.phase)
    }

    @Test
    fun `a dose that comes due during an edit isn't lost`() {
        now = due.minusMillis(1)
        val engine = engine().apply { plan(dose) }
        val schedule = engine.state.value.schedules.single()
        engine.edit(before = { _, _ -> now = due.plusMillis(20) }) { state, now, zone -> save(state, schedule.copy(end = null), now, zone) }
        engine.wake()
        assertIs<Phase.Ringing>(engine.state.value.phase)
    }

    @Test
    fun `cancelAll ends the reminder and removes the alarm`() {
        val engine = engine().apply { plan(dose) }
        now = due
        engine.wake(fromAlarm = true)
        engine.cancelAll()
        assertEquals(AlarmState(), engine.state.value)
        assertEquals(AlarmState(), store.load(LocalDateTime.MIN))
        assertNull(device.scheduled)
    }
}
