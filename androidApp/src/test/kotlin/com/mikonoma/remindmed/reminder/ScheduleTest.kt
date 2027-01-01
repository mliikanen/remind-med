package com.mikonoma.remindmed.reminder

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val ZONE = ZoneId.of("Europe/Helsinki")
private val MARCH_1 = LocalDate.of(2027, 3, 1) // A Monday.
private val MED = MedId("med")
private val WINDOW = Duration.ofMinutes(30)

private fun march(day: Int) = LocalDate.of(2027, 3, day)
private fun on(day: LocalDate, time: String): Instant = day.atTime(LocalTime.parse(time)).at(ZONE)

private fun schedule(days: Days = Days.Every, vararg times: String = arrayOf("08:00"), med: MedId = MED, start: LocalDate = MARCH_1, end: LocalDate? = null) =
    Schedule(med, times.map { DoseTime("${med.value} $it", LocalTime.parse(it)) }, start, end, days)

class ScheduleTest {
    private fun Schedule.daysIn(from: LocalDate, count: Long) = (0 until count).map(from::plusDays).filter(::isOn)

    @Test
    fun `every day at each time`() {
        val doses = Plan(listOf(schedule(times = arrayOf("08:00", "20:00"))), WINDOW, ZONE).of(march(4))
        assertEquals(listOf("08:00", "20:00"), doses.map { "${it.rings.toLocalTime()}" })
    }

    @Test
    fun `chosen weekdays only`() {
        val days = Days.OfWeek(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        assertEquals(listOf(1, 3, 5, 8, 10, 12).map(::march), schedule(days).daysIn(MARCH_1, 14))
    }

    @Test
    fun `every other day from the start, over a month end`() {
        val schedule = schedule(Days.Interval(2))
        assertEquals(listOf(1, 3, 5).map(::march), schedule.daysIn(MARCH_1, 6))
        assertEquals(listOf(march(31), LocalDate.of(2027, 4, 2)), schedule.daysIn(march(30), 4))
    }

    @Test
    fun `every other day over a leap day`() {
        val schedule = schedule(Days.Interval(2), start = LocalDate.of(2028, 2, 27))
        assertEquals(listOf(LocalDate.of(2028, 2, 27), LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 2)), schedule.daysIn(LocalDate.of(2028, 2, 27), 5))
    }

    @Test
    fun `21 days on and 7 off`() {
        val days = schedule(Days.Cycle(21, 7)).daysIn(MARCH_1, 31)
        assertEquals(((1..21) + (29..31)).map(::march), days)
    }

    @Test
    fun `never before the start or after the end`() {
        val course = schedule(start = march(5), end = march(7))
        assertEquals(listOf(5, 6, 7).map(::march), course.daysIn(MARCH_1, 20))
        assertEquals(march(5), course.nextDay(MARCH_1))
        assertNull(course.nextDay(march(8)))
    }

    @Test
    fun `a pause until further notice, and until a date`() {
        assertNull(schedule().copy(pausedUntil = Schedule.UNTIL_FURTHER_NOTICE).nextDay(march(2)))
        val paused = schedule().copy(pausedUntil = march(15))
        assertTrue(paused.isPaused(march(14)))
        assertFalse(paused.isPaused(march(15)))
        assertEquals(march(15), paused.nextDay(march(2)))
    }

    @Test
    fun `a pause doesn't shift a cycle`() {
        val cycle = schedule(Days.Cycle(21, 7)).copy(pausedUntil = march(15))
        assertEquals(((15..21) + (29..31)).map(::march), cycle.daysIn(MARCH_1, 31))
    }

    @Test
    fun `the next reminder is the first one a search by the minute finds`() {
        val random = Random(1)
        repeat(60) {
            val schedules = List(random.nextInt(1, 4)) { index -> random.schedule(MedId("m$index")) }
            val plan = Plan(schedules, WINDOW, ZONE)
            val now = on(MARCH_1.plusDays(random.nextLong(40)), "00:00") + Duration.ofMinutes(random.nextLong(1440))
            val found = plan.next(now).firstOrNull()?.rings?.at(ZONE)
            val limit = found ?: (now + Duration.ofDays(40))
            val rings = (0L..45L).flatMap { plan.of(now.atZone(ZONE).toLocalDate().plusDays(it)) }.mapTo(mutableSetOf()) { it.rings.at(ZONE) }
            val searched = generateSequence(now + Duration.ofMinutes(1)) { it + Duration.ofMinutes(1) }.takeWhile { it <= limit }.firstOrNull { it in rings }
            assertEquals(found, searched, "$schedules at $now")
        }
    }

    private fun Random.schedule(med: MedId): Schedule {
        val days = listOf(Days.Every, Days.OfWeek(setOf(DayOfWeek.of(nextInt(1, 8)))), Days.Interval(nextInt(2, 10)), Days.Cycle(nextInt(1, 22), nextInt(1, 8)))
        val times = List(nextInt(1, 4)) { LocalTime.of(nextInt(24), nextInt(60)) }.distinct()
        val start = MARCH_1.plusDays(nextLong(30))
        return Schedule(
            med,
            times.map { DoseTime("${med.value} $it", it) },
            start,
            end = if (nextBoolean()) start.plusDays(nextLong(10)) else null,
            days = days.random(this),
            pausedUntil = if (nextInt(4) == 0) start.plusDays(nextLong(20)) else null,
            waitAfter = if (nextInt(4) == 0) WINDOW else null,
        )
    }
}

class DaylightSavingTest {
    private val night = LocalDate.of(2027, 3, 28)

    @Test
    fun `a time that is skipped doesn't delay another med`() {
        // 03:30 doesn't exist that night and becomes 04:30.
        val doses = Plan(
            listOf(schedule(times = arrayOf("03:30"), med = MedId("a")), schedule(times = arrayOf("04:00"), med = MedId("b"))),
            WINDOW,
            ZONE,
        ).of(night)
        assertEquals(listOf(on(night, "04:00"), on(night, "04:00")), doses.map { it.rings.at(ZONE) })
    }

    @Test
    fun `a time that is skipped doesn't hold up the one after it`() {
        val plan = Plan(listOf(schedule(times = arrayOf("03:15", "04:00"))), WINDOW, ZONE)
        assertEquals(on(night, "04:00"), plan.next(on(night, "01:00")).first().rings.at(ZONE))
    }
}

class GroupingTest {
    private fun rings(vararg schedules: Schedule) =
        Plan(schedules.toList(), WINDOW, ZONE).of(march(4)).map { "${it.id.planned.toLocalTime()} at ${it.rings.toLocalTime()}" }

    private fun med(name: String, vararg times: String) = schedule(times = times, med = MedId(name))

    @Test
    fun `up to and including 30 minutes after the first`() =
        assertEquals(listOf("08:00 at 08:00", "08:20 at 08:00", "08:30 at 08:00"), rings(med("c", "08:30"), med("a", "08:00"), med("b", "08:20")))

    @Test
    fun `the window doesn't stretch`() =
        assertEquals(listOf("08:00 at 08:00", "08:20 at 08:00", "08:40 at 08:40"), rings(med("a", "08:00"), med("b", "08:20"), med("c", "08:40")))

    @Test
    fun `not over midnight`() {
        val plan = Plan(listOf(med("a", "23:50"), med("b", "00:10")), WINDOW, ZONE)
        assertEquals(listOf("00:10", "23:50"), plan.of(march(4)).map { "${it.rings.toLocalTime()}" })
    }

    @Test
    fun `two doses of one med are not grouped`() = assertEquals(listOf("08:00 at 08:00", "08:20 at 08:20"), rings(med("a", "08:00", "08:20")))

    @Test
    fun `a med taken on its own is left out`() {
        val alone = med("b", "08:10").copy(waitAfter = WINDOW)
        assertEquals(listOf("08:00 at 08:00", "08:10 at 08:10", "08:20 at 08:00").sorted(), rings(med("a", "08:00"), alone, med("c", "08:20")).sorted())
    }

    @Test
    fun `a dose added after its group rang rings at its own time`() {
        val added = med("b", "08:10").let { it.copy(times = it.times.map { time -> time.copy(effectiveFrom = march(4).atTime(8, 5)) }) }
        assertEquals(listOf("08:00 at 08:00", "08:10 at 08:10"), rings(med("a", "08:00"), added))
    }
}
