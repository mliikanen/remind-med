package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Verdict
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.KEY
import com.mikonoma.remindmed.TestApp.TestEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Rule
import java.io.IOException
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EngineSettingsTest {
    @get:Rule
    val app = TestApp()

    private val key = assertNotNull(ApiKey.of(KEY))
    private val tested = ChosenModel("tested", "Tested 1")

    private fun item(settings: EngineSettings = app.engineSettings) = runBlocking { assertNotNull(settings.current().current) }

    private fun read(kind: FailureKind) = runBlocking {
        app.onNote = { HttpResponse(kind.ordinal, "") }
        app.notes.read("1 tabletti")
    }

    /**
     * Don't "fix" this by choosing a model for the user, not even a free one or the only one there is. The model decides what they pay, who
     * reads their notes and how well. A default would decide that for them, and changing it in an update would do it again without their
     * knowing. It costs them one tap, once.
     */
    @Test
    fun `there is no default model`() = runBlocking {
        app.engineSettings.connect("one", key)
        assertNull(item().model)
        assertNull(app.engineSettings.ready())
        app.onNote = { error("Nothing may be sent without a chosen model") }
        assertNull(app.notes.read("1 tabletti"))

        val onlyOne = app.settingsWith(TestEngine(models = listOf(Model("only", "Only 1", Verdict.TESTED))))
        assertNull(item(onlyOne).model)
        assertNull(onlyOne.ready())
    }

    /** The other half of the rule above: what the user chose is theirs to change, also when it stops working or isn't listed any more. */
    @Test
    fun `nothing but the user changes the model`() = runBlocking {
        app.setUpEngine()
        for (kind in FailureKind.entries) {
            read(kind)
            assertEquals(tested, item().model, "$kind")
        }
        val updated = app.settingsWith(TestEngine(models = listOf(Model("new", "New 1", Verdict.TESTED))))
        assertEquals(tested, item(updated).model)
        assertEquals("tested", updated.ready()?.model?.id)
        assertTrue(item().isModelTested)
        assertFalse(item(updated).isModelTested)
    }

    @Test
    fun `a problem that doesn't pass is kept with the name of the model, also over a restart`() {
        app.setUpEngine()
        for (kind in listOf(FailureKind.MODEL_GONE, FailureKind.NOT_PRIVATE, FailureKind.KEY_REFUSED, FailureKind.NO_CREDIT)) {
            read(kind)
            val restarted = item(app.settingsWith(TestEngine(models = emptyList())))
            assertEquals("Tested 1" to kind, restarted.model?.name to restarted.problem?.kind)
        }
    }

    @Test
    fun `what passes by itself isn't kept, and doesn't clear what was`() {
        app.setUpEngine()
        val passing = listOf(FailureKind.TOO_MANY_REQUESTS, FailureKind.OTHER, FailureKind.TIMED_OUT, FailureKind.NO_CONNECTION)
        passing.forEach(::read)
        assertNull(item().problem)
        read(FailureKind.MODEL_GONE)
        passing.forEach(::read)
        assertEquals(FailureKind.MODEL_GONE, item().problem?.kind)
    }

    @Test
    fun `a problem is over once an answer comes, or the user changes something`() = runBlocking {
        app.setUpEngine()
        read(FailureKind.NO_CREDIT)
        app.onNote = { HttpResponse(200, "not what was asked for, but an answer") }
        app.notes.read("1 tabletti")
        assertNull(item().problem)

        read(FailureKind.MODEL_GONE)
        app.engineSettings.chooseModel("one", ChosenModel("candidate", "Candidate 1"))
        assertNull(item().problem)

        read(FailureKind.KEY_REFUSED)
        app.engineSettings.connect("one", key)
        assertNull(item().problem)
    }

    @Test
    fun `an answer about the model before says nothing about the new one`() = runBlocking {
        app.setUpEngine()
        app.onNote = {
            app.engineSettings.chooseModel("one", ChosenModel("candidate", "Candidate 1"))
            HttpResponse(FailureKind.MODEL_GONE.ordinal, "")
        }
        app.notes.read("1 tabletti")
        assertNull(item().problem)
    }

    @Test
    fun `an answer about the key before says nothing about the new one`() = runBlocking {
        app.setUpEngine()
        app.onNote = {
            app.engineSettings.connect("one", assertNotNull(ApiKey.of("another-$KEY")))
            HttpResponse(FailureKind.KEY_REFUSED.ordinal, "")
        }
        app.notes.read("1 tabletti")
        assertNull(item().problem)
    }

    /** The user's choice comes just after the answer was found to be about the chosen model, and before its problem is saved. */
    @Test
    fun `a choice made while an answer is being saved isn't given the problem of the one before`() {
        val stored = ConcurrentHashMap<String, String>()
        val values = object : PrivateValues {
            override fun get(name: String) = stored[name]

            override fun set(name: String, value: String?) {
                if (value == null) stored.remove(name) else stored[name] = value
            }
        }
        var onKeyRead = {}
        val cipher = object : KeyCipher {
            override fun encrypt(text: String) = text

            override fun decrypt(text: String) = text.also { onKeyRead() }
        }
        val settings = EngineSettings(listOf(TestEngine()), SavedSetup(values, cipher), Dispatchers.IO) { Instant.EPOCH }
        runBlocking {
            settings.connect("one", key)
            settings.chooseModel("one", tested)
            val used = assertNotNull(settings.ready())
            var choosing: Job? = null
            onKeyRead = {
                onKeyRead = {}
                choosing = launch(Dispatchers.IO) { settings.chooseModel("one", ChosenModel("candidate", "Candidate 1")) }
                // It has to wait for its turn, so this runs out. Without turns it would be done by then.
                runBlocking { withTimeoutOrNull(300) { choosing.join() } }
            }
            settings.saveProblem(used, FailureKind.MODEL_GONE)
            assertNotNull(choosing).join()
        }
        assertEquals("Candidate 1", item(settings).model?.name)
        assertNull(item(settings).problem)
    }

    @Test
    fun `disconnecting forgets everything`() = runBlocking {
        app.setUpEngine()
        read(FailureKind.NO_CREDIT)
        app.connecting.start(item())
        app.engineSettings.disconnect("one")
        assertEquals(emptyMap(), app.stored)
        assertFalse(item().isConnected)
    }

    @Test
    fun `a key is stored encrypted, and nothing shows it`() {
        app.setUpEngine()
        for (shown in listOf(app.stored, item())) assertFalse(KEY in "$shown", "$shown")
        assertEquals("6789", item().keyEnding)
    }

    @Test
    fun `a key that can't be decrypted is missing`() {
        app.setUpEngine()
        app.stored["key-one"] = "from another phone"
        assertFalse(item().isConnected)
        assertNull(runBlocking { app.engineSettings.ready() })
    }

    @Test
    fun `between several services the user chooses, and each keeps its own key and model`() = runBlocking {
        val settings = app.settingsWith(TestEngine("one"), TestEngine("two"))
        assertNull(settings.current().current)
        app.setUpEngine()
        settings.choose("two")
        assertNull(settings.ready())
        settings.choose("one")
        assertEquals("one" to KEY, settings.ready()?.run { engine.id to key?.value })
        app.stored["chosen"] = "gone"
        assertNull(settings.current().current)
    }

    /** With only one service there was nothing to choose, so nothing was saved about it. */
    @Test
    fun `an update that adds a service keeps the one that was connected`() = runBlocking {
        app.setUpEngine()
        assertNull(app.stored["chosen"])
        val updated = app.settingsWith(TestEngine("one"), app.gemini)
        assertEquals("one" to "tested", updated.ready()?.run { engine.id to model.id })
        updated.disconnect("one")
        assertNull(updated.current().current)
    }
}

class ConnectingTest {
    @get:Rule
    val app = TestApp()

    private val item get() = runBlocking { assertNotNull(app.engineSettings.current().current) }

    private fun start(): String = runBlocking { assertNotNull(app.connecting.start(item)).substringAfter("state=") }

    private fun finish(state: String?, code: String? = "code-1") = runBlocking { app.connecting.finish(state, code) }

    @Test
    fun `the code that the browser returns becomes the key`() {
        val state = start()
        app.onNote = { code ->
            assertEquals("code-1", code)
            assertEquals<Connecting.Progress>(Connecting.Progress.Finishing, app.connecting.progress.value)
            HttpResponse(200, KEY)
        }
        finish(state)
        assertTrue(item.isConnected)
        assertEquals<Connecting.Progress>(Connecting.Progress.None, app.connecting.progress.value)
        // Connecting isn't choosing.
        assertNull(item.model)
    }

    @Test
    fun `a return that nobody asked for changes nothing`() {
        app.onNote = { error("Nothing may be sent") }
        finish("made-up")
        val state = start()
        finish("made-up")
        finish(null)
        assertFalse(item.isConnected)
        // And it doesn't end the real one.
        app.onNote = { HttpResponse(200, KEY) }
        finish(state)
        assertTrue(item.isConnected)
    }

    @Test
    fun `a sign-in can be finished only once, and only the latest`() {
        val (old, state) = start() to start()
        app.onNote = { HttpResponse(200, "sk-another-0123456") }
        finish(old)
        assertFalse(item.isConnected)
        finish(state)
        app.onNote = { error("Nothing may be sent") }
        finish(state)
        assertEquals("3456", item.keyEnding)
    }

    @Test
    fun `disconnecting or starting again while the key is fetched means that it isn't saved`() {
        app.onNote = {
            app.engineSettings.disconnect("one")
            HttpResponse(200, KEY)
        }
        finish(start())
        assertFalse(item.isConnected)
        assertEquals<Connecting.Progress>(Connecting.Progress.None, app.connecting.progress.value)

        var newer = ""
        app.onNote = {
            newer = start()
            HttpResponse(200, "sk-the-old-one-1111")
        }
        finish(start())
        assertFalse(item.isConnected)
        app.onNote = { HttpResponse(200, KEY) }
        finish(newer)
        assertEquals(KEY.takeLast(4), item.keyEnding)
    }

    /** A code works once, so a second try would fail and hide that the first one worked. */
    @Test
    fun `the same return twice at once is finished once`() = runBlocking {
        val state = start()
        var asked = 0
        val answer = CompletableDeferred<HttpResponse>()
        app.onNote = {
            asked++
            answer.await()
        }
        val both = List(2) { launch(Dispatchers.Unconfined) { app.connecting.finish(state, "code-1") } }
        answer.complete(HttpResponse(200, KEY))
        both.joinAll()
        assertEquals(1, asked)
        assertTrue(item.isConnected)
        assertEquals<Connecting.Progress>(Connecting.Progress.None, app.connecting.progress.value)
    }

    @Test
    fun `there is time to make an account, but not forever`() {
        app.onNote = { HttpResponse(200, KEY) }
        val late = start()
        app.moveTo("07:01")
        finish(late)
        assertFalse(item.isConnected)
        val state = start()
        app.moveTo("08:00")
        finish(state)
        assertTrue(item.isConnected)
    }

    @Test
    fun `without approval nothing changes, and a failure says why`() {
        finish(start(), code = null)
        assertEquals<Connecting.Progress>(Connecting.Progress.None, app.connecting.progress.value)
        app.onNote = { throw IOException("offline") }
        finish(start())
        assertEquals<Connecting.Progress>(Connecting.Progress.Failed(FailureKind.NO_CONNECTION), app.connecting.progress.value)
        assertFalse(item.isConnected)
        start()
        assertEquals<Connecting.Progress>(Connecting.Progress.None, app.connecting.progress.value)
    }

    @Test
    fun `what is kept meanwhile is encrypted`() {
        val state = start()
        assertFalse(state in "${app.stored}")
    }
}
