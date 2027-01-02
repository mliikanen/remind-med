package com.mikonoma.remindmed.today

import com.mikonoma.remindmed.Phone
import com.mikonoma.remindmed.Problem
import com.mikonoma.remindmed.SnoozeChoice
import com.mikonoma.remindmed.SnoozeIntent
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.TestApp.Companion.dose
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.meds.MedQuestion
import com.mikonoma.remindmed.meds.MedsIntent
import com.mikonoma.remindmed.meds.MedsProcessor
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import org.junit.Rule
import java.time.Duration
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TodayProcessorTest {
    @get:Rule
    val app = TestApp()

    private val phone = object : Phone {
        var found = listOf(Problem.VOLUME)
        var isAhead = false

        override fun problems() = found

        override fun isNotificationQuestionAhead() = isAhead

        override fun onNotificationsExplained() {
            isAhead = false
        }
    }
    private val processor by lazy { TodayProcessor(app.reminders, phone, app.accounts) }

    private fun states() = processor.state.day?.groups.orEmpty().flatMap { it.doses }.associate { it.name to it.state }

    @Test
    fun `without meds`() {
        val day = assertNotNull(processor.state.day)
        assertEquals(DAY, day.date)
        assertFalse(day.hasMeds)
        assertNull(day.next)
    }

    @Test
    fun `a due dose is in the reminder only, until it is answered`() {
        app.add("Iron", "08:00", "20:00")
        assertTrue(processor.state.reminder.doses.isEmpty())
        assertEquals(DAY.atTime(8, 0), processor.state.day?.next)

        app.moveTo("08:00")
        assertEquals(listOf("Iron"), processor.state.reminder.meds?.map { it.name })
        assertEquals(mapOf("Iron" to DoseState.UPCOMING), states())

        processor.dispatch(TodayIntent.AnswerDoses(setOf(dose("Iron", "08:00")), Answer.TAKEN))
        assertTrue(processor.state.reminder.doses.isEmpty())
        assertEquals(listOf(DoseState.TAKEN, DoseState.UPCOMING), processor.state.day?.groups?.map { it.doses.single().state })
        assertEquals(true, processor.state.day?.hasMore)
    }

    @Test
    fun `the note of a due med opens and closes, and is closed once it is answered`() {
        app.add("Iron", "08:00", note = "With food")
        app.add("Zinc", "08:00")
        app.moveTo("08:00")
        val iron = dose("Iron", "08:00")
        assertEquals(listOf("With food", ""), processor.state.reminder.meds?.sortedBy { it.name }?.map { it.note })
        assertTrue(processor.state.openNotes.isEmpty())
        processor.dispatch(TodayIntent.ToggleNote(iron))
        assertEquals(setOf(iron), processor.state.openNotes)
        processor.dispatch(TodayIntent.ToggleNote(iron))
        assertTrue(processor.state.openNotes.isEmpty())
        processor.dispatch(TodayIntent.ToggleNote(iron))
        processor.dispatch(TodayIntent.AnswerDoses(setOf(iron), Answer.TAKEN))
        assertTrue(processor.state.openNotes.isEmpty())
    }

    @Test
    fun `nothing more once the last dose is answered`() {
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        processor.dispatch(TodayIntent.AnswerDoses(setOf(dose("Iron", "08:00")), Answer.SKIPPED))
        assertEquals(false, processor.state.day?.hasMore)
        assertEquals(mapOf("Iron" to DoseState.SKIPPED), states())
    }

    @Test
    fun `during a call it waits, and can be snoozed or answered`() {
        app.add("Iron", "08:00")
        app.isInCall = true
        app.moveTo("08:00")
        assertEquals(Phase.Held, processor.state.reminder.phase)
        processor.dispatch(TodayIntent.Snooze(SnoozeIntent.Press(isUp = true)))
        assertIs<Phase.Snoozed>(processor.state.reminder.phase)
        processor.dispatch(TodayIntent.AnswerDoses(setOf(dose("Iron", "08:00")), Answer.TAKEN))
        assertTrue(processor.state.reminder.doses.isEmpty())
    }

    @Test
    fun `what comes due during a snooze is shown, and can be answered`() {
        app.add("Iron", "08:00")
        app.add("Zinc", "08:31")
        app.moveTo("08:25")
        processor.dispatch(TodayIntent.Snooze(SnoozeIntent.Press(isUp = true)))
        app.moveTo("08:31")
        assertEquals(listOf("Iron", "Zinc"), processor.state.reminder.meds?.map { it.name })
        processor.dispatch(TodayIntent.AnswerDoses(setOf(dose("Zinc", "08:31")), Answer.TAKEN))
        assertEquals(listOf("Iron"), processor.state.reminder.meds?.map { it.name })
        assertIs<Phase.Snoozed>(processor.state.reminder.phase)
    }

    @Test
    fun `snooze`() {
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        assertTrue(processor.state.reminder.canSnooze)
        processor.dispatch(TodayIntent.Snooze(SnoozeIntent.Press(isUp = true)))
        assertIs<Phase.Snoozed>(processor.state.reminder.phase)
    }

    @Test
    fun `another length can be chosen`() {
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        processor.dispatch(TodayIntent.Snooze(SnoozeIntent.Choose))
        assertEquals(SnoozeChoice(), processor.state.choosing)
        assertIs<Phase.Snoozed>(processor.state.reminder.phase)
        processor.dispatch(TodayIntent.Snooze(SnoozeIntent.PickHours(0)))
        processor.dispatch(TodayIntent.Snooze(SnoozeIntent.PickMinutes(45)))
        processor.dispatch(TodayIntent.Snooze(SnoozeIntent.Confirm))
        assertNull(processor.state.choosing)
        assertEquals(Duration.ofMinutes(45), assertIs<Phase.Snoozed>(processor.state.reminder.phase).length)
        processor.dispatch(TodayIntent.Snooze(SnoozeIntent.Choose))
        app.moveTo("08:45")
        assertNull(processor.state.choosing)
    }

    @Test
    fun `others wait for a med taken on its own, and ring together after it`() {
        app.add("Thyroxine", "08:00", wait = Duration.ofMinutes(30))
        app.add("Iron", "08:00")
        app.add("Zinc", "08:10")
        app.moveTo("08:10")
        assertEquals(listOf("Thyroxine"), processor.state.reminder.meds?.map { it.name })
        assertEquals(2, processor.state.reminder.waiting.doses.size)
        assertNull(processor.state.reminder.waiting.until)

        processor.dispatch(TodayIntent.AnswerDoses(setOf(dose("Thyroxine", "08:00")), Answer.TAKEN))
        assertTrue(processor.state.reminder.doses.isEmpty())
        assertEquals(DAY.atTime(8, 40).toInstant(ZoneOffset.UTC), processor.state.reminder.waiting.until)

        app.moveTo("08:40")
        assertEquals(setOf("Iron", "Zinc"), processor.state.reminder.meds?.map { it.name }?.toSet())
    }

    @Test
    fun `pausing a med that rings ends the alarm, and the dose is skipped`() {
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        MedsProcessor(app.reminders, app.accounts).apply {
            dispatch(MedsIntent.Show)
            dispatch(MedsIntent.Ask(MedQuestion.Pause(MedId("Iron"), "Iron")))
            dispatch(MedsIntent.Confirm)
        }
        assertEquals<Phase>(Phase.Idle, processor.state.reminder.phase)
        assertEquals(mapOf("Iron" to DoseState.SKIPPED), states())
        assertNull(processor.state.day?.next)
    }

    @Test
    fun `left open, it follows the clock into the next day`() {
        assertEquals(DAY, processor.state.day?.date)
        app.moveTo("00:00", DAY.plusDays(1))
        assertEquals(DAY.plusDays(1), processor.state.day?.date)
    }

    @Test
    fun `before the first unlock there are no names, and nothing of the day`() {
        app.add("Iron", "08:00")
        app.lock()
        app.moveTo("08:00")
        assertNull(processor.state.day)
        assertEquals(setOf(dose("Iron", "08:00")), processor.state.reminder.doses)
        assertNull(processor.state.reminder.meds)
        app.unlock()
        assertEquals(listOf("Iron"), processor.state.reminder.meds?.map { it.name })
        assertNotNull(processor.state.day)
    }

    @Test
    fun `problems wait until notifications are explained and asked for`() {
        phone.isAhead = true
        val effects = app.effectsOf(processor)
        processor.dispatch(TodayIntent.CheckPhone)
        assertTrue(processor.state.isExplainingNotifications)
        assertEquals(emptyList(), processor.state.problems)

        processor.dispatch(TodayIntent.AllowNotifications)
        assertFalse(processor.state.isExplainingNotifications)
        assertEquals(listOf<TodayEffect>(TodayEffect.AskForNotifications), effects)

        // As after Android's question.
        processor.dispatch(TodayIntent.CheckPhone)
        assertEquals(listOf(Problem.VOLUME), processor.state.problems)
        processor.dispatch(TodayIntent.Fix(Problem.VOLUME))
        assertEquals<TodayEffect>(TodayEffect.ShowSettings(Problem.VOLUME), effects.last())

        phone.found = emptyList()
        processor.dispatch(TodayIntent.CheckPhone)
        assertEquals(emptyList(), processor.state.problems)
    }
}
