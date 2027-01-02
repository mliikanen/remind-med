package com.mikonoma.remindmed.meds

import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.labels.ScannedLabel
import com.mikonoma.remindmed.labels.TextLine
import com.mikonoma.remindmed.labels.packageOfTestamed
import com.mikonoma.remindmed.labels.sticker
import com.mikonoma.remindmed.reminder.MedId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.Json
import org.junit.Rule
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Scanning a label in the med form, with everything real but the camera and the text recognition. */
class ScanLabelTest {
    @get:Rule
    val app = TestApp()

    private val sent = mutableListOf<String>()

    @BeforeTest
    fun setUp() {
        app.setUpEngine()
        app.add("Iron", "07:00")
        app.onNote = {
            sent += it
            CompletableDeferred<HttpResponse>().await()
        }
    }

    private fun closedForm(med: String?) = MedFormProcessor(med?.let(::MedId), app.reminders, app.notes, app.engineSettings, app.connecting, app.labels)

    private fun form(med: String? = null) = closedForm(med).apply { dispatch(MedFormIntent.Show) }

    /** Where the camera saves it. */
    private val photo get() = app.photos.resolve("label.jpg")

    /** The user takes a photo of what has these [lines]. */
    private fun MedFormProcessor.scan(lines: List<TextLine>) {
        app.onPhoto = { lines }
        photograph()
    }

    private fun MedFormProcessor.photograph() {
        dispatch(MedFormIntent.ScanLabel)
        photo.writeText("photo")
        dispatch(MedFormIntent.Photographed(isTaken = true))
    }

    private val MedFormProcessor.draft get() = assertNotNull(state.draft)
    private val MedFormProcessor.done get() = assertIs<Scan.Done>(state.scan)

    @Test
    fun `a new med gets its name and note, and nothing is sent or saved`() {
        val form = form()
        form.scan(sticker("2 tablettia", "aamulla"))
        assertEquals("Testamed 20 mg" to "2 tablettia aamulla", form.draft.name to form.draft.note)
        assertTrue(form.done.isNameFilledIn)
        assertEquals(emptyList(), sent)
        assertEquals(listOf("Iron"), MedsProcessor(app.reminders, app.accounts).apply { dispatch(MedsIntent.Show) }.state.meds.map { it.med.name })
        assertEquals(emptyList(), app.photos.list().orEmpty().toList())
    }

    @Test
    fun `the state has nothing else that is on the label`() {
        val form = form()
        form.scan(sticker("2 tablettia"))
        for (text in listOf("MALLI", "MAIJA", "Esimerkkikatu", "ESIMERKKI", "123456", "12 34 56")) assertFalse(text in "${form.state}", text)
    }

    @Test
    fun `a new sticker replaces the note, and the name stays`() {
        val form = form("Iron")
        form.dispatch(MedFormIntent.Change(form.draft.copy(note = "1 tabletti aamulla")))
        val before = form.draft
        form.scan(sticker("2 tablettia aamulla"))
        assertEquals(before.copy(note = "2 tablettia aamulla"), form.draft)
        assertFalse(form.done.isNameFilledIn)
        assertEquals("Testamed 20 mg", form.done.otherMed)

        form.dispatch(MedFormIntent.UndoScan)
        assertEquals(before, form.draft)
        assertNull(form.state.scan)
    }

    @Test
    fun `the package gives the name that the sticker didn't`() {
        val form = form()
        form.scan(sticker("2 tablettia", ingredient = ""))
        assertEquals("" to "2 tablettia", form.draft.name to form.draft.note)
        assertNull(form.done.label.med)
        form.scan(packageOfTestamed)
        assertEquals("Testamed 20 mg" to "2 tablettia", form.draft.name to form.draft.note)
        // The same med again isn't another.
        assertTrue(form.done.hasChanges)
        form.scan(packageOfTestamed)
        assertNull(form.done.otherMed)
        assertFalse(form.done.hasChanges)
    }

    @Test
    fun `without a photo, or with one that can't be read, the form is as it was`() {
        val form = form("Iron")
        val (before, effects) = form.state to app.effectsOf(form)
        form.dispatch(MedFormIntent.ScanLabel)
        assertEquals<MedFormEffect>(MedFormEffect.TakePhoto(photo), effects.single())
        photo.writeText("half a photo")
        form.dispatch(MedFormIntent.Photographed(isTaken = false))
        assertEquals(before, form.state)
        assertEquals(emptyList(), app.photos.list().orEmpty().toList())

        form.scan(emptyList())
        assertEquals(before.copy(scan = Scan.NothingFound), form.state)
        form.dispatch(MedFormIntent.CloseScan)
        assertEquals(before, form.state)
    }

    @Test
    fun `it can be undone until the form is changed, or what was read is seen`() {
        val form = form()
        form.scan(sticker("2 tablettia"))
        val changed = form.draft.copy(name = "Testamed")
        form.dispatch(MedFormIntent.Change(changed))
        assertNull(form.state.scan)
        form.dispatch(MedFormIntent.UndoScan)
        assertEquals(changed, form.draft)

        form.scan(sticker("3 tablettia"))
        form.dispatch(MedFormIntent.CloseScan)
        form.dispatch(MedFormIntent.UndoScan)
        assertEquals("3 tablettia", form.draft.note)
    }

    @Test
    fun `filling in sends the note when asked, and a new scan ends that`() {
        val form = form()
        form.scan(sticker("2 tablettia"))
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("2 tablettia"), sent)
        assertNull(form.state.scan)
        assertTrue(form.state.isFillingIn)
        form.scan(sticker("3 tablettia"))
        assertFalse(form.state.isFillingIn)
        assertEquals("3 tablettia", form.draft.note)
        assertEquals(1, sent.size)
    }

    @Test
    fun `what the user types while the label is read stays when it is undone`() {
        val form = form()
        val lines = CompletableDeferred<List<TextLine>>()
        app.onPhoto = { lines.await() }
        form.photograph()
        assertTrue(form.state.isScanning)
        form.dispatch(MedFormIntent.Change(form.draft.copy(name = "Own name")))
        assertTrue(form.state.isScanning)
        lines.complete(sticker("2 tablettia"))
        assertFalse(form.state.isScanning)
        assertEquals("Own name" to "2 tablettia", form.draft.name to form.draft.note)
        form.dispatch(MedFormIntent.UndoScan)
        assertEquals("Own name" to "", form.draft.name to form.draft.note)
    }

    private fun restored(form: MedFormProcessor): MedFormProcessor {
        val saved = Json.encodeToString(MedFormState.serializer(), form.state)
        form.close()
        return closedForm(med = null).apply {
            restoreState(Json.decodeFromString(MedFormState.serializer(), saved))
            dispatch(MedFormIntent.Show)
        }
    }

    @Test
    fun `what was read can be undone also after Android ended the process`() {
        val form = form()
        form.scan(sticker("2 tablettia"))
        val later = restored(form)
        assertEquals(ScannedLabel("2 tablettia", "Testamed 20 mg"), later.done.label)
        later.dispatch(MedFormIntent.UndoScan)
        assertEquals("" to "", later.draft.name to later.draft.note)
    }

    @Test
    fun `a photo taken while Android ended the process is read`() {
        val form = form()
        form.dispatch(MedFormIntent.ScanLabel)
        val later = restored(form)
        photo.writeText("photo")
        app.onPhoto = { sticker("2 tablettia") }
        later.dispatch(MedFormIntent.Photographed(isTaken = true))
        assertEquals("2 tablettia", later.draft.note)
    }
}
