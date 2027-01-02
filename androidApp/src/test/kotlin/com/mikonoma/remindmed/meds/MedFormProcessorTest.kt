package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.reminder.MedId
import kotlinx.serialization.json.Json
import org.junit.Rule
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MedFormProcessorTest {
    @get:Rule
    val app = TestApp()

    private fun form(med: String? = null) =
        MedFormProcessor(med?.let(::MedId), app.reminders, app.notes, app.engineSettings, app.connecting, app.labels).apply {
            dispatch(MedFormIntent.Show)
        }

    private fun meds() = MedsProcessor(app.reminders, app.accounts).apply { dispatch(MedsIntent.Show) }

    private val MedFormProcessor.draft get() = assertNotNull(state.draft)

    @Test
    fun `a new med starts today`() {
        val form = form()
        assertEquals(DAY, form.draft.start)
        assertFalse(form.state.hasEdits)
    }

    @Test
    fun `it is saved once nothing is missing`() {
        val form = form()
        val effects = app.effectsOf(form)
        form.dispatch(MedFormIntent.Save)
        assertEquals(setOf(DraftProblem.NO_NAME), form.state.problems)
        assertEquals(emptyList(), effects)

        form.dispatch(MedFormIntent.Change(form.draft.copy(name = "Iron")))
        assertEquals(emptySet(), form.state.problems)
        form.dispatch(MedFormIntent.Save)
        assertEquals(listOf<MedFormEffect>(MedFormEffect.Close), effects)
        assertEquals(listOf("Iron"), meds().state.meds.map { it.med.name })
    }

    @Test
    fun `a med is edited in place`() {
        app.add("Iron", "08:00")
        val form = form("Iron")
        form.dispatch(MedFormIntent.Change(form.draft.copy(name = "Iron plus")))
        form.dispatch(MedFormIntent.Save)
        assertEquals(listOf(MedId("Iron") to "Iron plus"), meds().state.meds.map { it.med.id to it.med.name })
    }

    @Test
    fun `a note is kept exactly as entered`() {
        val note = listOf(" 1 tabletti aamulla,", "2 illalla.", "", "Ruoan kanssa. ").joinToString("\n")
        app.add("Iron", "08:00")
        val form = form("Iron")
        assertEquals("", form.draft.note)
        form.dispatch(MedFormIntent.Change(form.draft.copy(note = note)))
        form.dispatch(MedFormIntent.Save)
        assertEquals(note, form("Iron").draft.note)
    }

    @Test
    fun `leaving with edits asks first`() {
        val form = form()
        val effects = app.effectsOf(form)
        form.dispatch(MedFormIntent.Change(form.draft.copy(name = "Iron")))
        form.dispatch(MedFormIntent.Leave)
        assertTrue(form.state.isAskingToDiscard)
        form.dispatch(MedFormIntent.KeepEditing)
        assertFalse(form.state.isAskingToDiscard)
        assertEquals(emptyList(), effects)

        form.dispatch(MedFormIntent.Leave)
        form.dispatch(MedFormIntent.Discard)
        assertEquals(listOf<MedFormEffect>(MedFormEffect.Close), effects)
        assertEquals(emptyList(), app.engine.state.value.schedules)
    }

    @Test
    fun `leaving without edits closes at once`() {
        val form = form()
        val effects = app.effectsOf(form)
        form.dispatch(MedFormIntent.Leave)
        assertEquals(listOf<MedFormEffect>(MedFormEffect.Close), effects)
    }

    @Test
    fun `it says with which meds each time rings, while the times make sense`() {
        app.add("Iron", "08:00")
        val form = form()
        val time = form.draft.times.single()
        form.dispatch(MedFormIntent.Change(form.draft.copy(times = listOf(time.copy(time = LocalTime.of(8, 20))))))
        assertEquals(Proposal(DAY.atTime(8, 0), listOf("Iron")), form.state.proposals?.get(time.id))

        form.dispatch(MedFormIntent.Change(form.draft.copy(kind = DaysKind.WEEKDAYS)))
        assertNull(form.state.proposals)
    }

    @Test
    fun `what was entered is kept as time passes, and when Android ends the process`() {
        app.add("Iron", "08:00")
        val form = form("Iron")
        val entered = form.draft.copy(name = "Zinc", weekdays = setOf(DayOfWeek.FRIDAY), end = DAY, pausedUntil = DAY.plusDays(1))
        form.dispatch(MedFormIntent.Change(entered))
        app.moveTo("07:00")
        assertEquals(entered, form.draft)

        val saved = Json.encodeToString(MedFormState.serializer(), form.state)
        val restored = MedFormProcessor(MedId("Iron"), app.reminders, app.notes, app.engineSettings, app.connecting, app.labels)
        restored.restoreState(Json.decodeFromString(MedFormState.serializer(), saved))
        // As the screen does. The overview is known already, and doesn't change.
        restored.dispatch(MedFormIntent.Show)
        assertEquals(form.state, restored.state)
        assertTrue(restored.state.hasEdits)
    }
}
