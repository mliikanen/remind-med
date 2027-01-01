package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.Apart
import com.mikonoma.noteparser.DoseAt
import com.mikonoma.noteparser.DoseAt.PartOfDay.AFTERNOON
import com.mikonoma.noteparser.DoseAt.PartOfDay.BEDTIME
import com.mikonoma.noteparser.DoseAt.PartOfDay.EVENING
import com.mikonoma.noteparser.DoseAt.PartOfDay.MORNING
import com.mikonoma.noteparser.DoseAt.PartOfDay.NOON
import com.mikonoma.noteparser.SuggestedDays
import com.mikonoma.noteparser.SuggestedDose
import com.mikonoma.noteparser.SuggestedDoses
import com.mikonoma.noteparser.Suggestion
import com.mikonoma.remindmed.meds.DaysKind
import com.mikonoma.remindmed.meds.DraftTime
import com.mikonoma.remindmed.meds.MedDraft
import com.mikonoma.remindmed.reminder.Days
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val TODAY = LocalDate.of(2027, 1, 11)

class FillInTest {
    private val new = MedDraft(start = TODAY)

    /** Taken at [times], with the IDs 1, 2 and so on. */
    private fun existing(vararg times: String, amount: String = "1 tabletti") = MedDraft(
        name = "Iron",
        start = TODAY.minusDays(30),
        times = times.mapIndexed { index, time ->
            DraftTime(LocalTime.parse(time), amount, "${index + 1}")
        },
    )

    private fun at(vararg doses: Pair<DoseAt, String?>) = SuggestedDoses.AtTimes(doses.map { (at, amount) -> SuggestedDose(at, amount) })

    private fun clock(time: String) = DoseAt.Clock(LocalTime.parse(time))

    private fun times(count: Int, amount: String? = "1 tabletti") = SuggestedDoses.TimesADay(count, amount)

    private fun MedDraft.filled(doses: SuggestedDoses, days: SuggestedDays? = null, forDays: Int? = null, name: String? = null) =
        assertNotNull(filledIn(Suggestion.Schedule(doses, days, forDays, name), TODAY, hasOwnTimes = this !== new))

    private val MedDraft.at get() = times.map { "${it.time} ${it.amount}".trim() }
    private val MedDraft.ids get() = times.map { it.id }

    @Test
    fun `each part of the day has its time`() {
        val doses = at(MORNING to "1", NOON to "2", AFTERNOON to "3", EVENING to "4", BEDTIME to "5")
        assertEquals(listOf("08:00 1", "12:00 2", "16:00 3", "20:00 4", "22:00 5"), new.filled(doses).at)
        assertTrue(new.filled(doses).times.none { it.isChosenByApp })
    }

    @Test
    fun `a number of times a day is spread over it, and marked`() {
        val expected = mapOf(
            1 to "08:00",
            2 to "08:00 20:00",
            3 to "08:00 14:00 20:00",
            4 to "08:00 12:00 16:00 20:00",
            5 to "08:00 11:30 15:00 18:30 22:00",
        )
        for ((count, times) in expected) {
            val filled = new.filled(times(count))
            assertEquals(times.split(" ").map { "$it 1 tabletti" }, filled.at)
            assertTrue(filled.times.all { it.isChosenByApp })
        }
        for (count in 5..12) {
            val times = new.filled(times(count)).times.map { it.time }
            assertEquals(count, times.distinct().size)
            assertEquals(
                LocalTime.of(8, 0) to LocalTime.of(22, 0).takeIf { 56 % (count - 1) == 0 },
                times.first() to times.last().takeIf { 56 % (count - 1) == 0 },
            )
            assertTrue(times.last() <= LocalTime.of(22, 0))
        }
    }

    @Test
    fun `an existing med with as many times keeps them`() {
        val filled = existing("07:00", "19:00").filled(times(2, "2 tablettia"))
        assertEquals(listOf("07:00 2 tablettia", "19:00 2 tablettia"), filled.at)
        assertEquals(listOf("1", "2"), filled.ids)
        assertTrue(filled.times.none { it.isChosenByApp })
    }

    @Test
    fun `a part of the day keeps the time that the med has then`() {
        val filled = existing("07:00", "21:00").filled(at(MORNING to "2", EVENING to "1"))
        assertEquals(listOf("07:00 2", "21:00 1"), filled.at)
        assertEquals(listOf("1", "2"), filled.ids)
    }

    @Test
    fun `a time that the note names moves an existing one`() {
        val filled = existing("08:00", "20:00").filled(at(clock("08:00") to null, clock("18:00") to null))
        assertEquals(listOf("08:00 1 tabletti", "18:00 1 tabletti"), filled.at)
        assertEquals(listOf("1", "2"), filled.ids)
    }

    @Test
    fun `with another number of times, only the same times are the same`() {
        val filled = existing("08:00", "21:00").filled(times(3, "2"))
        assertEquals(listOf("08:00 2", "14:00 2", "20:00 2"), filled.at)
        assertEquals("1", filled.ids.first())
        assertTrue("2" !in filled.ids)
        assertEquals(listOf(false, true, true), filled.times.map { it.isChosenByApp })
    }

    @Test
    fun `the same time twice isn't filled in`() {
        for (doses in listOf(at(clock("08:00") to "1", MORNING to "1"), at(BEDTIME to "1", clock("22:00") to "1"))) {
            assertNull(new.filledIn(Suggestion.Schedule(doses), TODAY, hasOwnTimes = false))
        }
    }

    @Test
    fun `an amount that the note doesn't say stays`() {
        assertEquals(listOf("08:00 1 tabletti"), existing("08:00").filled(at(MORNING to null)).at)
        val typed = new.with(new.times.single().copy(amount = "5 ml"))
        val filled = assertNotNull(typed.filledIn(Suggestion.Schedule(times(2, null)), TODAY, hasOwnTimes = false))
        assertEquals(listOf("08:00 5 ml", "20:00 5 ml"), filled.at)
    }

    @Test
    fun `new times of an existing med have the amount that all its times had`() {
        assertEquals(listOf("08:00 5 ml", "14:00 5 ml", "20:00 5 ml"), existing("07:00", "19:00", amount = "5 ml").filled(times(3, null)).at)
        val different = existing("07:00", "19:00").run { with(times[0]).copy(times = listOf(times[0], times[1].copy(amount = "2 tablettia"))) }
        assertEquals(listOf("08:00", "14:00", "20:00"), different.filled(times(3, null)).at)
    }

    @Test
    fun `a time that suits two parts of the day isn't taken from the other`() {
        val doses = listOf(EVENING to "1", BEDTIME to "2")
        for (order in listOf(doses, doses.reversed())) {
            fun filled(vararg times: String) = existing(*times).filled(at(*order.toTypedArray())).at.sorted()
            assertEquals(listOf("20:00 1", "22:00 2"), filled("22:00"))
            assertEquals(listOf("20:00 1", "22:00 2"), filled("20:00"))
            assertEquals(listOf("20:00 1", "22:00 2"), filled("22:00", "23:00"))
        }
        assertEquals(listOf("20:00 1", "22:00 2"), existing("22:00").filled(at(EVENING to "1", clock("22:00") to "2")).at)
    }

    @Test
    fun `days change only if the note says them`() {
        val weekly = existing("08:00").copy(kind = DaysKind.WEEKDAYS, weekdays = setOf(DayOfWeek.MONDAY))
        assertEquals(weekly.days, weekly.filled(times(1)).days)
        val expected = mapOf(
            SuggestedDays.Every to Days.Every,
            SuggestedDays.OfWeek(setOf(DayOfWeek.FRIDAY)) to Days.OfWeek(setOf(DayOfWeek.FRIDAY)),
            SuggestedDays.Interval(3) to Days.Interval(3),
            SuggestedDays.Cycle(10, 20) to Days.Cycle(10, 20),
        )
        for ((suggested, days) in expected) assertEquals(days, weekly.filled(times(1), suggested).days)
    }

    @Test
    fun `a course is counted from the start, or from today if that has passed`() {
        assertEquals(LocalDate.of(2027, 1, 20), new.filled(times(1), forDays = 10).end)
        assertEquals(LocalDate.of(2027, 1, 20), existing("08:00").filled(times(1), forDays = 10).end)
        assertEquals(TODAY.plusDays(14), new.copy(start = TODAY.plusDays(5)).filled(times(1), forDays = 10).end)
        val end = TODAY.plusDays(3)
        assertEquals(end, new.copy(end = end).filled(times(1)).end)
        // Filled in again on a later day, a course that already is as long doesn't get longer.
        val started = existing("08:00").copy(start = TODAY.minusDays(2), end = TODAY.plusDays(7))
        assertEquals(started, started.filled(times(1), forDays = 10))
    }

    @Test
    fun `only an empty name is filled in`() {
        assertEquals("Burana", new.filled(times(1), name = "Burana").name)
        assertEquals("Iron", existing("08:00").filled(times(1), name = "Burana").name)
        assertEquals("", new.filled(times(1)).name)
    }

    @Test
    fun `it is taken on its own if the note says so, and otherwise as the user has set it`() {
        fun MedDraft.filled(apart: Apart?) = assertNotNull(filledIn(Suggestion.Schedule(times(1), apart = apart), TODAY, hasOwnTimes = true))
        fun MedDraft.alone() = if (isAlone) waitMinutes else null
        val grouped = existing("08:00")
        val alone = grouped.copy(isAlone = true, waitMinutes = 45)
        assertEquals(listOf(null, 30L, 240L), listOf(null, Apart(null), Apart(240)).map { grouped.filled(it).alone() })
        assertEquals(listOf<Long?>(45, 45, 120), listOf(null, Apart(null), Apart(120)).map { alone.filled(it).alone() })
        assertEquals(listOf<DraftChange>(DraftChange.Alone(30)), grouped.filled(Apart(null)).changesFrom(grouped, hadOwnTimes = true))
        assertEquals(listOf<DraftChange>(DraftChange.Alone(120)), alone.filled(Apart(120)).changesFrom(alone, hadOwnTimes = true))
        assertEquals(emptyList(), alone.filled(Apart(null)).changesFrom(alone, hadOwnTimes = true))
    }

    @Test
    fun `filling in the same note again changes nothing`() {
        assertFalse(new.with(new.times.single().copy(amount = "5 ml")).hasOtherTimesThan(new))
        val once = new.filled(at(clock("08:00") to "1 tabletti"))
        assertTrue(once.hasOtherTimesThan(new))
        val again = once.filled(at(clock("08:00") to "1 tabletti"))
        assertEquals(emptyList(), again.changesFrom(once, hadOwnTimes = true))
    }

    @Test
    fun `every change is listed, and nothing else`() {
        val before = existing("08:00", "20:00")
        assertEquals(emptyList(), before.filled(times(2)).changesFrom(before, hadOwnTimes = true))

        val fewer = before.filled(at(MORNING to "2"), SuggestedDays.Interval(2), forDays = 7)
        val changes = listOf(
            DraftChange.TimeChanged(before.times[0], before.times[0].copy(amount = "2")),
            DraftChange.TimeRemoved(before.times[1]),
            DraftChange.OnDays(Days.Every, Days.Interval(2)),
            DraftChange.End(null, TODAY.plusDays(6)),
        )
        assertEquals(changes, fewer.changesFrom(before, hadOwnTimes = true))

        val filled = new.filled(times(1), name = "Burana")
        assertEquals(listOf(DraftChange.Name("Burana"), DraftChange.TimeAdded(filled.times.single())), filled.changesFrom(new, hadOwnTimes = false))
    }
}
