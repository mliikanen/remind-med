package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Catalogue
import com.mikonoma.noteparser.Flaw
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.ListedModel
import com.mikonoma.noteparser.Listing
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Price
import com.mikonoma.noteparser.Suitability
import com.mikonoma.noteparser.Verdict
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.TestApp.Companion.KEY
import com.mikonoma.remindmed.TestApp.TestEngine
import com.mikonoma.remindmed.notes.EngineSettings
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsProcessorTest {
    @get:Rule
    val app = TestApp()

    private val careless = Model("careless", "Careless 1", Verdict.NOT_RECOMMENDED, flaw = Flaw.WRONG_DAYS)

    private fun settings(engines: EngineSettings = app.engineSettings) =
        SettingsProcessor(engines, app.connecting, app.labels, app.accounts, app.phoneReading).apply {
            dispatch(SettingsIntent.Show)
        }

    private fun models(engines: EngineSettings = app.engineSettings) = ModelsProcessor(engines, app.parser, app.phoneReading) {
        DAY
    }.apply { dispatch(ModelsIntent.Show) }

    private val SettingsProcessor.service get() = assertNotNull(state.choice?.current)

    @Test
    fun `connecting opens the service's page, and then a model is to be chosen`() {
        val settings = settings()
        val effects = app.effectsOf(settings)
        settings.dispatch(SettingsIntent.Connect)
        val page = assertIs<SettingsEffect.OpenPage>(effects.single())
        assertFalse("state" in "$page")
        app.onNote = { HttpResponse(200, KEY) }
        runBlocking { app.connecting.finish(page.url.substringAfter("state="), "code-1") }
        assertTrue(settings.service.isConnected)
        assertNull(settings.service.model)
        settings.dispatch(SettingsIntent.ChooseModel)
        assertEquals<SettingsEffect>(SettingsEffect.ShowModels, effects.last())
        settings.dispatch(SettingsIntent.Disconnect)
        assertFalse(settings.service.isConnected)
    }

    @Test
    fun `it tells how old the names of meds are, also without a service`() {
        assertEquals(DAY, settings(app.settingsWith()).state.registerDate)
    }

    @Test
    fun `between several services the user chooses, and a key can be entered`() {
        val settings = settings(app.settingsWith(TestEngine("one"), TestEngine("two")))
        assertNull(settings.state.choice?.current)
        settings.dispatch(SettingsIntent.Choose("two"))
        val key = SettingsIntent.SaveKey(assertNotNull(ApiKey.of(KEY)))
        settings.dispatch(key)
        assertEquals("two" to "6789", settings.service.run { id to keyEnding })
        for (shown in listOf(settings.state, key)) assertFalse(KEY in "$shown", "$shown")
    }

    @Test
    fun `no model is preselected, and choosing one closes the list`() {
        val models = models()
        val effects = app.effectsOf(models)
        assertNull(models.state.service?.model)
        // One that we haven't evaluated isn't shown as ours.
        assertEquals(listOf("tested"), models.state.offers.map { it.model.id })
        models.dispatch(ModelsIntent.Choose(models.state.offers.single()))
        assertEquals("Tested 1", models.state.service?.model?.name)
        assertEquals(listOf<ModelsEffect>(ModelsEffect.Close), effects)
    }

    @Test
    fun `a model that isn't recommended has to be confirmed`() {
        val models = models(app.settingsWith(TestEngine(models = listOf(careless))))
        val effects = app.effectsOf(models)
        models.dispatch(ModelsIntent.Choose(models.state.offers.single()))
        assertEquals(careless, models.state.asksAbout?.model)
        models.dispatch(ModelsIntent.DontConfirm)
        assertNull(models.state.asksAbout)
        assertNull(models.state.service?.model)
        assertEquals(emptyList(), effects)
        models.dispatch(ModelsIntent.Choose(models.state.offers.single()))
        models.dispatch(ModelsIntent.Confirm)
        assertEquals("careless", models.state.service?.model?.id)
        assertEquals(listOf<ModelsEffect>(ModelsEffect.Close), effects)
    }

    private val catalogue = object : Catalogue {
        override val requests = listOf(HttpRequest("https://one.example/list", emptyMap(), body = null))

        override fun read(responses: List<HttpResponse>): Listing {
            fun listed(id: String, maker: String) = ListedModel(id, "Listed $id", maker, Price(1.0, 2.0), canLimitThinking = id != "other", added = 1)
            return Listing(listOf(listed("other", "Else"), listed("tested", "Same")), leftOut = 3)
        }
    }

    @Test
    fun `the service's list adds prices and other models, which the user asks for and searches`() {
        app.onNote = { HttpResponse(200, "") }
        val models = models(app.settingsWith(TestEngine(catalogue = catalogue)))
        assertEquals<LiveList>(LiveList.Loaded(3), models.state.list)
        assertEquals(setOf(Suitability.TESTED), models.state.groups.keys)
        assertEquals(1, models.state.more)
        models.dispatch(ModelsIntent.ShowMore)
        assertEquals(listOf(Suitability.TESTED, Suitability.UNTESTED), models.state.groups.keys.toList())
        models.dispatch(ModelsIntent.Search(" ELSE"))
        val other = models.state.groups.values.single().single()
        models.dispatch(ModelsIntent.Choose(other))
        val chosen = assertNotNull(models.state.service?.model)
        assertEquals(listOf("other", "Listed other", false, Price(1.0, 2.0)), chosen.run { listOf(id, name, canLimitThinking, price) })
        assertEquals(false, models.state.service?.isModelTested)
    }

    @Test
    fun `without a connection the tested models can still be chosen`() {
        val models = models(app.settingsWith(TestEngine(catalogue = catalogue)))
        assertEquals<LiveList>(LiveList.Failed, models.state.list)
        assertEquals(listOf("tested" to null), models.state.offers.map { it.model.id to it.model.price })
        models.dispatch(ModelsIntent.Choose(models.state.offers.single()))
        assertEquals("tested", models.state.service?.model?.id)
    }
}
