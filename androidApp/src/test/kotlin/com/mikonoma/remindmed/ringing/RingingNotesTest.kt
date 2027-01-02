package com.mikonoma.remindmed.ringing

import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.dose
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RingingNotesTest {
    @get:Rule
    val app = TestApp()

    private var isLocked = false
    private val processor by lazy {
        app.add("Iron", "08:00")
        app.add("Magnesium", "08:00", note = WITH_FOOD)
        app.add("Zinc", "08:00", note = "In the evening")
        app.moveTo("08:00")
        RingingProcessor(app.reminders) { isLocked }
    }
    private val magnesium = dose("Magnesium", "08:00")
    private val zinc = dose("Zinc", "08:00")
    private val open get() = processor.state.openNotes

    private fun toggle() = processor.dispatch(RingingIntent.ToggleNote(magnesium))

    private fun notes() = processor.state.reminder.meds.orEmpty().associate { it.name to it.note }

    private fun statuses() = app.engine.state.value.doses.associate { it.id.med.value to it.status }

    @Test
    fun `each med has its own note, and none is open`() {
        assertEquals(mapOf("Iron" to "", "Magnesium" to WITH_FOOD, "Zinc" to "In the evening"), notes())
        assertEquals(emptySet(), open)
    }

    @Test
    fun `a note of only whitespace is none`() {
        app.add("Calcium", "08:00", note = " \n\n ")
        processor
        assertEquals("", notes()["Calcium"])
    }

    @Test
    fun `a note that is changed while the med is due shows as it is now`() {
        processor
        app.add("Magnesium", "08:00", note = "Without food")
        assertEquals("Without food", notes()["Magnesium"])
    }

    @Test
    fun `a med that is deleted while it is due has no note`() {
        processor
        app.reminders.edit { delete(MedId("Magnesium")) }
        assertEquals("", notes()["Magnesium"].orEmpty())
    }

    @Test
    fun `a tap opens a note and another closes it, and nothing is answered`() {
        toggle()
        assertEquals(setOf(magnesium), open)
        assertIs<Phase.Ringing>(processor.state.phase)
        assertTrue(statuses().values.all { it == DoseStatus.UNANSWERED })
        toggle()
        assertEquals(emptySet(), open)
    }

    @Test
    fun `answering the others opens nothing, and an answered med is no longer open`() {
        toggle()
        processor.dispatch(RingingIntent.AnswerDoses(setOf(dose("Iron", "08:00"), magnesium), Answer.TAKEN))
        assertEquals(setOf(zinc), processor.state.reminder.doses)
        assertEquals(emptySet(), open)
    }

    @Test
    fun `on a locked phone a note opens once it is unlocked, and the alarm goes on`() {
        isLocked = true
        val effects = app.effectsOf(processor)
        toggle()
        assertEquals(listOf<RingingEffect>(RingingEffect.AskToUnlock), effects)
        assertEquals(emptySet(), open)
        isLocked = false
        processor.dispatch(RingingIntent.Unlocked)
        assertEquals(setOf(magnesium), open)
        assertNull(processor.state.pendingNote)
        assertIs<Phase.Ringing>(processor.state.phase)
        assertTrue(statuses().values.all { it == DoseStatus.UNANSWERED })
    }

    @Test
    fun `a note stays closed if unlocking is cancelled, also at the next unlocking`() {
        isLocked = true
        toggle()
        processor.dispatch(RingingIntent.UnlockCancelled)
        isLocked = false
        processor.dispatch(RingingIntent.Unlocked)
        assertEquals(emptySet(), open)
    }

    @Test
    fun `a note stays closed while the phone is still locked`() {
        isLocked = true
        toggle()
        processor.dispatch(RingingIntent.Unlocked)
        app.moveTo("08:01")
        assertEquals(emptySet(), open)
        assertNull(processor.state.pendingNote)
    }

    @Test
    fun `an answer that waits is recorded also if a note is asked for after it`() {
        isLocked = true
        processor.dispatch(RingingIntent.AnswerDoses(setOf(zinc), Answer.TAKEN))
        toggle()
        isLocked = false
        processor.dispatch(RingingIntent.Unlocked)
        assertEquals(DoseStatus.TAKEN, statuses()["Zinc"])
        assertEquals(setOf(magnesium), open)
    }

    @Test
    fun `leaving the screen closes the notes`() {
        toggle()
        processor.dispatch(RingingIntent.ScreenLeft)
        assertEquals(emptySet(), open)
    }

    private companion object {
        const val WITH_FOOD = "With food.\nNot with milk."
    }
}
