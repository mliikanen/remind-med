package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.meds.Highlights.Field
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

private val TODAY = LocalDate.of(2027, 1, 11)

class HighlightsTest {
    private fun time(id: String, time: String, amount: String = "1 tablet") = DraftTime(LocalTime.parse(time), amount, id)

    private val draft = MedDraft(name = "Iron", times = listOf(time("1", "08:00"), time("2", "20:00")), start = TODAY)

    private fun filledIn(after: MedDraft, before: MedDraft = draft, hadOwnTimes: Boolean = true) = Highlights().filledIn(before, after, hadOwnTimes)

    /** Each kind of value with a draft where only it is another. */
    private val changes = listOf(
        draft.copy(name = "Iron plus") to Highlights(setOf(Field.NAME)),
        draft.copy(kind = DaysKind.CYCLE) to Highlights(setOf(Field.DAYS)),
        draft.copy(weekdays = setOf(DayOfWeek.MONDAY)) to Highlights(setOf(Field.DAYS)),
        draft.copy(interval = "3") to Highlights(setOf(Field.DAYS)),
        draft.copy(daysOn = "5") to Highlights(setOf(Field.DAYS)),
        draft.copy(daysOff = "5") to Highlights(setOf(Field.DAYS)),
        draft.copy(end = TODAY) to Highlights(setOf(Field.LAST_DAY)),
        draft.copy(isAlone = true) to Highlights(setOf(Field.ALONE)),
        draft.copy(waitMinutes = 45) to Highlights(setOf(Field.ALONE)),
        draft.with(time("2", "21:00")) to Highlights(clockTimes = setOf("2")),
        draft.with(time("2", "20:00", "2 tablets")) to Highlights(amounts = setOf("2")),
    )

    @Test
    fun `filling in highlights what it changed`() {
        for ((after, highlights) in changes) assertEquals(highlights, filledIn(after))
        assertEquals(Highlights(), filledIn(draft))
        assertEquals(Highlights(), filledIn(draft.copy(note = "Another", start = TODAY.plusDays(1))))
    }

    @Test
    fun `changing a value removes only its own highlight`() {
        val all = Highlights(Field.entries.toSet(), clockTimes = setOf("1", "2"), amounts = setOf("1", "2"))
        for ((after, own) in changes) {
            val left = Highlights(all.fields - own.fields, all.clockTimes - own.clockTimes, all.amounts - own.amounts)
            assertEquals(left, all.changed(draft, after))
        }
        assertEquals(all, all.changed(draft, draft.copy(note = "Another")))
    }

    @Test
    fun `a new time has its clock time and amount highlighted, and a removed one nothing`() {
        val added = draft.copy(times = draft.times + time("3", "14:00"))
        val highlights = filledIn(added)
        assertEquals(Highlights(clockTimes = setOf("3"), amounts = setOf("3")), highlights)
        assertEquals(Highlights(), highlights.changed(added, draft))
    }

    @Test
    fun `a time that the user adds isn't highlighted`() {
        assertEquals(Highlights(), Highlights().changed(draft, draft.withAnotherTime()))
    }

    @Test
    fun `a blank amount isn't highlighted`() {
        assertEquals(Highlights(clockTimes = setOf("3")), filledIn(draft.copy(times = listOf(time("1", "08:00"), time("3", "14:00", "")))))
    }

    @Test
    fun `a new med's default time wasn't the user's, but the amount they entered there was`() {
        val new = MedDraft(times = listOf(time("default", "08:00", "1 tablet")), start = TODAY)
        val filled = new.copy(times = listOf(time("1", "08:00", "1 tablet"), time("2", "20:00", "2 tablets")))
        assertEquals(Highlights(clockTimes = setOf("1", "2"), amounts = setOf("2")), filledIn(filled, new, hadOwnTimes = false))
    }

    @Test
    fun `filling in again keeps the highlights of what it doesn't change`() {
        val once = draft.with(time("1", "08:00", "2 tablets"))
        val twice = once.copy(end = TODAY)
        assertEquals(Highlights(setOf(Field.LAST_DAY), amounts = setOf("1")), filledIn(once).filledIn(once, twice, hadOwnTimes = true))
    }
}
