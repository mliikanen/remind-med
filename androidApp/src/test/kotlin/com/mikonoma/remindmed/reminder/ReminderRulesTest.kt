package com.mikonoma.remindmed.reminder

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val HELSINKI = ZoneId.of("Europe/Helsinki")
private val DAY = LocalDate.of(2027, 1, 11)
private val A = MedId("a")
private val B = MedId("b")

private fun dose(med: MedId, time: String, day: LocalDate = DAY) = DoseId(med, LocalDateTime.of(day, LocalTime.parse(time)))

private fun at(time: String, day: LocalDate = DAY, zone: ZoneId = HELSINKI): Instant = LocalDateTime.of(day, LocalTime.parse(time)).atZone(zone).toInstant()

private fun minutes(n: Long) = Duration.ofMinutes(n)

/** A med taken once. */
private fun DoseId.once() = Schedule(med, listOf(DoseTime("$this", planned.toLocalTime())), planned.toLocalDate(), planned.toLocalDate())

/** Drives the rules as the app does, each trigger followed by a reconcile. Here only doses of the same minute are grouped. */
private class Phone(vararg planned: DoseId, var zone: ZoneId = HELSINKI) {
    val rules = ReminderRules(Timing(group = Duration.ZERO))
    var outcome = Outcome(AlarmState(schedules = planned.map { it.once() }), null)
    val state get() = outcome.state
    val rings get() = outcome.isRinging
    val asked get() = state.unanswered.map { it.id }

    fun wake(now: Instant) = apply { outcome = rules.reconcile(state, now, zone) }

    fun answer(now: Instant, answer: Answer, vararg doses: DoseId) = apply {
        outcome = Outcome(rules.answer(state, doses.toSet(), answer, now, zone), null)
        wake(now)
    }

    fun press(now: Instant) = apply {
        outcome = Outcome(rules.snooze(state, now), null)
        wake(now)
    }

    /** Wakes whenever the rules asked to be woken, until [end]. */
    fun runUntil(end: Instant) = apply {
        while (true) {
            val next = outcome.wakeAt?.takeIf { it <= end } ?: break
            wake(next)
        }
    }

    fun status(id: DoseId) = state.doses.single { it.id == id }.status
}

class RingingTest {
    private val a = dose(A, "20:00")
    private val b = dose(B, "20:00")

    @Test
    fun `waits for the due time and then rings`() {
        val phone = Phone(a).wake(at("19:00"))
        assertFalse(phone.rings)
        assertEquals(at("20:00"), phone.outcome.wakeAt)
        assertFalse(phone.wake(at("19:59:59")).rings)
        assertTrue(phone.wake(at("20:00")).rings)
    }

    @Test
    fun `take all ends the reminder`() {
        val phone = Phone(a, b).wake(at("20:00")).answer(at("20:01"), Answer.TAKEN, a, b)
        assertEquals(Outcome(phone.state, null), phone.outcome)
        assertEquals(Phase.Idle, phone.state.phase)
        assertEquals(listOf(DoseStatus.TAKEN, DoseStatus.TAKEN), listOf(phone.status(a), phone.status(b)))
    }

    @Test
    fun `mixed answers are recorded for their own med`() {
        val phone = Phone(a, b).wake(at("20:00")).answer(at("20:01"), Answer.TAKEN, a)
        assertTrue(phone.rings)
        phone.answer(at("20:02"), Answer.SKIPPED, b)
        assertEquals(Phase.Idle, phone.state.phase)
        assertEquals(DoseStatus.TAKEN, phone.status(a))
        assertEquals(DoseStatus.SKIPPED, phone.status(b))
    }

    @Test
    fun `an unanswered reminder rings 5 minutes, pauses 5 and returns`() {
        val phone = Phone(a).wake(at("20:00")).runUntil(at("20:04:59"))
        assertTrue(phone.rings)
        phone.runUntil(at("20:05"))
        assertFalse(phone.rings)
        assertEquals(at("20:10"), phone.outcome.wakeAt)
        assertTrue(phone.runUntil(at("20:10")).rings)
        assertFalse(phone.runUntil(at("20:15")).rings)
        assertTrue(phone.runUntil(at("23:50")).rings)
    }

    @Test
    fun `a returning reminder asks only for what is unanswered`() {
        val phone = Phone(a, b).wake(at("20:00")).answer(at("20:01"), Answer.TAKEN, a).runUntil(at("20:10"))
        assertTrue(phone.rings)
        assertEquals(listOf(b), phone.asked)
    }

    @Test
    fun `overlapping reminders of different meds ring as one`() {
        val later = dose(B, "20:07")
        val phone = Phone(a, later).wake(at("20:00")).runUntil(at("20:07"))
        assertTrue(phone.rings)
        assertEquals(listOf(a, later), phone.asked)
        assertEquals(0, phone.state.missedReminders)
    }

    @Test
    fun `an earlier dose gives way to the next dose of the same med`() {
        val evening = dose(A, "20:00")
        val morning = dose(A, "08:00")
        val phone = Phone(morning, evening).wake(at("08:00")).runUntil(at("20:00"))
        assertEquals(DoseStatus.MISSED, phone.status(morning))
        assertEquals(listOf(evening), phone.asked)
    }

    @Test
    fun `an answer keeps the planned time and the time of the answer`() {
        val phone = Phone(a).wake(at("20:00")).answer(at("20:25"), Answer.TAKEN, a)
        assertEquals(Dose(a, DoseStatus.TAKEN, at("20:25")), phone.state.doses.single())
    }
}

class DoseTest {
    private val dose = Dose(dose(A, "20:00"))

    @Test
    fun `missed never replaces an answer`() {
        val taken = dose.answered(Answer.TAKEN, at("20:01"))
        assertEquals(taken, taken.missed())
    }

    @Test
    fun `an answer replaces missed`() = assertEquals(DoseStatus.TAKEN, dose.missed().answered(Answer.TAKEN, at("21:00")).status)

    @Test
    fun `a given answer stays`() {
        val taken = dose.answered(Answer.TAKEN, at("20:01"))
        assertEquals(taken, taken.answered(Answer.SKIPPED, at("20:02")))
    }
}

class SnoozeTest {
    private val a = dose(A, "20:00")

    private fun ringing() = Phone(a).wake(at("20:00"))

    @Test
    fun `one press snoozes for 10 minutes`() {
        val phone = ringing().press(at("20:01"))
        assertFalse(phone.rings)
        assertEquals(at("20:11"), phone.outcome.wakeAt)
        assertFalse(phone.wake(at("20:10:59")).rings)
        assertTrue(phone.runUntil(at("20:11")).rings)
    }

    @Test
    fun `presses within 3 seconds add up from the latest one`() {
        val phone = ringing().press(at("20:01:00")).press(at("20:01:03")).press(at("20:01:05"))
        assertEquals(at("20:31:05"), phone.outcome.wakeAt)
    }

    @Test
    fun `a press after the window changes nothing`() {
        val phone = ringing().press(at("20:01:00")).press(at("20:01:04"))
        assertEquals(at("20:11:00"), phone.outcome.wakeAt)
    }

    @Test
    fun `the snooze is at most 60 minutes`() {
        val phone = ringing()
        repeat(8) { phone.press(at("20:01") + Duration.ofSeconds(it.toLong())) }
        assertEquals(at("21:01:07"), phone.outcome.wakeAt)
    }

    @Test
    fun `snoozing again never answers a dose`() {
        val phone = ringing().press(at("20:01")).runUntil(at("20:11")).press(at("20:12")).runUntil(at("20:22"))
        assertTrue(phone.rings)
        assertEquals(listOf(a), phone.asked)
    }

    @Test
    fun `a snoozed reminder can be answered early`() {
        val phone = ringing().press(at("20:01")).answer(at("20:05"), Answer.TAKEN, a)
        assertEquals(Phase.Idle, phone.state.phase)
        assertNull(phone.outcome.wakeAt)
    }

    @Test
    fun `a reminder that comes due during a snooze rings at once, with both meds`() {
        val b = dose(B, "20:05")
        val phone = Phone(a, b).wake(at("20:00")).press(at("20:01")).runUntil(at("20:05"))
        assertTrue(phone.rings)
        assertEquals(listOf(a, b), phone.asked)
    }

    @Test
    fun `nothing to snooze without a reminder`() = assertEquals(Phase.Idle, Phone(a).press(at("19:00")).state.phase)
}

class RecoveryTest {
    private val morning = dose(A, "08:00")
    private val noon = dose(B, "13:00")
    private val evening = dose(A, "20:00")

    @Test
    fun `only the most recent of several missed reminders rings`() {
        val phone = Phone(morning, noon, evening).wake(at("07:00")).wake(at("21:30"))
        assertTrue(phone.rings)
        assertEquals(listOf(evening), phone.asked)
        assertEquals(listOf(DoseStatus.MISSED, DoseStatus.MISSED), listOf(phone.status(morning), phone.status(noon)))
        assertEquals(2, phone.state.missedReminders)
    }

    @Test
    fun `all meds of the most recent reminder are asked for`() {
        val alsoEvening = dose(B, "20:00")
        assertEquals(listOf(evening, alsoEvening), Phone(morning, evening, alsoEvening).wake(at("21:30")).asked)
    }

    @Test
    fun `an older reminder is missed even if the latest came due just now`() {
        val phone = Phone(morning, noon).wake(at("13:01"))
        assertEquals(listOf(noon), phone.asked)
        assertEquals(1, phone.state.missedReminders)
    }

    @Test
    fun `a reminder already active gives way to one missed while off`() {
        val phone = Phone(morning, noon).wake(at("08:00")).press(at("08:01")).wake(at("15:00"))
        assertEquals(listOf(noon), phone.asked)
        assertEquals(DoseStatus.MISSED, phone.status(morning))
        assertEquals(1, phone.state.missedReminders)
    }

    @Test
    fun `a snooze that ended while off rings`() {
        val phone = Phone(evening).wake(at("20:00")).press(at("20:01")).wake(at("22:00"))
        assertTrue(phone.rings)
        assertEquals(listOf(evening), phone.asked)
        assertEquals(0, phone.state.missedReminders)
    }

    @Test
    fun `a running snooze is kept`() {
        val phone = Phone(evening).wake(at("20:00")).press(at("20:20")).wake(at("20:25"))
        assertFalse(phone.rings)
        assertEquals(at("20:30"), phone.outcome.wakeAt)
    }

    @Test
    fun `ringing is watched so that a crash is noticed within 2 minutes`() {
        val phone = Phone(evening).wake(at("20:00"))
        assertEquals(at("20:01"), phone.outcome.wakeAt)
        assertTrue(phone.wake(at("20:01")).rings)
    }

    @Test
    fun `the count of missed reminders ends with the reminder`() {
        val phone = Phone(morning, evening).wake(at("21:30")).answer(at("21:31"), Answer.TAKEN, evening)
        assertEquals(0, phone.state.missedReminders)
    }

    @Test
    fun `reconciling again changes nothing, in every phase`() {
        val phones = listOf(
            Phone(evening).wake(at("19:00")) to at("19:00"),
            Phone(morning, noon, evening).wake(at("21:30")) to at("21:30"),
            Phone(evening).wake(at("20:00")).runUntil(at("20:05")) to at("20:05"),
            Phone(evening).wake(at("20:00")).press(at("20:01")) to at("20:01"),
            Phone(evening).wake(at("20:00")).answer(at("20:01"), Answer.SKIPPED, evening) to at("20:01"),
        )
        for ((phone, now) in phones) {
            val before = phone.outcome
            assertEquals(before, phone.wake(now).outcome)
        }
    }
}

class ClockTest {
    private val a = dose(A, "20:00")

    @Test
    fun `a reminder follows local time to another time zone`() {
        val phone = Phone(a).wake(at("12:00"))
        phone.zone = ZoneId.of("America/New_York")
        phone.wake(at("12:30"))
        assertEquals(at("20:00", zone = phone.zone), phone.outcome.wakeAt)
    }

    @Test
    fun `travelling past planned times rings only the newest at once`() {
        val b = dose(B, "21:00")
        val phone = Phone(a, b).wake(at("19:30"))
        phone.zone = ZoneId.of("Asia/Tokyo")
        phone.wake(at("19:31"))
        assertTrue(phone.rings)
        assertEquals(listOf(b), phone.asked)
        assertEquals(DoseStatus.MISSED, phone.status(a))
    }

    @Test
    fun `an answered dose isn't asked for again when travel repeats its time`() {
        val phone = Phone(a).wake(at("20:00")).answer(at("20:01"), Answer.TAKEN, a)
        phone.zone = ZoneId.of("America/New_York")
        assertNull(phone.wake(at("20:02")).outcome.wakeAt)
        assertFalse(phone.wake(at("20:00", zone = phone.zone)).rings)
    }

    @Test
    fun `an answered dose isn't asked for again when the clock moves back`() {
        val phone = Phone(a).wake(at("20:00")).answer(at("20:01"), Answer.TAKEN, a).wake(at("19:30"))
        assertNull(phone.outcome.wakeAt)
        assertFalse(phone.wake(at("20:00")).rings)
    }

    @Test
    fun `an answered dose isn't asked for again when it is planned again`() {
        val phone = Phone(a).wake(at("20:00")).answer(at("20:01"), Answer.TAKEN, a)
        phone.outcome = phone.outcome.copy(state = phone.state.copy(schedules = listOf(a.once(), a.once())))
        assertFalse(phone.wake(at("20:02")).rings)
    }

    @Test
    fun `moving the clock back a day keeps the alarm going`() {
        val dayBefore = DAY.minusDays(1)
        val ringing = Phone(a).wake(at("20:00")).wake(at("20:00", dayBefore))
        assertTrue(ringing.rings)
        val snoozed = Phone(a).wake(at("20:00")).press(at("20:01")).wake(at("20:00", dayBefore))
        assertEquals(at("20:10", dayBefore), snoozed.outcome.wakeAt)
    }

    @Test
    fun `a clock set a month ahead and back costs no reminder`() {
        val daily = Schedule(A, listOf(DoseTime("t", LocalTime.of(20, 0))), DAY)
        val phone = Phone()
        phone.outcome = Outcome(AlarmState(schedules = listOf(daily)), null)
        phone.wake(at("12:00")).wake(at("12:00", DAY.plusDays(30)))
        assertTrue(phone.rings)
        phone.wake(at("12:01"))
        assertFalse(phone.rings)
        assertEquals(at("20:00"), phone.outcome.wakeAt)
        assertTrue(phone.wake(at("20:00")).rings)
    }

    @Test
    fun `a time that daylight saving skips rings an hour later`() {
        val day = LocalDate.of(2027, 3, 28)
        val phone = Phone(dose(A, "03:30", day)).wake(at("01:00", day))
        assertEquals(at("04:30", day), phone.outcome.wakeAt)
    }

    @Test
    fun `a time that daylight saving repeats rings once`() {
        val night = dose(A, "03:30", LocalDate.of(2027, 10, 31))
        val first = night.planned.at(HELSINKI)
        val phone = Phone(night).wake(first).answer(first + minutes(1), Answer.TAKEN, night)
        assertFalse(phone.wake(first + minutes(60)).rings)
    }
}
