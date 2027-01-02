package com.mikonoma.remindmed.reminder

import com.mikonoma.remindmed.toView
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val ZONE = ZoneId.of("Europe/Helsinki")
private val DAY = LocalDate.of(2027, 3, 10)
private val A = MedId("a")
private val B = MedId("b")
private val FIRST = MedId("first")
private val HALF_HOUR = Duration.ofMinutes(30)

private fun at(time: String, day: LocalDate = DAY): Instant = day.atTime(LocalTime.parse(time)).at(ZONE)
private fun dose(med: MedId, time: String, day: LocalDate = DAY) = DoseId(med, day.atTime(LocalTime.parse(time)))
private fun daily(med: MedId, vararg times: String, wait: Duration? = null) =
    Schedule(med, times.map { DoseTime("${med.value} $it", LocalTime.parse(it)) }, DAY, waitAfter = wait)

/** A phone with schedules and the real lengths, woken whenever the rules ask for it. */
private class Day(vararg schedules: Schedule) {
    private val rules = ReminderRules()
    var outcome = rules.reconcile(AlarmState(schedules = schedules.toList()), at("06:00"), ZONE, isInCall = false)
    val state get() = outcome.state
    val asked get() = state.asked.map { it.id }
    val rings get() = state.phase is Phase.Ringing

    private fun change(now: Instant, change: (AlarmState) -> AlarmState) = apply {
        until(now)
        outcome = rules.reconcile(change(rules.reconcile(state, now, ZONE, isInCall = false).state), now, ZONE, isInCall = false)
    }

    /** Runs to [now], ringing at most as the rules do. */
    fun until(now: Instant) = apply {
        while (true) outcome = rules.reconcile(state, outcome.wakeAt?.takeIf { it <= now } ?: break, ZONE, isInCall = false)
    }

    fun until(time: String) = until(at(time))

    /** As after the phone was off: nothing happened before [time]. */
    fun startedAt(time: String) = apply { outcome = rules.reconcile(state, at(time), ZONE, isInCall = false) }

    fun answer(time: String, answer: Answer, vararg doses: DoseId) = change(at(time)) { rules.answer(it, doses.toSet(), answer, at(time), ZONE) }

    fun snooze(time: String) = change(at(time)) { rules.snooze(it, at(time)) }

    fun save(time: String, schedule: Schedule) = change(at(time)) { rules.save(it, schedule, at(time), ZONE) }

    fun pause(time: String, med: MedId, until: LocalDate = Schedule.UNTIL_FURTHER_NOTICE) = change(at(time)) { rules.pause(it, med, until, at(time), ZONE) }

    fun resume(now: Instant, med: MedId) = change(now) { rules.resume(it, med, now, ZONE) }

    fun delete(time: String, med: MedId) = change(at(time)) { rules.delete(it, med, at(time), ZONE) }

    fun status(id: DoseId) = state.doses.find { it.id == id }?.status

    fun clockSetTo(now: Instant, zone: ZoneId = ZONE) = apply { outcome = rules.reconcile(state, now, zone, isInCall = false) }
}

private fun Schedule.moved(from: String, to: String) =
    copy(times = times.map { if (it.time == LocalTime.parse(from)) it.copy(time = LocalTime.parse(to)) else it })

class GroupedReminderTest {
    @Test
    fun `a group rings once, at its earliest time`() {
        val day = Day(daily(A, "08:00"), daily(B, "08:20"))
        assertEquals(at("08:00"), day.outcome.wakeAt)
        day.until("08:00")
        assertEquals(listOf(dose(A, "08:00"), dose(B, "08:20")), day.asked)
        day.answer("08:01", Answer.TAKEN, *day.asked.toTypedArray())
        assertEquals(at("08:00", DAY.plusDays(1)), day.outcome.wakeAt)
    }

    @Test
    fun `a group missed while off is one missed reminder`() {
        val day = Day(daily(A, "08:00", "20:00"), daily(B, "08:20")).startedAt("21:00")
        assertEquals(listOf(dose(A, "20:00")), day.asked)
        assertEquals(1, day.state.missedReminders)
    }

    @Test
    fun `a month off with 20 meds is worked out quickly`() {
        val meds = List(20) { daily(MedId("m$it"), "08:00", "12:%02d".format(it), "20:00") }
        val state = AlarmState(schedules = meds)
        val later = at("21:00", DAY.plusDays(31))
        repeat(20) { ReminderRules().reconcile(state, later, ZONE, isInCall = false) }
        assertTrue(measureTimeMillis { ReminderRules().reconcile(state, later, ZONE, isInCall = false) } < 50)
    }
}

class WaitingTest {
    private val first = dose(FIRST, "07:30")
    private val a = dose(A, "08:00")

    private fun morning(vararg others: Schedule = arrayOf(daily(A, "08:00"))) = Day(daily(FIRST, "07:30", wait = HALF_HOUR), *others)

    @Test
    fun `others ring 30 minutes after it is taken`() {
        val day = morning().answer("07:32", Answer.TAKEN, first).until("08:01")
        assertFalse(day.rings)
        assertEquals(Waiting(setOf(a), at("08:02")), day.state.waiting)
        day.until("08:02")
        assertTrue(day.rings)
        assertEquals(listOf(a), day.asked)
        assertEquals(Waiting(), day.state.waiting)
    }

    @Test
    fun `taken late, others wait from then`() {
        val day = morning().snooze("07:40").answer("07:50", Answer.TAKEN, first).until("08:19")
        assertFalse(day.rings)
        assertTrue(day.until("08:20").rings)
    }

    @Test
    fun `others planned during the wait ring together after it`() {
        val day = morning(daily(A, "07:45"), daily(B, "08:20")).answer("07:55", Answer.TAKEN, first).until("08:25")
        assertEquals(listOf(dose(A, "07:45"), dose(B, "08:20")), day.asked)
        assertTrue(day.rings)
    }

    @Test
    fun `a med planned after the wait rings at its time`() {
        val day = morning(daily(A, "09:00")).answer("07:32", Answer.TAKEN, first)
        assertEquals(at("09:00"), day.outcome.wakeAt)
    }

    @Test
    fun `while it is unanswered only it is asked for, and its snooze is kept`() {
        val day = morning().snooze("07:55").until("08:04")
        assertFalse(day.rings)
        assertEquals(listOf(first), day.asked)
        assertEquals(Waiting(setOf(a), null), day.state.waiting)
        day.until("08:05")
        assertTrue(day.rings)
        assertEquals(listOf(first), day.asked)
    }

    @Test
    fun `an earlier unanswered med waits too`() {
        val day = morning(daily(A, "07:20")).until("07:30")
        assertTrue(day.rings)
        assertEquals(listOf(first), day.asked)
    }

    @Test
    fun `skipping it lets waiting meds ring at once, even during a snooze`() {
        val day = morning(daily(A, "07:35")).snooze("07:38").answer("07:40", Answer.SKIPPED, first)
        assertTrue(day.rings)
        assertEquals(listOf(dose(A, "07:35")), day.asked)
    }

    private fun joiningSnooze(wait: Duration = HALF_HOUR) = Day(daily(A, "07:00"), daily(FIRST, "07:35", wait = wait)).snooze("07:30").until("07:35")
    private val joined = dose(FIRST, "07:35")
    private val snoozed = dose(A, "07:00")

    @Test
    fun `it waits for the end of others' snooze, and then rings first`() {
        val day = joiningSnooze()
        assertFalse(day.until("07:39").rings)
        assertTrue(day.until("07:40").rings)
        assertEquals(listOf(joined), day.asked)
        day.answer("07:45", Answer.TAKEN, joined).until("08:14")
        assertFalse(day.rings)
        assertTrue(day.until("08:15").rings)
        assertEquals(listOf(snoozed), day.asked)
    }

    @Test
    fun `taken during others' snooze, they ring when both the snooze and the wait are over`() {
        for ((wait, rings) in listOf(HALF_HOUR to "08:06", Duration.ofMinutes(2) to "07:40", Duration.ZERO to "07:40")) {
            val day = joiningSnooze(wait).answer("07:36", Answer.TAKEN, joined).until(at(rings).minusSeconds(1))
            assertFalse(day.rings)
            assertTrue(day.until(rings).rings)
            assertEquals(listOf(snoozed), day.asked)
        }
    }

    @Test
    fun `the app shows the later end of the snooze and the wait`() {
        val shown = { day: Day -> day.state.toView(null, emptyMap(), Timing().snoozeStep, DAY).waiting }
        assertEquals(Waiting(setOf(snoozed), null), shown(joiningSnooze()))
        assertEquals(Waiting(setOf(snoozed), at("07:40")), shown(joiningSnooze(Duration.ofMinutes(2)).answer("07:36", Answer.TAKEN, joined)))
        assertEquals(Waiting(setOf(snoozed), at("08:06")), shown(joiningSnooze().answer("07:36", Answer.TAKEN, joined)))
    }

    @Test
    fun `skipping it early doesn't bring others forward`() {
        val day = morning().answer("07:31", Answer.SKIPPED, first)
        assertFalse(day.rings)
        assertEquals(at("08:00"), day.outcome.wakeAt)
    }

    @Test
    fun `missed because its next dose comes due`() {
        val day = Day(daily(FIRST, "07:30", "12:00", wait = HALF_HOUR), daily(A, "08:00")).until("12:00")
        assertEquals(DoseStatus.MISSED, day.status(first))
        assertEquals(listOf(dose(FIRST, "12:00")), day.asked)
    }

    @Test
    fun `no wait, but still on its own`() {
        val day = Day(daily(FIRST, "08:00", wait = Duration.ZERO), daily(A, "08:00"), daily(B, "08:00")).until("08:00")
        assertEquals(listOf(dose(FIRST, "08:00")), day.asked)
        day.answer("08:01", Answer.TAKEN, dose(FIRST, "08:00"))
        assertTrue(day.rings)
        assertEquals(listOf(a, dose(B, "08:00")), day.asked)
    }

    @Test
    fun `two on their own ring one after the other`() {
        val day = Day(daily(FIRST, "08:00", wait = HALF_HOUR), daily(A, "08:00", wait = Duration.ZERO)).until("08:00")
        val (one) = day.asked
        day.answer("08:05", Answer.TAKEN, one).until("08:34")
        assertFalse(day.rings)
        assertEquals(1, day.until("08:35").asked.size)
        assertTrue(day.rings)
    }

    @Test
    fun `one that the clock change moves past another rings after it`() {
        // 03:30 doesn't exist on this day: it rings at 04:30.
        val day = LocalDate.of(2027, 3, 28)
        val schedules = listOf(daily(A, "04:00", wait = HALF_HOUR), daily(B, "03:30", wait = HALF_HOUR)).map { it.copy(start = day) }
        val rules = ReminderRules()
        val first = rules.reconcile(AlarmState(schedules = schedules), at("04:00", day), ZONE, isInCall = false).state
        val both = rules.reconcile(first, at("04:30", day), ZONE, isInCall = false).state
        assertEquals(listOf(dose(A, "04:00", day)), both.asked.map { it.id })
        val answered = rules.answer(both, setOf(dose(A, "04:00", day)), Answer.SKIPPED, at("04:31", day), ZONE)
        assertEquals(listOf(dose(B, "03:30", day)), answered.asked.map { it.id })
    }

    @Test
    fun `the wait ends at the same moment after a restart, before or after it`() {
        val day = morning().answer("07:32", Answer.TAKEN, first)
        assertFalse(day.startedAt("08:01").rings)
        assertEquals(at("08:02"), day.outcome.wakeAt)
        assertTrue(morning().answer("07:32", Answer.TAKEN, first).startedAt("08:30").rings)
    }

    @Test
    fun `after the phone was off, one taken on its own still goes first`() {
        val day = morning().startedAt("15:00")
        assertEquals(listOf(first), day.asked)
        assertEquals(setOf(a), day.state.waiting.doses)
        assertTrue(day.answer("15:01", Answer.TAKEN, first).until("15:31").rings)
        assertEquals(listOf(a), day.asked)
    }

    @Test
    fun `meds held back while the phone was off still ring when the wait ends`() {
        val day = Day(daily(FIRST, "07:30", wait = Duration.ofHours(1)), daily(A, "07:35"), daily(B, "08:10"))
            .answer("07:40", Answer.TAKEN, first).startedAt("08:20")
        assertFalse(day.rings)
        day.until("08:40")
        assertEquals(listOf(dose(A, "07:35"), dose(B, "08:10")), day.asked)
        assertEquals(0, day.state.missedReminders)
    }

    @Test
    fun `after the clock moved back, a wait is never longer than its full length`() {
        val day = morning(daily(A, "07:35")).answer("07:40", Answer.TAKEN, first).clockSetTo(at("07:10"))
        assertEquals(at("07:40"), day.outcome.wakeAt)
        assertTrue(day.until("07:40").rings)
    }

    @Test
    fun `a small clock correction doesn't end a wait`() {
        val day = morning(daily(A, "07:35")).answer("07:40", Answer.TAKEN, first).clockSetTo(at("07:40").minusMillis(300))
        assertFalse(day.rings)
        assertFalse(day.until("08:09").rings)
        assertTrue(day.until("08:10").rings)
    }

    @Test
    fun `reconciling again during a wait changes nothing`() {
        val day = morning().answer("07:32", Answer.TAKEN, first).until("08:00")
        val before = day.outcome
        assertEquals(before, day.clockSetTo(at("08:00")).outcome)
    }
}

class EditTest {
    private val tomorrow = DAY.plusDays(1)
    private val morning = dose(A, "08:00")

    @Test
    fun `a time earlier today starts tomorrow`() {
        val day = Day().save("10:00", daily(A, "08:00"))
        assertFalse(day.rings)
        assertEquals(at("08:00", tomorrow), day.outcome.wakeAt)
    }

    @Test
    fun `a time moved after its dose came due starts tomorrow`() {
        val day = Day(daily(A, "08:00")).answer("08:01", Answer.TAKEN, morning).save("08:30", daily(A, "08:00").moved("08:00", "09:00"))
        assertEquals(at("09:00", tomorrow), day.outcome.wakeAt)
    }

    @Test
    fun `and stays so when edited again the same day`() {
        val moved = daily(A, "08:00").moved("08:00", "09:00")
        val day = Day(daily(A, "08:00")).answer("08:01", Answer.TAKEN, morning).save("08:30", moved).save("08:31", moved.moved("09:00", "10:00"))
        assertEquals(at("10:00", tomorrow), day.outcome.wakeAt)
    }

    @Test
    fun `a time moved before its dose came due applies today`() {
        val day = Day(daily(A, "08:00")).save("07:00", daily(A, "08:00").moved("08:00", "09:00"))
        assertEquals(at("09:00"), day.outcome.wakeAt)
    }

    @Test
    fun `new weekdays bring no doses from the past`() {
        val day = Day().save("10:00", daily(A, "08:00").copy(start = DAY.minusDays(20)))
        assertTrue(day.state.doses.isEmpty())
    }

    @Test
    fun `pausing ends the ringing dose as skipped`() {
        val day = Day(daily(A, "08:00")).pause("08:05", A)
        assertFalse(day.rings)
        assertEquals(DoseStatus.SKIPPED, day.status(morning))
        assertNull(day.outcome.wakeAt)
    }

    @Test
    fun `a paused med misses nothing and returns on its day`() {
        val day = Day(daily(A, "08:00")).pause("07:00", A, until = DAY.plusDays(5)).until(at("07:00", DAY.plusDays(5)))
        assertTrue(day.state.doses.isEmpty())
        assertEquals(at("08:00", DAY.plusDays(5)), day.outcome.wakeAt)
    }

    @Test
    fun `resuming early brings only what is planned from then on`() {
        val later = DAY.plusDays(2)
        val day = Day(daily(A, "08:00", "20:00")).pause("07:00", A, until = DAY.plusDays(5)).resume(at("10:00", later), A)
        assertTrue(day.state.doses.isEmpty())
        assertEquals(at("20:00", later), day.outcome.wakeAt)
    }

    @Test
    fun `deleting a med ends its ringing dose and keeps the others`() {
        val day = Day(daily(A, "08:00"), daily(B, "08:00")).delete("08:02", A)
        assertTrue(day.rings)
        assertEquals(listOf(dose(B, "08:00")), day.asked)
        assertEquals(DoseStatus.SKIPPED, day.status(morning))
        assertEquals(listOf(B), day.state.schedules.map { it.med })
    }

    @Test
    fun `changing a med that rang leaves the others' groups alone`() {
        val c = MedId("c")
        val changes = listOf<Day.(String) -> Unit>(
            { save(it, daily(A, "08:00")) },
            { save(it, daily(A, "08:00").copy(end = DAY.plusDays(9))) },
            { pause(it, A) },
            { delete(it, A) },
        )
        for (change in changes) {
            for (time in listOf("08:05", "08:30")) {
                val day = Day(daily(A, "08:00"), daily(B, "08:20"), daily(c, "08:40")).answer("08:01", Answer.TAKEN, morning).snooze("08:02")
                day.change(time)
                assertEquals(DoseStatus.UNANSWERED, day.status(dose(B, "08:20")))
                assertNull(day.status(dose(c, "08:40")))
                day.until("08:40")
                assertEquals(DoseStatus.UNANSWERED, day.status(dose(c, "08:40")))
            }
        }
    }

    @Test
    fun `a med added after a group rang starts a group of its own`() {
        val c = MedId("c")
        val d = MedId("d")
        val day = Day(daily(A, "08:00"), daily(B, "08:20"), daily(d, "08:35")).until("08:00").save("08:05", daily(c, "08:10"))
        assertEquals(
            at("08:10"),
            day.until("08:09").outcome.state.let {
                Plan(it.schedules, HALF_HOUR, ZONE, it.doses).next(at("08:09"))
            }.first().rings.at(ZONE),
        )
        day.until("08:10")
        assertEquals(DoseStatus.UNANSWERED, day.status(dose(c, "08:10")))
        // Planned within 30 minutes of the new one, it rings together with it.
        assertEquals(DoseStatus.UNANSWERED, day.status(dose(d, "08:35")))
    }

    @Test
    fun `a moved time doesn't ask for a second dose after travelling`() {
        val day = Day(daily(A, "08:00")).answer("08:01", Answer.TAKEN, morning).save("09:00", daily(A, "08:00").moved("08:00", "20:00"))
        val newYork = ZoneId.of("America/New_York")
        assertFalse(day.clockSetTo(DAY.atTime(20, 1).at(newYork), newYork).rings)
        assertTrue(day.clockSetTo(tomorrow.atTime(20, 1).at(newYork), newYork).rings)
    }

    @Test
    fun `an edit made while the clock was a day ahead applies today`() {
        val day = Day()
        val ahead = ReminderRules().save(day.state, daily(A, "20:00"), at("12:00", tomorrow), ZONE)
        day.outcome = Outcome(ahead, null)
        assertEquals(at("20:00"), day.clockSetTo(at("12:00")).outcome.wakeAt)
    }

    @Test
    fun `an edit made while the clock was a year ahead is brought back`() {
        val day = Day()
        val ahead = ReminderRules().save(day.state, daily(A, "08:00"), at("07:00", DAY.plusYears(1)), ZONE)
        day.outcome = Outcome(ahead, null)
        assertEquals(at("08:00"), day.clockSetTo(at("07:00")).outcome.wakeAt)
    }
}
