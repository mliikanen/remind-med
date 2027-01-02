package com.mikonoma.remindmed.history

import com.mikonoma.remindmed.HistoryMonth
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.meds.DoseGroup
import com.mikonoma.remindmed.meds.DoseItem
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryEntriesTest {
    private val january = YearMonth.from(DAY)
    private val morning = LocalTime.of(8, 0)
    private val evening = LocalTime.of(20, 0)

    private fun dose(name: String, time: LocalTime, state: DoseState, day: LocalDate = DAY, med: String = name) =
        DoseGroup(day.atTime(time), listOf(DoseItem(DoseId(MedId(med), day.atTime(time)), name, "1 tablet", state)))

    private fun taken(day: LocalDate) = day to listOf(dose("Iron", morning, DoseState.TAKEN, day))

    private fun month(vararg days: Pair<LocalDate, List<DoseGroup>>, month: YearMonth = january, first: YearMonth = january.minusMonths(2)) =
        HistoryMonth(month, DAY, first, days.toMap(), hasDoses = true)

    /** What the entry of [doses] says. */
    private fun outcomes(vararg doses: DoseGroup) = (month(DAY to doses.asList()).entries().first() as HistoryEntry.Day).outcomes

    private fun outcome(state: DoseState, vararg meds: Pair<String, List<LocalTime>>) = Outcome(state, meds.map { (name, times) -> MedTimes(name, times) })

    @Test
    fun `the few that were missed come before the many that were taken`() {
        val taken = List(5) { dose("Med $it", morning, DoseState.TAKEN) }
        val day = month(DAY to taken + dose("Magnesium", evening, DoseState.MISSED)).entries().first() as HistoryEntry.Day
        assertEquals(Taken(5, 6), day.taken)
        assertEquals(outcome(DoseState.MISSED, "Magnesium" to listOf(evening)), day.outcomes.first())
        assertEquals(List(5) { "Med $it" }, day.outcomes.last().meds.map { it.name })
    }

    @Test
    fun `every outcome has its place, and those of no dose are left out`() {
        val order = listOf(DoseState.MISSED, DoseState.SKIPPED, DoseState.DUE, DoseState.WAITING, DoseState.UPCOMING, DoseState.TAKEN)
        assertEquals(DoseState.entries.toSet(), order.toSet())
        val doses = DoseState.entries.map { dose("$it", morning, it) }.toTypedArray()
        assertEquals(order, outcomes(*doses).map { it.state })
        assertEquals(listOf(DoseState.SKIPPED), outcomes(dose("Iron", morning, DoseState.SKIPPED)).map { it.state })
    }

    @Test
    fun `a med is named once with its times, or once for each outcome`() {
        assertEquals(
            listOf(outcome(DoseState.TAKEN, "Iron" to listOf(morning, evening))),
            outcomes(dose("Iron", evening, DoseState.TAKEN), dose("Iron", morning, DoseState.TAKEN)),
        )
        assertEquals(
            listOf(outcome(DoseState.MISSED, "Iron" to listOf(evening)), outcome(DoseState.TAKEN, "Iron" to listOf(morning))),
            outcomes(dose("Iron", morning, DoseState.TAKEN), dose("Iron", evening, DoseState.MISSED)),
        )
    }

    @Test
    fun `a med that was renamed during the day has the name that it had each time`() = assertEquals(
        listOf(outcome(DoseState.TAKEN, "Iron" to listOf(morning), "Iron forte" to listOf(evening))),
        outcomes(dose("Iron", morning, DoseState.TAKEN, med = "m1"), dose("Iron forte", evening, DoseState.TAKEN, med = "m1")),
    )

    @Test
    fun `days without doses are one entry, and coming days aren't there`() {
        val entries = month(taken(january.atDay(2)), taken(january.atDay(6)), taken(DAY), taken(DAY.plusDays(1))).entries()
        assertEquals(
            listOf(
                DAY,
                january.atDay(7) to january.atDay(10),
                january.atDay(6),
                january.atDay(3) to january.atDay(5),
                january.atDay(2),
                january.atDay(1) to january.atDay(1),
            ),
            entries.map {
                when (it) {
                    is HistoryEntry.Day -> it.date
                    is HistoryEntry.Gap -> it.first to it.last
                }
            },
        )
    }

    @Test
    fun `a past month goes from its end to its start, or to the first dose on record`() {
        val december = january.minusMonths(1)
        assertEquals(listOf<HistoryEntry>(HistoryEntry.Gap(december.atDay(1), december.atEndOfMonth())), month(month = december).entries())
        val november = january.minusMonths(2)
        val entries = month(taken(november.atDay(20)), month = november).entries()
        assertEquals(HistoryEntry.Gap(november.atDay(21), november.atEndOfMonth()), entries.first())
        assertEquals(november.atDay(20), (entries.last() as HistoryEntry.Day).date)
    }

    @Test
    fun `before the first dose there is nothing to list`() {
        assertEquals(emptyList(), month(taken(DAY.plusDays(1)), first = january).entries())
        assertEquals(emptyList(), month(first = january).entries())
    }
}
