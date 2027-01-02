package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.Days
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.at
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.Med
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OverviewTest {
    private val zone = ZoneOffset.UTC
    private val day = LocalDate.of(2027, 3, 1)
    private val window = Duration.ofMinutes(30)
    private val rules = ReminderRules()

    private fun schedule(name: String, vararg times: String, wait: Duration? = null) =
        Schedule(MedId(name), times.map { DoseTime("$name $it", LocalTime.parse(it)) }, day, waitAfter = wait)

    private fun at(time: String, on: LocalDate = day, zone: ZoneId = this.zone) = on.atTime(LocalTime.parse(time)).at(zone)

    private fun id(name: String, time: String) = DoseId(MedId(name), day.atTime(LocalTime.parse(time)))

    private fun AlarmState.at(time: String) = rules.reconcile(this, this@OverviewTest.at(time), zone, isInCall = false).state

    private fun AlarmState.answer(time: String, answer: Answer, dose: DoseId) =
        rules.answer(this, setOf(dose), answer, this@OverviewTest.at(time), zone).at(time)

    private fun overview(state: AlarmState, time: String): Overview {
        val meds = state.schedules.map { schedule -> Med(schedule.med, schedule.med.value, schedule.times.associate { it.time to "1 tablet" }) }
        return Overview(state, meds, state.doses.associate { it.id to DoseDetails(it.id.med.value, "as it was") }, window, at(time), zone)
    }

    private fun Overview.lines() = today.map { group -> "${group.rings.toLocalTime()}: " + group.doses.joinToString { "${it.name} ${it.state}" } }

    @Test
    fun `the day's doses with their states, those that ring together in one group`() {
        val state = AlarmState(schedules = listOf(schedule("Iron", "08:00", "20:00"), schedule("Zinc", "08:20"), schedule("Salt", "12:00")))
            .at("08:00").answer("08:01", Answer.TAKEN, id("Iron", "08:00")).answer("08:02", Answer.SKIPPED, id("Zinc", "08:20")).at("12:00")
        assertEquals(
            listOf("08:00: Iron TAKEN, Zinc SKIPPED", "12:00: Salt DUE", "20:00: Iron UPCOMING"),
            overview(state, "12:00").lines(),
        )
        assertEquals(listOf("as it was", "1 tablet"), overview(state, "12:00").today.run { listOf(first(), last()) }.map { it.doses.first().amount })
    }

    @Test
    fun `missed and waiting doses`() {
        val state = AlarmState(schedules = listOf(schedule("Thyroxine", "07:30", wait = window), schedule("Iron", "06:00", "08:00"))).at("06:00").at("07:30")
        assertEquals(listOf("06:00: Iron MISSED", "07:30: Thyroxine DUE", "08:00: Iron WAITING"), overview(state.at("08:00"), "08:00").lines().sorted())
    }

    @Test
    fun `the next reminder during a wait is at its end`() {
        val state = AlarmState(schedules = listOf(schedule("Thyroxine", "07:30", wait = window), schedule("Iron", "07:45")))
            .at("07:30").answer("07:32", Answer.TAKEN, id("Thyroxine", "07:30"))
        assertEquals(day.atTime(8, 2), overview(state, "07:33").next)
        val held = overview(state.at("07:50"), "07:50")
        assertEquals(day.atTime(8, 2), held.next)
        assertEquals(mapOf("Thyroxine" to day.plusDays(1).atTime(7, 30), "Iron" to day.atTime(8, 2)), held.meds.associate { it.med.name to it.next })
    }

    @Test
    fun `the end of a wait comes before a dose that the clock change moves past it`() {
        // In Helsinki 03:30 doesn't exist on this day: it rings at 04:30. Thirty minutes from 02:45 is 04:15.
        val helsinki = ZoneId.of("Europe/Helsinki")
        val spring = LocalDate.of(2027, 3, 28)
        fun time(time: String) = at(time, spring, helsinki)
        val schedules = listOf(schedule("Thyroxine", "02:40", wait = window), schedule("Iron", "02:50"), schedule("Zinc", "03:30", wait = window))
            .map { it.copy(start = spring) }
        val due = rules.reconcile(AlarmState(schedules = schedules), time("02:40"), helsinki, isInCall = false).state
        val taken = rules.answer(due, due.asked.mapTo(mutableSetOf()) { it.id }, Answer.TAKEN, time("02:45"), helsinki)
        val held = rules.reconcile(taken, time("02:50"), helsinki, isInCall = false).state
        assertEquals(spring.atTime(4, 15), Overview(held, emptyList(), emptyMap(), window, time("02:50"), helsinki).next)
    }

    @Test
    fun `each med with its next reminder`() {
        val paused = schedule("Zinc", "08:00").copy(pausedUntil = Schedule.UNTIL_FURTHER_NOTICE)
        val state = AlarmState(schedules = listOf(schedule("Iron", "08:20", "20:00"), paused, schedule("Salt", "08:00"))).at("07:00")
        assertEquals(listOf(day.atTime(8, 0), null, day.atTime(8, 0)), overview(state, "07:00").meds.map { it.next })
    }

    @Test
    fun `a proposal to ring with an earlier med`() {
        val state = AlarmState(schedules = listOf(schedule("Vitamin D", "08:00")))
        val proposals = overview(state, "07:00").proposals(schedule("Iron", "08:20", "21:00"))
        assertEquals(Proposal(day.atTime(8, 0), listOf("Vitamin D")), proposals["Iron 08:20"])
        assertEquals(Proposal(day.atTime(21, 0), emptyList()), proposals["Iron 21:00"])
    }

    @Test
    fun `a proposal during a wait is for its end, with all that waits`() {
        val schedules = listOf(schedule("Thyroxine", "07:30", wait = window), schedule("Zinc", "07:31"), schedule("Salt", "08:01"))
        val state = AlarmState(schedules = schedules).at("07:30").at("07:31").answer("07:32", Answer.TAKEN, id("Thyroxine", "07:30"))
        val proposals = overview(state, "07:33").proposals(schedule("Iron", "07:45", "08:40"))
        assertEquals(Proposal(day.atTime(8, 2), listOf("Salt", "Zinc")), proposals["Iron 07:45"])
        assertEquals(Proposal(day.atTime(8, 40), emptyList()), proposals["Iron 08:40"])
        assertEquals(Proposal(day.atTime(8, 2), emptyList()), overview(state, "07:33").proposals(schedule("Iron", "07:45", wait = window))["Iron 07:45"])
    }

    @Test
    fun `no proposal to ring with others for a med taken on its own, or with one that is`() {
        val state = AlarmState(schedules = listOf(schedule("Vitamin D", "08:00"), schedule("Thyroxine", "08:20", wait = window)))
        assertEquals(Proposal(day.atTime(8, 20), emptyList()), overview(state, "07:00").proposals(schedule("Iron", "08:20", wait = window))["Iron 08:20"])
        assertEquals(listOf("Vitamin D"), overview(state, "07:00").proposals(schedule("Iron", "08:20"))["Iron 08:20"]?.with)
    }

    @Test
    fun `a time that has passed today is proposed for its next day`() {
        val state = AlarmState(schedules = listOf(schedule("Vitamin D", "08:00")))
        val proposals = overview(state, "12:00").proposals(schedule("Iron", "08:10").copy(days = Days.Interval(3)))
        assertEquals(Proposal(day.plusDays(3).atTime(8, 0), listOf("Vitamin D")), proposals["Iron 08:10"])
    }

    @Test
    fun `a paused med is proposed from the day it returns`() {
        val overview = overview(AlarmState(), "07:00")
        val paused = schedule("Iron", "08:00").copy(pausedUntil = day.plusDays(5))
        assertEquals(day.plusDays(5).atTime(8, 0), overview.proposals(paused)["Iron 08:00"]?.rings)
        assertNull(overview.proposals(paused.copy(pausedUntil = Schedule.UNTIL_FURTHER_NOTICE))["Iron 08:00"])
    }

    @Test
    fun `no proposal for a course that is over`() {
        val over = schedule("Iron", "08:00").copy(start = day.minusDays(9), end = day.minusDays(1))
        assertNull(overview(AlarmState(), "07:00").proposals(over)["Iron 08:00"])
    }
}
