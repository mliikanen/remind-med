package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Place
import com.mikonoma.noteparser.Reading
import com.mikonoma.noteparser.engines.GoogleGemini
import com.mikonoma.noteparser.engines.PhoneModelStatus
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.ANNA
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.TestApp.TestEngine
import com.mikonoma.remindmed.meds.FillIn
import com.mikonoma.remindmed.meds.MedFormIntent
import com.mikonoma.remindmed.meds.MedFormProcessor
import com.mikonoma.remindmed.settings.LiveList
import com.mikonoma.remindmed.settings.ModelsIntent
import com.mikonoma.remindmed.settings.ModelsProcessor
import com.mikonoma.remindmed.settings.SettingsIntent
import com.mikonoma.remindmed.settings.SettingsProcessor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ANSWER =
    """{"kind":"schedule","name":null,"days":"every_day","weekdays":[],"every_days":null,"days_on":null,"days_off":null,"doses":[],""" +
        """"times_a_day":2,"amount_each_time":"1 tabletti","for_days":null,"apart_from_others":false,"others_wait_minutes":null}"""

/** Google Gemini beside another service, from the settings to the med form. Which of its models reads is tested with the engine. */
class GeminiInAppTest {
    @get:Rule
    val app = TestApp()

    private val engines by lazy { app.settingsWith(TestEngine("one"), app.gemini) }

    private val settings by lazy {
        SettingsProcessor(engines, app.connecting, app.labels, app.accounts, app.phoneReading).apply { dispatch(SettingsIntent.Show) }
    }
    private val models by lazy { ModelsProcessor(engines, app.parser, app.phoneReading) { DAY }.apply { dispatch(ModelsIntent.Show) } }
    private val form by lazy {
        MedFormProcessor(null, app.reminders, NoteReader(engines, app.parser), engines, app.connecting, app.labels).apply {
            dispatch(MedFormIntent.Show)
            dispatch(MedFormIntent.Change(assertNotNull(state.draft).copy(note = "1 tabletti 2 kertaa päivässä")))
        }
    }

    private fun choose(id: String) {
        models.dispatch(ModelsIntent.Choose(models.state.offers.single { it.model.id == id }))
    }

    @Test
    fun `it is connected once a way of reading is chosen, and neither is preselected`() {
        assertNull(settings.state.choice?.current)
        settings.dispatch(SettingsIntent.Choose(GoogleGemini.ID))
        assertFalse(assertNotNull(settings.state.choice?.current).isConnected)
        assertEquals(LiveList.None, models.state.list)
        assertEquals(listOf("automatic", "phone"), models.state.groups.values.flatten().map { it.model.id }.sorted())
        assertNull(models.state.service?.model)
        choose("phone")
        assertTrue(assertNotNull(settings.state.choice?.current).isConnected)
    }

    @Test
    fun `a way of reading is taken without a confirmation, as its description tells of the mistakes`() {
        settings.dispatch(SettingsIntent.Choose(GoogleGemini.ID))
        models.dispatch(ModelsIntent.Choose(models.state.offers.single { it.model.id == "phone" }))
        assertNull(models.state.asksAbout)
        assertEquals("phone", runBlocking { engines.ready() }?.model?.id)
    }

    @Test
    fun `a phone that can't have the model can't be chosen to read alone`() {
        app.phoneModel.value = PhoneModelStatus.NotPossible
        settings.dispatch(SettingsIntent.Choose(GoogleGemini.ID))
        choose("phone")
        assertNull(models.state.asksAbout)
        assertNull(runBlocking { engines.ready() })
        choose("automatic")
        assertEquals("automatic", runBlocking { engines.ready() }?.model?.id)
    }

    @Test
    fun `to stop using it keeps the user signed in`() {
        app.user.value = ANNA
        settings.dispatch(SettingsIntent.Choose(GoogleGemini.ID))
        choose("automatic")
        settings.dispatch(SettingsIntent.Disconnect)
        assertNull(runBlocking { engines.ready() })
        assertEquals(ANNA, app.user.value)
    }

    @Test
    fun `the phone's model is downloaded only when asked for, once, and a failure can be tried again`() {
        app.phoneModel.value = PhoneModelStatus.CanBeDownloaded()
        var downloads = 0
        val end = CompletableDeferred<PhoneModelStatus>()
        app.onDownload = {
            downloads++
            app.phoneModel.value = PhoneModelStatus.Downloading(percent = 10)
            app.phoneModel.value = end.await()
        }
        settings.dispatch(SettingsIntent.Choose(GoogleGemini.ID))
        choose("phone")
        assertEquals(0, downloads)
        settings.dispatch(SettingsIntent.DownloadModel)
        settings.dispatch(SettingsIntent.DownloadModel)
        assertEquals(1 to PhoneModelStatus.Downloading(percent = 10), downloads to settings.state.phoneModel)
        end.complete(PhoneModelStatus.CanBeDownloaded(hasFailed = true))
        assertEquals(PhoneModelStatus.CanBeDownloaded(hasFailed = true), settings.state.phoneModel)
        app.onDownload = { app.phoneModel.value = PhoneModelStatus.Ready }
        settings.dispatch(SettingsIntent.DownloadModel)
        assertEquals<PhoneModelStatus>(PhoneModelStatus.Ready, settings.state.phoneModel)
    }

    @Test
    fun `the first note lets the user choose the service and the way, and then fills in`() {
        app.onPhoneModel = { EngineReply.Text(ANSWER) }
        form.dispatch(MedFormIntent.FillInFromNote)
        assertEquals(listOf("one", GoogleGemini.ID), form.state.services.map { it.id })
        form.dispatch(MedFormIntent.ChooseService(GoogleGemini.ID))
        assertEquals<FillIn?>(FillIn.NeedsConnecting, form.state.fillIn)
        form.dispatch(MedFormIntent.Connect)
        choose("phone")
        form.dispatch(MedFormIntent.Show)
        assertEquals(Place.Phone(), assertIs<FillIn.Done>(form.state.fillIn).place)
        assertEquals(listOf("1 tabletti", "1 tabletti"), form.state.draft?.times?.map { it.amount })
    }

    @Test
    fun `only the phone reads while that is chosen, also after signing in`() {
        settings.dispatch(SettingsIntent.Choose(GoogleGemini.ID))
        choose("phone")
        app.user.value = ANNA
        val notes = NoteReader(engines, app.parser)
        // Reading online would end the test: see TestApp.
        assertEquals(Reading.Failed(FailureKind.OTHER), runBlocking { notes.read("1 tabletti 2 kertaa päivässä") })
        app.onOnlineModel = { EngineReply.Text(ANSWER) }
        choose("automatic")
        assertEquals(Place.Online, assertIs<Reading.Read>(runBlocking { notes.read("1 tabletti 2 kertaa päivässä") }).place)
    }
}
