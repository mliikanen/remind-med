package com.mikonoma.remindmed.history

import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.TestApp.Companion.dose
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.sync.Changes
import com.mikonoma.remindmed.sync.SharedDose
import kotlinx.serialization.json.Json
import org.junit.Rule
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryProcessorTest {
    @get:Rule
    val app = TestApp()

    private val processor by lazy { HistoryProcessor(app.history, app.accounts).apply { dispatch(HistoryIntent.Show) } }
    private val shown get() = checkNotNull(processor.state.shown)
    private val january = YearMonth.from(DAY)

    private fun taken(day: LocalDate) = shown.days[day]?.taken()

    private fun states(day: LocalDate) = shown.days[day].orEmpty().flatMap { it.doses }.map { it.state }

    /** A dose at 8:00 that another phone told of, answered 5 minutes later by the clock of [zone]. */
    private fun record(med: String, day: LocalDate, status: DoseStatus = DoseStatus.TAKEN, zone: ZoneId = ZoneOffset.UTC) {
        val planned = day.atTime(8, 0)
        val answeredAt = planned.plusMinutes(5).atZone(zone).toInstant()
        val dose = Dose(DoseId(MedId(med), planned), status, answeredAt, answeredZone = zone)
        app.reminders.edit { takeIn(Changes(doses = listOf(SharedDose(dose, DoseDetails(med, "1 tablet")))), since = DAY.atStartOfDay()) }
    }

    @Test
    fun `without meds and doses there is nothing to show`() {
        assertFalse(shown.hasDoses)
        assertEquals(emptyMap(), shown.days)
        assertEquals(january, shown.first)
    }

    @Test
    fun `today fills as its doses are taken, and the coming days of the month are empty`() {
        app.add("Iron", "08:00", "20:00")
        assertTrue(shown.hasDoses)
        assertEquals(Taken(0, 2), taken(DAY))
        app.moveTo("08:00")
        app.reminders.answer(setOf(dose("Iron", "08:00")), Answer.TAKEN)
        assertEquals(Taken(1, 2), taken(DAY))
        app.moveTo("20:00")
        app.reminders.answer(setOf(dose("Iron", "20:00")), Answer.TAKEN)
        assertEquals(Taken(2, 2), taken(DAY))
        assertEquals((DAY.dayOfMonth..31).map(january::atDay), shown.days.keys.sorted())
        assertEquals(listOf(DoseState.UPCOMING, DoseState.UPCOMING), states(DAY.plusDays(1)))
    }

    @Test
    fun `past days show how much was taken`() {
        app.add("Iron", "08:00")
        val (all, some, none) = List(3) { DAY.minusDays(it + 1L) }
        record("Iron", all)
        record("Iron", some)
        record("Zinc", some, DoseStatus.SKIPPED)
        record("Iron", none, DoseStatus.SKIPPED)
        assertEquals(listOf(Taken(1, 1), Taken(1, 2), Taken(0, 1)), listOf(all, some, none).map(::taken))
        assertEquals(listOf(1f, 0.5f, 0f), listOf(all, some, none).map { taken(it)?.part })
        assertNull(taken(DAY.minusDays(4)))
    }

    @Test
    fun `a coming day shows what was already taken where that day had begun`() {
        app.add("Iron", "08:00", "20:00")
        record("Iron", DAY.plusDays(1))
        assertEquals(Taken(1, 2), taken(DAY.plusDays(1)))
    }

    @Test
    fun `a missed dose stays missed until it is answered on another phone`() {
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        app.moveTo("08:00", DAY.plusDays(1))
        assertEquals(listOf(DoseState.MISSED), states(DAY))
        record("Iron", DAY)
        assertEquals(listOf(DoseState.TAKEN), states(DAY))
    }

    @Test
    fun `an answer keeps the time of the place where it was given`() {
        app.add("Iron", "08:00")
        val day = DAY.minusDays(2)
        record("Iron", day, zone = ZoneId.of("Asia/Tokyo"))
        assertEquals(day.atTime(8, 5), shown.days.getValue(day).single().doses.single().answered)
    }

    @Test
    fun `months go back to the first dose, and forward to the present one`() {
        app.add("Iron", "08:00")
        record("Iron", LocalDate.of(2026, 11, 20))
        processor.dispatch(HistoryIntent.ShowLater)
        assertEquals(january, shown.month)
        repeat(3) { processor.dispatch(HistoryIntent.ShowEarlier) }
        assertEquals(YearMonth.of(2026, 11), shown.month)
        assertEquals(LocalDate.of(2026, 11, 20), processor.state.chosen)
        assertEquals(setOf(LocalDate.of(2026, 11, 20)), shown.days.keys)

        processor.dispatch(HistoryIntent.ShowLater)
        assertEquals(emptyMap(), shown.days)
        assertEquals(LocalDate.of(2026, 12, 31), processor.state.chosen)
        processor.dispatch(HistoryIntent.ShowLater)
        assertEquals(january, shown.month)
        assertNull(processor.state.chosen)
    }

    @Test
    fun `only a day of the month that is shown can be chosen`() {
        app.add("Iron", "08:00")
        processor.dispatch(HistoryIntent.Choose(DAY.plusDays(3)))
        processor.dispatch(HistoryIntent.Choose(DAY.plusMonths(1)))
        assertEquals(DAY.plusDays(3), processor.state.chosen)
        processor.dispatch(HistoryIntent.Choose(DAY))
        assertNull(processor.state.chosen)
    }

    @Test
    fun `the calendar and the list show the same month, and the chosen day stays`() {
        app.add("Iron", "08:00")
        record("Iron", LocalDate.of(2026, 11, 20))
        processor.dispatch(HistoryIntent.Choose(january.atDay(5)))
        processor.dispatch(HistoryIntent.ShowAs(isList = true))
        processor.dispatch(HistoryIntent.ShowAs(isList = false))
        assertEquals(january.atDay(5), processor.state.chosen)
        processor.dispatch(HistoryIntent.ShowEarlier)
        processor.dispatch(HistoryIntent.ShowAs(isList = true))
        assertEquals(YearMonth.of(2026, 12), shown.month)
        assertEquals(shown.entries(), processor.state.entries)
        processor.dispatch(HistoryIntent.ShowEarlier)
        processor.dispatch(HistoryIntent.ShowAs(isList = false))
        assertEquals(YearMonth.of(2026, 11), shown.month)
    }

    @Test
    fun `at midnight today moves on, and another chosen day stays`() {
        app.add("Iron", "08:00")
        assertEquals(DAY, shown.today)
        app.moveTo("00:01", DAY.plusDays(1))
        assertEquals(DAY.plusDays(1), shown.today)
        assertNull(processor.state.chosen)
        processor.dispatch(HistoryIntent.Choose(DAY))
        app.moveTo("00:01", DAY.plusDays(2))
        assertEquals(DAY, processor.state.chosen)
    }

    @Test
    fun `the month and the day are kept when Android ends the process`() {
        app.add("Iron", "08:00")
        record("Iron", LocalDate.of(2026, 12, 20))
        processor.dispatch(HistoryIntent.ShowEarlier)
        processor.dispatch(HistoryIntent.Choose(LocalDate.of(2026, 12, 3)))
        processor.dispatch(HistoryIntent.ShowAs(isList = true))
        val saved = Json.encodeToString(HistoryState.serializer(), processor.state)
        val restored = HistoryProcessor(app.history, app.accounts)
        restored.restoreState(Json.decodeFromString(HistoryState.serializer(), saved))
        restored.dispatch(HistoryIntent.Show)
        assertEquals(processor.state, restored.state)
    }

    @Test
    fun `the account button leads to the settings`() {
        val effects = app.effectsOf(processor)
        processor.dispatch(HistoryIntent.OpenSettings)
        assertEquals(listOf<HistoryEffect>(HistoryEffect.ShowSettings), effects)
    }
}
