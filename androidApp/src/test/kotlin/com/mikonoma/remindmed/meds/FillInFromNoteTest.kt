package com.mikonoma.remindmed.meds

import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Suggestion
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.reminder.MedId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.serialization.json.Json
import org.junit.Rule
import java.io.IOException
import java.time.LocalTime
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun answer(kind: String = "schedule", timesADay: Int? = null, amount: String? = null) =
    """{"kind":"$kind","name":"Thyroxine","days":"every_day","weekdays":[],"every_days":null,"days_on":null,"days_off":null,"doses":[],""" +
        """"times_a_day":$timesADay,"amount_each_time":${amount?.let { "\"$it\"" }},"for_days":null}"""

/** Filling in the med form, with everything real but the engine's answers. */
class FillInFromNoteTest {
    @get:Rule
    val app = TestApp()

    private val note = "2 tablettia 2 kertaa päivässä"

    @BeforeTest
    fun setUp() {
        app.setUpEngine()
        app.add("Iron", "07:00", "19:00")
        app.onNote = { HttpResponse(200, answer(timesADay = 2, amount = "2 tablettia")) }
    }

    private fun form(med: String? = "Iron", note: String = this.note) = MedFormProcessor(med?.let(::MedId), app.reminders, app.notes).apply {
        dispatch(MedFormIntent.Show)
        dispatch(MedFormIntent.Change(draft.copy(note = note)))
    }

    private val MedFormProcessor.draft get() = assertNotNull(state.draft)
    private val MedFormProcessor.doses get() = draft.times.map { "${it.time} ${it.amount}" }

    @Test
    fun `it changes what the note says, shows it, and saves nothing`() {
        val form = form()
        assertEquals("Engine one", form.state.engine)
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("07:00 2 tablettia", "19:00 2 tablettia"), form.doses)
        assertEquals("Iron", form.draft.name)
        assertEquals(2, form.state.changes?.size)
        assertFalse(form.state.isFillingIn)
        assertNotNull(form.state.proposals)
        assertEquals(listOf("1 tablet", "1 tablet"), form(note = "").draft.times.map { it.amount })
    }

    @Test
    fun `only the note is sent, and only when asked`() {
        val sent = mutableListOf<String>()
        app.onNote = {
            sent += it
            throw IOException()
        }
        val form = form()
        assertEquals(emptyList(), sent)
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf(note), sent)
        form.dispatch(MedFormIntent.Change(form.draft.copy(note = " \n")))
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(1, sent.size)
    }

    @Test
    fun `a new med's default time isn't the user's, until they change it`() {
        val form = form(med = null)
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("08:00 2 tablettia", "20:00 2 tablettia"), form.doses)
        assertTrue(form.draft.times.all { it.isChosenByApp })

        val own = form(med = null)
        own.dispatch(MedFormIntent.Change(own.draft.run { copy(times = listOf(times.single().at(LocalTime.of(7, 0)))).withAnotherTime() }))
        own.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("07:00 2 tablettia", "11:00 2 tablettia"), own.doses)
    }

    @Test
    fun `undoing returns everything, until the form is changed again`() {
        val form = form()
        val before = form.draft
        form.dispatch(MedFormIntent.FillInFromNote)
        form.dispatch(MedFormIntent.UndoFillIn)
        assertEquals(before, form.draft)
        assertNull(form.state.fillIn)

        form.dispatch(MedFormIntent.FillInFromNote)
        val changed = form.draft.copy(name = "Iron plus")
        form.dispatch(MedFormIntent.Change(changed))
        assertNull(form.state.fillIn)
        form.dispatch(MedFormIntent.UndoFillIn)
        assertEquals(changed, form.draft)
    }

    @Test
    fun `nothing to change`() {
        val form = form(note = "1 tablet 2 kertaa")
        app.onNote = { HttpResponse(200, answer(timesADay = 2, amount = "1 tablet")) }
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(emptyList(), form.state.changes)
    }

    @Test
    fun `what the app can't set up leaves the form as it was`() {
        for ((kind, reason) in listOf("when_needed" to Suggestion.None.WHEN_NEEDED, "changes_over_time" to Suggestion.None.CHANGES_OVER_TIME)) {
            app.onNote = { HttpResponse(200, answer(kind)) }
            val form = form()
            val before = form.draft
            form.dispatch(MedFormIntent.FillInFromNote)
            assertEquals(before to FillIn.NotPossible(reason), form.draft to form.state.fillIn)
        }
    }

    @Test
    fun `each failure leaves the form as it was, and it can still be saved`() {
        val failures = mapOf<FailureKind, suspend (String) -> HttpResponse>(FailureKind.NO_CONNECTION to { throw IOException() }) +
            FailureKind.entries.drop(1).associateWith { kind -> { _: String -> HttpResponse(kind.ordinal, "") } } +
            // An amount that the note doesn't have.
            (FailureKind.UNREADABLE to { _: String -> HttpResponse(200, answer(timesADay = 2, amount = "3 tablettia")) })
        for ((kind, reply) in failures) {
            app.onNote = reply
            val form = form()
            val before = form.draft
            form.dispatch(MedFormIntent.FillInFromNote)
            assertEquals(before to FillIn.Failed(kind), form.draft to form.state.fillIn)
            form.dispatch(MedFormIntent.Save)
            assertEquals(note, form().draft.note)
        }
    }

    @Test
    fun `without an engine it leads to the settings`() {
        app.stored.clear()
        val form = form()
        val effects = app.effectsOf(form)
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals<FillIn?>(FillIn.NoEngine, form.state.fillIn)
        form.dispatch(MedFormIntent.OpenSettings)
        assertEquals(listOf<MedFormEffect>(MedFormEffect.ShowSettings), effects)
    }

    @Test
    fun `cancelling, changing the note and leaving end the request`() {
        val ends = listOf<(MedFormProcessor) -> Unit>(
            { it.dispatch(MedFormIntent.CancelFillIn) },
            { it.dispatch(MedFormIntent.Change(it.draft.copy(note = "another"))) },
            { it.close() },
        )
        for (end in ends) {
            val ended = CompletableDeferred<Unit>()
            app.onNote = {
                try {
                    awaitCancellation()
                } finally {
                    ended.complete(Unit)
                }
            }
            val form = form()
            form.dispatch(MedFormIntent.FillInFromNote)
            assertTrue(form.state.isFillingIn)
            val times = form.draft.times
            end(form)
            assertTrue(ended.isCompleted)
            assertEquals(times to null, form.draft.times to form.state.fillIn)
            if (!form.isClosed) assertFalse(form.state.isFillingIn)
        }
    }

    @Test
    fun `another change while waiting is kept`() {
        val reply = CompletableDeferred<HttpResponse>()
        app.onNote = { reply.await() }
        val form = form()
        form.dispatch(MedFormIntent.FillInFromNote)
        form.dispatch(MedFormIntent.Change(form.draft.copy(name = "Iron plus")))
        assertTrue(form.state.isFillingIn)
        reply.complete(HttpResponse(200, answer(timesADay = 2, amount = "2 tablettia")))
        assertEquals("Iron plus", form.draft.name)
        assertEquals(listOf("07:00 2 tablettia", "19:00 2 tablettia"), form.doses)
    }

    @Test
    fun `when Android ends the process, undoing still works, but a request isn't repeated`() {
        fun restored(form: MedFormProcessor) = MedFormProcessor(MedId("Iron"), app.reminders, app.notes).apply {
            restoreState(Json.decodeFromString(MedFormState.serializer(), Json.encodeToString(MedFormState.serializer(), form.state)))
            dispatch(MedFormIntent.Show)
        }
        val form = form()
        val before = form.draft
        form.dispatch(MedFormIntent.FillInFromNote)
        val filled = restored(form)
        assertEquals(form.state, filled.state)
        assertIs<FillIn.Done>(filled.state.fillIn)
        filled.dispatch(MedFormIntent.UndoFillIn)
        assertEquals(before, filled.draft)

        app.onNote = { awaitCancellation() }
        form.dispatch(MedFormIntent.FillInFromNote)
        assertTrue(form.state.isFillingIn)
        app.onNote = { error("Asked again") }
        val waiting = restored(form)
        assertFalse(waiting.state.isFillingIn)
        assertNull(waiting.state.fillIn)
    }
}
