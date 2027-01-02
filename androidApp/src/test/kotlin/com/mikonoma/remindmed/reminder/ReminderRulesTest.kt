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
import kotlin.test.assertIs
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
    val rings get() = state.phase is Phase.Ringing
    var isInCall = false
    val asked get() = state.unanswered.map { it.id }

    fun wake(now: Instant) = apply { outcome = rules.reconcile(state, now, zone, isInCall) }

    fun answer(now: Instant, answer: Answer, vararg doses: DoseId) = apply {
        outcome = Outcome(rules.answer(state, doses.toSet(), answer, now, zone), null)
        wake(now)
    }

    fun press(now: Instant, isUp: Boolean = true) = apply {
        outcome = Outcome(rules.press(state, now, isUp), null)
        wake(now)
    }

    fun snooze(now: Instant, length: Duration?) = apply {
        outcome = Outcome(rules.snooze(state, now, length), null)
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
        assertEquals(Dose(a, DoseStatus.TAKEN, at("20:25"), answeredZone = HELSINKI), phone.state.doses.single())
    }
}

class DoseTest {
    private val dose = Dose(dose(A, "20:00"))

    @Test
    fun `missed never replaces an answer`() {
        val taken = dose.answered(Answer.TAKEN, at("20:01"), HELSINKI)
        assertEquals(taken, taken.missed())
    }

    @Test
    fun `an answer has the time zone of the phone that gave it`() {
        val phone = Phone(dose.id, zone = ZoneId.of("Asia/Tokyo")).wake(at("20:00")).answer(at("20:01"), Answer.TAKEN, dose.id)
        assertEquals(ZoneId.of("Asia/Tokyo"), phone.state.doses.single().answeredZone)
        val later = dose.answered(Answer.SKIPPED, at("20:02"), HELSINKI)
        assertEquals(later, phone.state.doses.single().combinedWith(later))
    }

    @Test
    fun `an answer replaces missed`() = assertEquals(DoseStatus.TAKEN, dose.missed().answered(Answer.TAKEN, at("21:00"), HELSINKI).status)

    @Test
    fun `only an answer given later replaces another`() {
        val taken = dose.answered(Answer.TAKEN, at("20:02"), HELSINKI)
        assertEquals(taken, taken.answered(Answer.SKIPPED, at("20:01"), HELSINKI))
        assertEquals(taken, taken.answered(Answer.SKIPPED, at("20:02"), HELSINKI))
        assertEquals(DoseStatus.SKIPPED, taken.answered(Answer.SKIPPED, at("20:03"), HELSINKI).status)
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

    private fun press(vararg isUp: Boolean) = ringing().also { phone ->
        isUp.forEachIndexed { i, up -> phone.press(at("20:01") + Duration.ofMillis(1900L * i), up) }
    }

    private fun Phone.length() = assertIs<Phase.Snoozed>(state.phase).length

    @Test
    fun `either key starts with 10 minutes, then up adds 5 and down takes off 5`() {
        val (up, down) = true to false
        assertEquals(minutes(10), press(down).length())
        assertEquals(minutes(20), press(up, up, up).length())
        assertEquals(minutes(5), press(up, down).length())
        assertEquals(minutes(20), press(up, up, up, up, down).length())
    }

    @Test
    fun `the snooze counts from the latest press`() = assertEquals(at("20:16:02"), ringing().press(at("20:01")).press(at("20:01:02")).outcome.wakeAt)

    @Test
    fun `a press after the window changes nothing`() {
        val phone = ringing().press(at("20:01:00")).press(at("20:01:02").plusMillis(1))
        assertEquals(at("20:11:00"), phone.outcome.wakeAt)
    }

    @Test
    fun `presses stay between 5 minutes and 4 hours, and never end the snooze`() {
        assertEquals(minutes(5), press(*BooleanArray(5)).length())
        assertEquals(minutes(240), press(*BooleanArray(60) { true }).length())
    }

    @Test
    fun `the power button keeps the snooze that was just set`() {
        val phone = press(true, true)
        assertEquals(phone.outcome, phone.snooze(at("20:01:03"), null).outcome)
    }

    @Test
    fun `a chosen length counts from the choice, whatever was set before`() {
        for (length in listOf<Long>(5, 30, 60, 150, 240)) {
            assertEquals(at("20:01") + minutes(length), ringing().snooze(at("20:01"), minutes(length)).outcome.wakeAt)
            assertEquals(at("20:05") + minutes(length), ringing().press(at("20:01")).snooze(at("20:05"), minutes(length)).outcome.wakeAt)
        }
    }

    @Test
    fun `a chosen length is at least 5 minutes and at most 4 hours`() {
        assertEquals(at("20:05"), ringing().snooze(at("20:00"), Duration.ZERO).outcome.wakeAt)
        assertEquals(at("00:00", DAY.plusDays(1)), ringing().snooze(at("20:00"), minutes(300)).outcome.wakeAt)
    }

    @Test
    fun `a press changes a length that was just chosen`() {
        val press = at("20:00:02")
        assertEquals(press + minutes(35), ringing().snooze(at("20:00"), minutes(30)).press(press).outcome.wakeAt)
        assertEquals(press + minutes(115), ringing().snooze(at("20:00"), minutes(120)).press(press, isUp = false).outcome.wakeAt)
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
    fun `what comes due during a snooze waits for its end, and rings with it`() {
        val b = dose(B, "20:05")
        val c = dose(MedId("c"), "20:09")
        val phone = Phone(a, b, c).wake(at("20:00")).press(at("20:01")).runUntil(at("20:10:59"))
        assertIs<Phase.Snoozed>(phone.state.phase)
        assertEquals(listOf(a, b, c), phone.asked)
        assertEquals(at("20:11"), phone.outcome.wakeAt)
        assertTrue(phone.runUntil(at("20:11")).rings)
        assertEquals(listOf(a, b, c), phone.asked)
    }

    @Test
    fun `once all snoozed meds are answered, what came due meanwhile rings at once`() {
        val b = dose(B, "20:05")
        val alsoA = dose(MedId("c"), "20:00")
        val phone = Phone(a, alsoA, b).wake(at("20:00")).press(at("20:01")).runUntil(at("20:06")).answer(at("20:07"), Answer.TAKEN, a)
        assertFalse(phone.rings)
        assertTrue(phone.answer(at("20:08"), Answer.SKIPPED, alsoA).rings)
        assertEquals(listOf(b), phone.asked)
    }

    @Test
    fun `what came due during the snooze can be answered early`() {
        val b = dose(B, "20:05")
        val phone = Phone(a, b).wake(at("20:00")).press(at("20:01")).runUntil(at("20:06")).answer(at("20:07"), Answer.TAKEN, b)
        assertFalse(phone.rings)
        assertEquals(at("20:11"), phone.outcome.wakeAt)
    }

    @Test
    fun `the next dose of a snoozed med takes its place and waits too`() {
        val next = dose(A, "20:05")
        val b = dose(B, "20:07")
        val phone = Phone(a, next, b).wake(at("20:00")).press(at("20:01")).runUntil(at("20:08"))
        assertFalse(phone.rings)
        assertEquals(DoseStatus.MISSED, phone.status(a))
        assertEquals(listOf(next, b), phone.runUntil(at("20:11")).asked)
        assertTrue(phone.rings)
    }

    @Test
    fun `a new snooze is for all that rang after the first`() {
        val b = dose(B, "20:05")
        val phone = Phone(a, b).wake(at("20:00")).press(at("20:01")).runUntil(at("20:11")).press(at("20:12")).answer(at("20:13"), Answer.TAKEN, a)
        assertFalse(phone.rings)
        assertEquals(at("20:22"), phone.outcome.wakeAt)
    }

    @Test
    fun `turned off during a snooze, what came due meanwhile joins it`() {
        val b = dose(B, "20:02")
        val phone = Phone(a, b).wake(at("20:00")).press(at("20:01")).wake(at("20:09"))
        assertFalse(phone.rings)
        assertEquals(at("20:11"), phone.outcome.wakeAt)
        assertEquals(listOf(a, b), phone.runUntil(at("20:11")).asked)
        assertEquals(0, phone.state.missedReminders)
    }

    @Test
    fun `when the snooze ends, what is older than 12 hours is missed`() {
        val old = dose(B, "08:00")
        val phone = Phone(old, a).wake(at("08:00")).runUntil(at("20:00")).press(at("20:01"))
        assertEquals(listOf(old, a), phone.runUntil(at("20:10")).asked)
        assertFalse(phone.rings)
        assertTrue(phone.runUntil(at("20:11")).rings)
        assertEquals(listOf(a), phone.asked)
        assertEquals(DoseStatus.MISSED, phone.status(old))
        assertEquals(1, phone.state.missedReminders)
    }

    @Test
    fun `snoozed again and again, the newest reminder returns however old it gets`() {
        val old = dose(B, "08:00")
        val phone = Phone(old).wake(at("08:00")).runUntil(at("21:00")).press(at("21:01")).runUntil(at("21:11"))
        assertTrue(phone.rings)
        assertEquals(listOf(old), phone.asked)
    }

    @Test
    fun `nothing to snooze without a reminder`() = assertEquals(Phase.Idle, Phone(a).press(at("19:00")).state.phase)
}

class RecoveryTest {
    private val morning = dose(A, "08:00")
    private val noon = dose(B, "13:00")
    private val evening = dose(A, "20:00")

    @Test
    fun `reminders of the last 12 hours ring together, and older ones are missed`() {
        val first = dose(MedId("c"), "08:00")
        val phone = Phone(first, noon, evening).wake(at("07:00")).wake(at("21:30"))
        assertTrue(phone.rings)
        assertEquals(listOf(noon, evening), phone.asked)
        assertEquals(DoseStatus.MISSED, phone.status(first))
        assertEquals(1, phone.state.missedReminders)
    }

    @Test
    fun `a med is asked for once, for its latest dose`() {
        val early = dose(A, "13:00")
        val phone = Phone(early, evening).wake(at("21:30"))
        assertEquals(listOf(evening), phone.asked)
        assertEquals(DoseStatus.MISSED, phone.status(early))
        assertEquals(1, phone.state.missedReminders)
    }

    @Test
    fun `exactly 12 hours is recent`() {
        assertEquals(listOf(noon, evening), Phone(noon, evening).wake(at("01:00", DAY.plusDays(1))).asked)
        assertEquals(listOf(evening), Phone(noon, evening).wake(at("01:00", DAY.plusDays(1)).plusMillis(1)).asked)
    }

    @Test
    fun `after days off only the newest rings, however old it is`() {
        val phone = Phone(morning, noon, evening).wake(at("16:00", DAY.plusDays(3)))
        assertTrue(phone.rings)
        assertEquals(listOf(evening), phone.asked)
        assertEquals(2, phone.state.missedReminders)
    }

    @Test
    fun `what was unanswered before the phone was off follows the same limit`() {
        val night = dose(MedId("c"), "22:00")
        assertEquals(listOf(noon, night), Phone(noon, night).wake(at("13:00")).wake(at("23:00")).asked)
        val late = Phone(noon, night).wake(at("13:00")).wake(at("02:00", DAY.plusDays(1)))
        assertEquals(listOf(night), late.asked)
        assertEquals(1, late.state.missedReminders)
    }

    @Test
    fun `what had rung before the phone was off follows the limit too, if nothing came due meanwhile`() {
        val states = listOf<Phone.() -> Phone>(
            { this },
            { runUntil(at("13:05")) },
            { press(at("13:01")) },
        )
        for (before in states) {
            val phone = Phone(morning, noon).wake(at("08:00")).runUntil(at("13:00")).before().wake(at("21:30"))
            assertTrue(phone.rings)
            assertEquals(listOf(noon), phone.asked)
            assertEquals(DoseStatus.MISSED, phone.status(morning))
            assertEquals(1, phone.state.missedReminders)
            assertEquals(phone.outcome, phone.wake(at("21:30")).outcome)
        }
    }

    @Test
    fun `on a phone that is on, a reminder returns however old it gets`() {
        val later = dose(B, "09:00", DAY.plusDays(1))
        val phone = Phone(morning, later).wake(at("08:00")).runUntil(later.planned.atZone(HELSINKI).toInstant())
        assertEquals(listOf(morning, later), phone.asked)
        assertEquals(0, phone.state.missedReminders)
    }

    @Test
    fun `all meds of the most recent reminder are asked for`() {
        val alsoEvening = dose(B, "20:00")
        assertEquals(listOf(evening, alsoEvening), Phone(morning, evening, alsoEvening).wake(at("21:30")).asked)
    }

    @Test
    fun `an older reminder is missed even if the latest came due just now`() {
        val phone = Phone(morning, dose(B, "20:30")).wake(at("20:31"))
        assertEquals(listOf(dose(B, "20:30")), phone.asked)
        assertEquals(1, phone.state.missedReminders)
    }

    @Test
    fun `a reminder already active rings with one that came due while off`() {
        val phone = Phone(morning, noon).wake(at("08:00")).press(at("08:01")).wake(at("15:00"))
        assertTrue(phone.rings)
        assertEquals(listOf(morning, noon), phone.asked)
        assertEquals(0, phone.state.missedReminders)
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

class CallTest {
    private val nine = dose(A, "09:00")
    private val b = dose(B, "09:45")

    private fun Phone.call(isOn: Boolean) = apply { isInCall = isOn }

    private fun held(vararg doses: DoseId = arrayOf(nine)) = Phone(*doses).call(true).wake(at("09:00"))

    @Test
    fun `due during a call it waits, and rings for its full length after it`() {
        val phone = held().runUntil(at("09:20"))
        assertEquals(Phase.Held, phone.state.phase)
        assertEquals(listOf(nine), phone.asked)
        phone.call(false).wake(at("09:20:30"))
        assertEquals(Phase.Ringing(at("09:20:30")), phone.state.phase)
        assertTrue(phone.runUntil(at("09:25:29")).rings)
        assertFalse(phone.runUntil(at("09:25:30")).rings)
    }

    @Test
    fun `it is watched so that a crash is noticed within 2 minutes`() = assertEquals(at("09:01"), held().outcome.wakeAt)

    @Test
    fun `a call silences what rings`() {
        val phone = Phone(nine).wake(at("09:00")).call(true).wake(at("09:02"))
        assertEquals(Phase.Held, phone.state.phase)
        assertEquals(at("09:02"), phone.state.heldSince)
    }

    @Test
    fun `a snooze that ends in a call waits for its end`() {
        val phone = Phone(nine).wake(at("09:00")).press(at("09:01")).call(true).runUntil(at("09:10"))
        assertIs<Phase.Snoozed>(phone.state.phase)
        assertEquals(Phase.Held, phone.runUntil(at("09:11")).state.phase)
        assertTrue(phone.call(false).wake(at("09:12")).rings)
    }

    @Test
    fun `snoozed during the call it rings when the snooze ends`() {
        val phone = held().press(at("09:10")).call(false).wake(at("09:12"))
        assertFalse(phone.rings)
        assertEquals(at("09:20"), phone.outcome.wakeAt)
        assertTrue(phone.runUntil(at("09:20")).rings)
    }

    @Test
    fun `answered during the call nothing rings after it`() {
        val phone = held().answer(at("09:10"), Answer.TAKEN, nine).call(false).wake(at("09:12"))
        assertEquals(Outcome(phone.state, null), phone.outcome)
        assertEquals(Phase.Idle, phone.state.phase)
    }

    @Test
    fun `two reminders ring as one after the call`() {
        val phone = held(nine, b).runUntil(at("10:00"))
        assertEquals(Phase.Held, phone.state.phase)
        phone.call(false).wake(at("10:00"))
        assertTrue(phone.rings)
        assertEquals(listOf(nine, b), phone.asked)
        assertEquals(0, phone.state.missedReminders)
    }

    @Test
    fun `after a call what is older than 12 hours is missed, whether it rang before the call or not`() {
        val early = dose(MedId("c"), "08:00")
        val late = dose(B, "20:30")
        for (end in listOf("20:40", "22:30")) {
            val phone = Phone(early, late).wake(at("08:00")).runUntil(at("20:25")).call(true).wake(at("20:30"))
            assertEquals(Phase.Held, phone.state.phase)
            assertEquals(listOf(early, late), phone.asked)
            phone.runUntil(at(end).minusSeconds(1)).call(end == "22:30").wake(at(end))
            assertTrue(phone.rings)
            assertEquals(listOf(late), phone.asked)
            assertEquals(DoseStatus.MISSED, phone.status(early))
            assertEquals(1, phone.state.missedReminders)
        }
    }

    @Test
    fun `snoozed during the call, what is older than 12 hours is missed too`() {
        val early = dose(MedId("c"), "08:00")
        val late = dose(B, "20:30")
        val phone = Phone(early, late).wake(at("08:00")).runUntil(at("20:25")).call(true).wake(at("20:30")).press(at("20:35"))
        phone.call(false).wake(at("20:40"))
        assertEquals(listOf(early, late), phone.asked)
        phone.runUntil(at("20:45"))
        assertTrue(phone.rings)
        assertEquals(listOf(late), phone.asked)
        assertEquals(DoseStatus.MISSED, phone.status(early))
    }

    @Test
    fun `after a call the newest reminder rings however old it is`() {
        val early = dose(MedId("c"), "08:00")
        val phone = Phone(early).wake(at("08:00")).runUntil(at("21:00")).call(true).wake(at("21:02")).call(false).wake(at("21:10"))
        assertTrue(phone.rings)
        assertEquals(listOf(early), phone.asked)
    }

    @Test
    fun `after 2 hours it rings although the call goes on, and so does the next one`() {
        val later = dose(B, "15:00")
        val phone = held(nine, later).runUntil(at("10:59:59"))
        assertEquals(Phase.Held, phone.state.phase)
        assertTrue(phone.runUntil(at("11:00")).rings)
        assertTrue(phone.runUntil(at("11:04")).rings)
        phone.answer(at("11:04"), Answer.TAKEN, nine)
        assertTrue(phone.runUntil(at("15:00")).rings)
    }

    @Test
    fun `the 2 hours start anew in the next call, even if nobody noticed the end of the first`() {
        val later = dose(B, "15:00")
        val noticed = held(nine, later).call(false).wake(at("09:30")).answer(at("09:31"), Answer.TAKEN, nine).call(true).runUntil(at("15:00"))
        val unnoticed = held(nine, later).answer(at("09:10"), Answer.TAKEN, nine).runUntil(at("15:00"))
        for (phone in listOf(noticed, unnoticed)) {
            assertEquals(Phase.Held, phone.state.phase)
            assertEquals(at("15:00"), phone.state.heldSince)
        }
    }

    @Test
    fun `after the clock moved back it waits at most 2 hours more`() {
        val phone = held().wake(at("08:50"))
        assertEquals(at("08:50"), phone.state.heldSince)
    }

    @Test
    fun `reconciling again changes nothing`() {
        val phone = held()
        assertEquals(phone.outcome, phone.wake(at("09:00")).outcome)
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
    fun `travelling past planned times rings for all of them at once`() {
        val b = dose(B, "21:00")
        val phone = Phone(a, b).wake(at("19:30"))
        phone.zone = ZoneId.of("Asia/Tokyo")
        phone.wake(at("19:31"))
        assertTrue(phone.rings)
        assertEquals(listOf(a, b), phone.asked)
        assertEquals(0, phone.state.missedReminders)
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
