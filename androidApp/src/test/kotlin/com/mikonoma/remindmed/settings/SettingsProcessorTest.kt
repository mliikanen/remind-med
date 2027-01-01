package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.KEY
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SettingsProcessorTest {
    @get:Rule
    val app = TestApp()

    private fun settings() = SettingsProcessor(app.engineSettings, app.notes).apply { dispatch(SettingsIntent.Show) }

    private fun key(text: String = KEY) = assertNotNull(ApiKey.of(text))

    private val SettingsProcessor.choice get() = assertNotNull(state.choice)
    private val SettingsProcessor.endings get() = choice.engines.associate { it.id to it.keyEnding }

    private fun readyKey() = runBlocking { app.engineSettings.ready()?.run { engine.id to key.value } }

    @Test
    fun `at first no engine is chosen`() {
        assertNull(settings().choice.chosen)
        assertNull(readyKey())
    }

    @Test
    fun `each engine keeps its own key`() {
        val settings = settings()
        settings.dispatch(SettingsIntent.Choose("one"))
        assertNull(settings.choice.usable)
        settings.dispatch(SettingsIntent.SaveKey(key()))
        settings.dispatch(SettingsIntent.Choose("two"))
        settings.dispatch(SettingsIntent.SaveKey(key("sk-another-0123456")))
        assertEquals("two" to "sk-another-0123456", readyKey())
        settings.dispatch(SettingsIntent.Choose("one"))
        assertEquals("one" to KEY, readyKey())
        assertEquals(mapOf<String, String?>("one" to "6789", "two" to "3456"), settings.endings)
    }

    @Test
    fun `turned off, the key is kept until it is removed`() {
        val settings = settings()
        settings.dispatch(SettingsIntent.Choose("one"))
        settings.dispatch(SettingsIntent.SaveKey(key()))
        settings.dispatch(SettingsIntent.Choose(null))
        assertNull(readyKey())
        assertEquals("6789", settings.endings["one"])
        settings.dispatch(SettingsIntent.Choose("one"))
        settings.dispatch(SettingsIntent.RemoveKey)
        assertNull(settings.endings["one"])
        assertNull(readyKey())
        assertEquals(setOf("chosen"), app.stored.keys)
    }

    @Test
    fun `a key is stored encrypted, and nothing shows it`() {
        val settings = settings()
        settings.dispatch(SettingsIntent.Choose("one"))
        settings.dispatch(SettingsIntent.SaveKey(key()))
        app.onNote = { HttpResponse(FailureKind.KEY_REFUSED.ordinal, "") }
        settings.dispatch(SettingsIntent.Test)
        for (shown in listOf(app.stored, settings.state, SettingsIntent.SaveKey(key()))) assertFalse(KEY in "$shown", "$shown")
    }

    @Test
    fun `a key that can't be decrypted is missing, and can be entered again`() {
        app.setUpEngine()
        app.stored["key-one"] = "from another phone"
        val settings = settings()
        assertNull(settings.endings["one"])
        assertNull(readyKey())
        settings.dispatch(SettingsIntent.SaveKey(key()))
        assertEquals("one" to KEY, readyKey())
    }

    @Test
    fun `an engine that is no longer offered isn't chosen`() {
        app.stored["chosen"] = "gone"
        assertNull(settings().choice.chosen)
    }

    @Test
    fun `a test says whether the engine works, or what is wrong`() {
        app.setUpEngine()
        val settings = settings()
        app.onNote =
            {
                HttpResponse(
                    200,
                    """{"kind":"no_schedule","name":null,"days":"not_stated","weekdays":[],"every_days":null,"days_on":null,"days_off":null,"doses":[],"times_a_day":null,"amount_each_time":null,"for_days":null}""",
                )
            }
        settings.dispatch(SettingsIntent.Test)
        assertEquals<EngineTest?>(EngineTest.Works, settings.state.test)
        for (kind in listOf(FailureKind.KEY_REFUSED, FailureKind.NO_CREDIT)) {
            app.onNote = { HttpResponse(kind.ordinal, "") }
            settings.dispatch(SettingsIntent.Test)
            assertEquals<EngineTest?>(EngineTest.Failed(kind), settings.state.test)
        }
    }

    @Test
    fun `what a test said, or is about to say, ends with a change`() {
        app.setUpEngine()
        val settings = settings()
        app.onNote = { awaitCancellation() }
        settings.dispatch(SettingsIntent.Test)
        assertEquals<EngineTest?>(EngineTest.Running, settings.state.test)
        settings.dispatch(SettingsIntent.Choose("two"))
        assertNull(settings.state.test)
    }
}
