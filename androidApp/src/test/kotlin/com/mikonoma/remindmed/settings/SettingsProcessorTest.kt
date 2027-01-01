package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Verdict
import com.mikonoma.remindmed.TestApp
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

    private val careless = Model("careless", "Careless 1", Verdict.NOT_RECOMMENDED)

    private fun settings(engines: EngineSettings = app.engineSettings) = SettingsProcessor(engines, app.connecting).apply { dispatch(SettingsIntent.Show) }

    private fun models(engines: EngineSettings = app.engineSettings) = ModelsProcessor(engines).apply { dispatch(ModelsIntent.Show) }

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
        assertEquals(listOf("tested"), models.state.tested.map { it.id })
        models.dispatch(ModelsIntent.Choose(models.state.tested.single()))
        assertEquals("Tested 1", models.state.service?.model?.name)
        assertEquals(listOf<ModelsEffect>(ModelsEffect.Close), effects)
    }

    @Test
    fun `a model that isn't recommended has to be confirmed`() {
        val models = models(app.settingsWith(TestEngine(models = listOf(careless))))
        val effects = app.effectsOf(models)
        models.dispatch(ModelsIntent.Choose(models.state.notRecommended.single()))
        assertEquals(careless, models.state.asksAbout)
        models.dispatch(ModelsIntent.DontConfirm)
        assertNull(models.state.asksAbout)
        assertNull(models.state.service?.model)
        assertEquals(emptyList(), effects)
        models.dispatch(ModelsIntent.Choose(careless))
        models.dispatch(ModelsIntent.Confirm)
        assertEquals("careless", models.state.service?.model?.id)
        assertEquals(listOf<ModelsEffect>(ModelsEffect.Close), effects)
    }
}
