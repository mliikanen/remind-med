package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.Place
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.Reading
import com.mikonoma.noteparser.Suggestion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GoogleGeminiTest {
    private val answer =
        """{"kind":"when_needed","name":null,"days":"not_stated","weekdays":[],"every_days":null,"days_on":null,"days_off":null,"doses":[],""" +
            """"times_a_day":null,"amount_each_time":null,"for_days":null,"apart_from_others":false,"others_wait_minutes":null}"""
    private var isSignedIn = true
    private var onOnline: suspend () -> EngineReply = { EngineReply.Text(answer) }
    private var onPhone: suspend () -> EngineReply = { EngineReply.Text(answer) }
    private val asked = mutableListOf<String>()
    private val status = MutableStateFlow<PhoneModelStatus>(PhoneModelStatus.Unknown)
    private var found: PhoneModelStatus = PhoneModelStatus.Ready

    private val engine = GoogleGemini(
        online = {
            asked += "online"
            onOnline()
        },
        phone = object : PhoneModel {
            override val status = this@GoogleGeminiTest.status

            override suspend fun refresh() {
                status.value = found
            }

            override suspend fun download() = error("Only the user starts it")

            override suspend fun ask(question: Question): EngineReply {
                asked += "phone"
                return onPhone()
            }
        },
        isSignedIn = { isSignedIn },
    )

    private suspend fun read(way: Model) = NoteParser { error("It doesn't use the app's HTTP") }.read("1 tabletti tarvittaessa", engine, way, key = null)

    private fun readAt(place: Place) = Reading.Read(Suggestion.None.WHEN_NEEDED, place)

    private fun fails(kind: FailureKind): suspend () -> EngineReply = { EngineReply.Failure(kind) }

    @Test
    fun `automatic reads online when signed in, and the phone isn't asked`() = runTest {
        assertEquals(readAt(Place.Online), read(GoogleGemini.AUTOMATIC))
        assertEquals(listOf("online"), asked)
    }

    @Test
    fun `automatic reads on the phone when signed out, and sends nothing`() = runTest {
        isSignedIn = false
        assertEquals(readAt(Place.Phone()), read(GoogleGemini.AUTOMATIC))
        assertEquals(listOf("phone"), asked)
    }

    @Test
    fun `automatic reads on the phone and says why when the service can't be used`() = runTest {
        for (kind in listOf(FailureKind.NO_CONNECTION, FailureKind.TOO_MANY_REQUESTS, FailureKind.KEY_REFUSED, FailureKind.MODEL_GONE, FailureKind.OTHER)) {
            onOnline = fails(kind)
            assertEquals(readAt(Place.Phone(onlineFailed = kind)), read(GoogleGemini.AUTOMATIC))
        }
    }

    @Test
    fun `a slow service leaves the phone time within the limit`() = runTest {
        onOnline = { awaitCancellation() }
        assertEquals(readAt(Place.Phone(onlineFailed = FailureKind.TIMED_OUT)), read(GoogleGemini.AUTOMATIC))
        onPhone = { awaitCancellation() }
        val started = currentTime
        assertEquals(Reading.Failed(FailureKind.TIMED_OUT), read(GoogleGemini.AUTOMATIC))
        assertTrue(currentTime - started <= 30_000)
    }

    @Test
    fun `an online answer that can't be used isn't tried again on the phone`() = runTest {
        for (reply in listOf(EngineReply.Failure(FailureKind.UNREADABLE), EngineReply.Text("nonsense"))) {
            onOnline = { reply }
            assertEquals(Reading.Failed(FailureKind.UNREADABLE), read(GoogleGemini.AUTOMATIC))
        }
        assertEquals(listOf("online", "online"), asked)
    }

    @Test
    fun `if both fail, it tells why it wasn't read online`() = runTest {
        onOnline = fails(FailureKind.NO_CONNECTION)
        onPhone = fails(FailureKind.OTHER)
        assertEquals(Reading.Failed(FailureKind.NO_CONNECTION), read(GoogleGemini.AUTOMATIC))
        found = PhoneModelStatus.NotPossible
        status.value = found
        assertEquals(Reading.Failed(FailureKind.NO_CONNECTION), read(GoogleGemini.AUTOMATIC))
    }

    @Test
    fun `only on the phone never sends anything, whatever happens`() = runTest {
        assertEquals(readAt(Place.Phone()), read(GoogleGemini.ONLY_ON_PHONE))
        onPhone = fails(FailureKind.OTHER)
        assertEquals(Reading.Failed(FailureKind.OTHER), read(GoogleGemini.ONLY_ON_PHONE))
        onPhone = { EngineReply.Text("nonsense") }
        assertEquals(Reading.Failed(FailureKind.UNREADABLE), read(GoogleGemini.ONLY_ON_PHONE))
        onPhone = { awaitCancellation() }
        assertEquals(Reading.Failed(FailureKind.TIMED_OUT), read(GoogleGemini.ONLY_ON_PHONE))
        // Also a choice that this version doesn't know.
        read(GoogleGemini.AUTOMATIC.copy(id = "from-another-version"))
        assertTrue("online" !in asked)
    }

    @Test
    fun `without a model on the phone it says what is missing, and downloads nothing`() = runTest {
        for (missing in listOf(PhoneModelStatus.NotPossible, PhoneModelStatus.CanBeDownloaded(), PhoneModelStatus.Downloading())) {
            found = missing
            status.value = missing
            isSignedIn = true
            assertEquals(Reading.Failed(FailureKind.NO_PHONE_MODEL), read(GoogleGemini.ONLY_ON_PHONE))
            isSignedIn = false
            assertEquals(Reading.Failed(FailureKind.NOT_SIGNED_IN), read(GoogleGemini.AUTOMATIC))
        }
        assertEquals(emptyList(), asked)
    }
}
