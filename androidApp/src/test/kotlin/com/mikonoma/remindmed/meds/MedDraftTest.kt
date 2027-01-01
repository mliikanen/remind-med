package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.reminder.Days
import com.mikonoma.remindmed.reminder.Schedule
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class MedDraftTest {
    private val day = LocalDate.of(2027, 3, 1)
    private val draft = MedDraft(name = "Iron", start = day)

    private fun time(text: String, amount: String = "") = DraftTime(LocalTime.parse(text), amount)

    @Test
    fun `a name is needed`() {
        assertEquals(setOf(DraftProblem.NO_NAME), draft.copy(name = "  ").problems)
        assertEquals(emptySet(), draft.problems)
    }

    @Test
    fun `the same time twice`() = assertEquals(setOf(DraftProblem.SAME_TIME_TWICE), draft.copy(times = listOf(time("08:00"), time("08:00"))).problems)

    @Test
    fun `each kind of days needs its own fields, and ignores the others`() {
        assertEquals(setOf(DraftProblem.NO_WEEKDAY), draft.copy(kind = DaysKind.WEEKDAYS, interval = "x").problems)
        for (bad in listOf("", "x", "1", "0", "366")) {
            assertEquals(setOf(DraftProblem.BAD_INTERVAL), draft.copy(kind = DaysKind.INTERVAL, interval = bad).problems)
        }
        assertEquals(setOf(DraftProblem.BAD_CYCLE), draft.copy(kind = DaysKind.CYCLE, daysOff = "0").problems)
        assertEquals(emptySet(), draft.copy(interval = "x", daysOn = "").problems)
    }

    @Test
    fun `the end may be the start but not before it`() {
        assertEquals(emptySet(), draft.copy(end = day).problems)
        assertEquals(setOf(DraftProblem.ENDS_BEFORE_START), draft.copy(end = day.minusDays(1)).problems)
    }

    @Test
    fun `another time copies the last amount and is never a duplicate`() {
        var many = draft.copy(times = listOf(time("08:00", "2 tablets"), time("20:00", "1 tablet"))).withAnotherTime()
        assertEquals(LocalTime.of(0, 0) to "1 tablet", many.times.last().run { time to amount })
        repeat(10) { many = many.withAnotherTime() }
        assertEquals(emptySet(), many.problems)
    }

    @Test
    fun `a saved med opens as it was entered`() {
        val drafts = listOf(
            draft,
            draft.copy(kind = DaysKind.WEEKDAYS, weekdays = setOf(DayOfWeek.MONDAY), end = day.plusDays(9)),
            draft.copy(kind = DaysKind.INTERVAL, interval = "14", isAlone = true, waitMinutes = 0),
            draft.copy(kind = DaysKind.CYCLE, daysOn = "5", daysOff = "2", pausedUntil = Schedule.UNTIL_FURTHER_NOTICE),
        )
        for (entered in drafts) assertEquals(entered, MedDraft.of(entered.toMed(), entered.toSchedule()))
    }

    @Test
    fun `the schedule has what was entered`() {
        val schedule = draft.copy(times = listOf(time("20:00"), time("08:00")), kind = DaysKind.CYCLE, isAlone = true).toSchedule()
        assertEquals(listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), schedule.times.map { it.time })
        assertEquals(Days.Cycle(21, 7), schedule.days)
        assertEquals(Duration.ofMinutes(30), schedule.waitAfter)
    }

    @Test
    fun `a draft survives being saved by Android`() {
        val entered = draft.copy(weekdays = setOf(DayOfWeek.FRIDAY), end = day)
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(entered) }.toByteArray()
        assertEquals(entered, ObjectInputStream(ByteArrayInputStream(bytes)).readObject())
    }
}
