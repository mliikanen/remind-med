package com.mikonoma.remindmed.meds

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Suggestion
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.notes.ChosenModel
import com.mikonoma.remindmed.reminder.MedId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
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

private fun answer(kind: String = "schedule", timesADay: Int? = null, amount: String? = null, doses: String = "", forDays: Int? = null) =
    """{"kind":"$kind","name":"Thyroxine","days":"every_day","weekdays":[],"every_days":null,"days_on":null,"days_off":null,"doses":[$doses],""" +
        """"times_a_day":$timesADay,"amount_each_time":${amount?.let { "\"$it\"" }},"for_days":$forDays,"apart_from_others":false,"others_wait_minutes":null}"""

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

    private fun form(med: String? = "Iron", note: String = this.note) =
        MedFormProcessor(med?.let(::MedId), app.reminders, app.notes, app.engineSettings, app.connecting, app.labels).apply {
            dispatch(MedFormIntent.Show)
            dispatch(MedFormIntent.Change(draft.copy(note = note)))
        }

    /** As when Android has ended the process and the user comes back. */
    private fun restored(form: MedFormProcessor): MedFormProcessor {
        val saved = Json.encodeToString(MedFormState.serializer(), form.state)
        form.close()
        return MedFormProcessor(MedId("Iron"), app.reminders, app.notes, app.engineSettings, app.connecting, app.labels).apply {
            restoreState(Json.decodeFromString(MedFormState.serializer(), saved))
            dispatch(MedFormIntent.Show)
        }
    }

    private val MedFormProcessor.draft get() = assertNotNull(state.draft)
    private val MedFormProcessor.doses get() = draft.times.map { "${it.time} ${it.amount}" }

    @Test
    fun `it changes what the note says, shows it, and saves nothing`() {
        val form = form()
        assertEquals("Service one", form.state.service?.name)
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

    private val MedFormProcessor.highlighted
        get() = state.highlights.run {
            val (clocks, amounts) = draft.times.filter { it.id in clockTimes }.map { "${it.time}" } to draft.times.filter { it.id in amounts }.map { it.amount }
            fields.map { it.name } + clocks + amounts
        }

    @Test
    fun `a new med's filled in values are highlighted, and not what the user entered or the form had`() {
        app.onNote = {
            HttpResponse(
                200,
                answer(doses = """{"at":"morning","clock":null,"amount":"1 tabletti"},{"at":"evening","clock":null,"amount":"2 tablettia"}""", forDays = 10),
            )
        }
        val form = form(med = null, note = "1 tabletti aamulla ja 2 tablettia illalla 10 päivän ajan")
        form.dispatch(MedFormIntent.Change(form.draft.copy(name = "Kefalex")))
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("LAST_DAY", "08:00", "20:00", "1 tabletti", "2 tablettia"), form.highlighted)

        form.dispatch(MedFormIntent.Save)
        val again = form(med = form.draft.id)
        assertEquals("Kefalex", again.draft.name)
        assertEquals(emptyList(), again.highlighted)
    }

    @Test
    fun `times that the app chose are highlighted too`() {
        val form = form(med = null, note = "Thyroxine $note")
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("NAME", "08:00", "20:00", "2 tablettia", "2 tablettia"), form.highlighted)
    }

    @Test
    fun `highlights stay until their value is changed, or filling in is undone`() {
        val form = form()
        assertEquals(emptyList(), form.highlighted)
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("2 tablettia", "2 tablettia"), form.highlighted)
        form.dispatch(MedFormIntent.Change(form.draft.run { with(times.first().copy(amount = "1 tabletti")) }))
        assertEquals(listOf("2 tablettia"), form.highlighted)

        // The first amount is filled in again, and undoing that leaves the second one as it was.
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("2 tablettia", "2 tablettia"), form.highlighted)
        form.dispatch(MedFormIntent.UndoFillIn)
        assertEquals(listOf("07:00 1 tabletti", "19:00 2 tablettia"), form.doses)
        assertEquals(listOf("2 tablettia"), form.highlighted)
        assertEquals(form.highlighted, restored(form).highlighted)
    }

    @Test
    fun `filling in twice, and failing to, keep the highlights`() {
        val form = form()
        repeat(2) { form.dispatch(MedFormIntent.FillInFromNote) }
        assertEquals(emptyList(), form.state.changes)
        app.onNote = { throw IOException() }
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("2 tablettia", "2 tablettia"), form.highlighted)
    }

    @Test
    fun `turning to a value removes only its highlight, and changes nothing else`() {
        val form = form(med = null, note = "Thyroxine $note")
        form.dispatch(MedFormIntent.FillInFromNote)
        val filled = form.state
        form.dispatch(MedFormIntent.Change(form.draft.copy()))
        assertEquals(filled, form.state)
        val (first, second) = form.draft.times.map { it.id }
        form.dispatch(MedFormIntent.TurnTo(Highlights(fields = setOf(Highlights.Field.NAME))))
        assertEquals(listOf("08:00", "20:00", "2 tablettia", "2 tablettia"), form.highlighted)
        form.dispatch(MedFormIntent.TurnTo(Highlights(clockTimes = setOf(first))))
        form.dispatch(MedFormIntent.TurnTo(Highlights(amounts = setOf(second))))
        assertEquals(Highlights(clockTimes = setOf(second), amounts = setOf(first)), form.state.highlights)
        assertEquals(filled, form.state.copy(highlights = filled.highlights))

        // What the user turned to isn't highlighted again by the same note.
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("20:00", "2 tablettia"), form.highlighted)
    }

    @Test
    fun `after turning to a value, undoing still works, also when Android ended the process`() {
        val form = form()
        val before = form.draft
        form.dispatch(MedFormIntent.FillInFromNote)
        form.dispatch(MedFormIntent.TurnTo(Highlights(amounts = setOf(form.draft.times.first().id))))
        val restored = restored(form)
        assertEquals(listOf("2 tablettia"), restored.highlighted)
        restored.dispatch(MedFormIntent.UndoFillIn)
        assertEquals(before to emptyList(), restored.draft to restored.highlighted)
    }

    @Test
    fun `turning to a value doesn't end a request`() {
        val reply = CompletableDeferred<HttpResponse>()
        app.onNote = { reply.await() }
        val form = form()
        form.dispatch(MedFormIntent.FillInFromNote)
        form.dispatch(MedFormIntent.TurnTo(Highlights(fields = setOf(Highlights.Field.NAME))))
        assertTrue(form.state.isFillingIn)
        reply.complete(HttpResponse(200, answer(timesADay = 2, amount = "2 tablettia")))
        assertEquals(listOf("2 tablettia", "2 tablettia"), form.highlighted)
    }

    @Test
    fun `got it clears every highlight and the list, and keeps the values`() {
        val form = form()
        form.dispatch(MedFormIntent.FillInFromNote)
        val filled = form.draft
        // Also those from an earlier filling.
        form.dispatch(MedFormIntent.FillInFromNote)
        form.dispatch(MedFormIntent.GotIt)
        assertEquals(emptyList(), form.highlighted)
        assertNull(form.state.fillIn)
        form.dispatch(MedFormIntent.UndoFillIn)
        assertEquals(filled, form.draft)
        assertEquals(form.state, restored(form).state)
    }

    @Test
    fun `nothing to change`() {
        val form = form(note = "1 tablet 2 kertaa")
        app.onNote = { HttpResponse(200, answer(timesADay = 2, amount = "1 tablet")) }
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(emptyList(), form.state.changes)
        assertEquals(emptyList(), form.highlighted)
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

    private fun signIn(effects: List<MedFormEffect>, code: String? = "code-1") = runBlocking {
        val page = assertIs<MedFormEffect.OpenPage>(effects.last())
        app.connecting.finish(page.url.substringAfter("state="), code)
    }

    /** Answers a sign-in's code with a key, and a note as usual. */
    private fun answerBoth(sent: MutableList<String>) {
        app.onNote = {
            sent += it
            HttpResponse(200, if (it == "code-1") TestApp.KEY else answer(timesADay = 2, amount = "2 tablettia"))
        }
    }

    @Test
    fun `the first time it connects, lets the user choose a model, and goes on by itself`() {
        app.stored.clear()
        val sent = mutableListOf<String>().also(::answerBoth)
        val form = form()
        val effects = app.effectsOf(form)
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals<FillIn?>(FillIn.NeedsConnecting, form.state.fillIn)
        assertEquals(emptyList(), effects)
        form.dispatch(MedFormIntent.Connect)
        signIn(effects)
        assertEquals<MedFormEffect>(MedFormEffect.ShowModels, effects.last())
        assertEquals(listOf("code-1"), sent)
        runBlocking { app.engineSettings.chooseModel("one", ChosenModel("tested", "Tested 1")) }
        assertEquals(listOf("code-1", note), sent)
        assertIs<FillIn.Done>(form.state.fillIn)
        assertEquals(listOf("07:00 2 tablettia", "19:00 2 tablettia"), form.doses)

        form.dispatch(MedFormIntent.UndoFillIn)
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(3, sent.size)
        assertEquals(2, effects.size)
    }

    @Test
    fun `without approval or a model nothing is sent, and the form is as it was`() {
        app.stored.clear()
        val sent = mutableListOf<String>().also(::answerBoth)
        val form = form()
        val before = form.draft
        val effects = app.effectsOf(form)
        form.dispatch(MedFormIntent.Connect)
        signIn(effects, code = null)
        assertEquals(emptyList(), sent)

        form.dispatch(MedFormIntent.Connect)
        signIn(effects)
        // The user closes the list of models without choosing, and asks again.
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals<MedFormEffect>(MedFormEffect.ShowModels, effects.last())
        assertEquals(listOf("code-1"), sent)
        assertEquals(before, form.draft)
    }

    @Test
    fun `once the user does something else, connecting no longer sends the note`() {
        val others = listOf<(MedFormProcessor) -> Unit>(
            { it.dispatch(MedFormIntent.Change(it.draft.copy(name = "Iron plus"))) },
            { it.dispatch(MedFormIntent.OpenSettings) },
        )
        for (other in others) {
            app.stored.clear()
            val sent = mutableListOf<String>().also(::answerBoth)
            val form = form()
            form.dispatch(MedFormIntent.Connect)
            other(form)
            app.setUpEngine()
            assertEquals(emptyList(), sent)
        }
    }

    @Test
    fun `it goes on also when Android ended the process while the user was in the browser`() {
        app.stored.clear()
        val sent = mutableListOf<String>().also(::answerBoth)
        val form = form()
        form.dispatch(MedFormIntent.Connect)
        val saved = Json.encodeToString(MedFormState.serializer(), form.state)
        form.close()
        app.setUpEngine()
        assertEquals(emptyList(), sent)
        val restored = MedFormProcessor(MedId("Iron"), app.reminders, app.notes, app.engineSettings, app.connecting, app.labels)
        restored.restoreState(Json.decodeFromString(MedFormState.serializer(), saved))
        restored.dispatch(MedFormIntent.Show)
        assertEquals(listOf(note), sent)
        assertIs<FillIn.Done>(restored.state.fillIn)
    }

    @Test
    fun `another model is the user's choice, and then it tries again`() {
        val form = form()
        val effects = app.effectsOf(form)
        app.onNote = { HttpResponse(FailureKind.MODEL_GONE.ordinal, "") }
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals("Tested 1", form.state.service?.model?.name)
        app.onNote = { HttpResponse(200, answer(timesADay = 2, amount = "2 tablettia")) }
        form.dispatch(MedFormIntent.ChooseModel)
        assertEquals(listOf<MedFormEffect>(MedFormEffect.ShowModels), effects)
        runBlocking { app.engineSettings.chooseModel("one", ChosenModel("candidate", "Candidate 1")) }
        assertIs<FillIn.Done>(form.state.fillIn)
        assertEquals(false, form.state.service?.isModelTested)
    }

    /** Each request can cost the user something, so the model they are replacing gets none. */
    @Test
    fun `when Android ends the process while another model is chosen, nothing goes to the one before`() {
        val sent = mutableListOf<String>().also(::answerBoth)
        val form = form()
        form.dispatch(MedFormIntent.ChooseModel)
        val restored = restored(form)
        assertEquals(emptyList(), sent)
        runBlocking { app.engineSettings.chooseModel("one", ChosenModel("candidate", "Candidate 1")) }
        assertEquals(listOf(note), sent)
        assertIs<FillIn.Done>(restored.state.fillIn)
    }

    @Test
    fun `when Android ends the process while connecting again, nothing is sent with the key before`() {
        val sent = mutableListOf<String>().also(::answerBoth)
        val form = form()
        form.dispatch(MedFormIntent.Connect)
        val restored = restored(form)
        assertEquals(emptyList(), sent)
        runBlocking { app.engineSettings.connect("one", assertNotNull(ApiKey.of("sk-another-9876543210"))) }
        assertEquals(listOf(note), sent)
        assertIs<FillIn.Done>(restored.state.fillIn)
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
        val form = form()
        val before = form.draft
        form.dispatch(MedFormIntent.FillInFromNote)
        val state = form.state
        val filled = restored(form)
        assertEquals(state, filled.state)
        assertIs<FillIn.Done>(filled.state.fillIn)
        filled.dispatch(MedFormIntent.UndoFillIn)
        assertEquals(before, filled.draft)

        app.onNote = { awaitCancellation() }
        filled.dispatch(MedFormIntent.FillInFromNote)
        assertTrue(filled.state.isFillingIn)
        app.onNote = { error("Asked again") }
        val waiting = restored(filled)
        assertFalse(waiting.state.isFillingIn)
        assertNull(waiting.state.fillIn)
    }
}
