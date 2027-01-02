package com.mikonoma.noteparser

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val SECRET = "sk-secret-0123456789"
private val PLAIN = Model("plain-1", "Plain 1", Verdict.CANDIDATE)

/** Its answer is the response's body. */
private class PlainEngine(private val url: String = "https://localhost/") : HttpEngine {
    override val id = "plain"
    override val name = "Plain"
    override val models = listOf(PLAIN)
    override val connection = Connection.PastedKey("localhost", "")

    override fun request(question: Question, model: Model, key: ApiKey) = HttpRequest(url, mapOf("X-Key" to key.value), question.note)

    override fun answer(response: HttpResponse) = EngineReply.Text(response.body)
}

class NoteParserTest {
    private val key = assertNotNull(ApiKey.of(SECRET))

    private fun failure(http: Http) = runBlocking { NoteParser(http).read("1 tabletti", PlainEngine(), PLAIN, key) }

    @Test
    fun `an answer is read and checked`() = runTest {
        assertEquals(
            Reading.Read(Suggestion.Schedule(SuggestedDoses.TimesADay(3, "1 tabletti"), SuggestedDays.Every)),
            NoteParser { HttpResponse(200, answer()) }.read("1 tabletti 3 kertaa", PlainEngine(), PLAIN, key),
        )
        assertEquals(Reading.Failed(FailureKind.UNREADABLE), NoteParser { HttpResponse(200, answer()) }.read("2 tablettia", PlainEngine(), PLAIN, key))
    }

    @Test
    fun `without a connection it says so`() =
        assertEquals<Reading>(Reading.Failed(FailureKind.NO_CONNECTION), failure { throw IOException("Unable to resolve host") })

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `it gives up after 30 seconds`() = runTest {
        assertEquals<Reading>(Reading.Failed(FailureKind.TIMED_OUT), NoteParser { awaitCancellation() }.read("1 tabletti", PlainEngine(), PLAIN, key))
        assertEquals(30_000, currentTime)
    }

    @Test
    fun `a key never shows`() {
        assertEquals("***", key.toString())
        assertEquals("***", "$key")
        assertEquals("6789", key.ending)
        assertEquals("", ApiKey.of("short-key")?.ending)
        for (engine in Engines.all) assertFalse(SECRET in engine.request(NoteParser.question("1 tabletti"), engine.models.first(), key).toString())
    }

    @Test
    fun `a key is one word without other characters`() {
        assertEquals(SECRET, ApiKey.of(" $SECRET\n")?.value)
        for (text in listOf("", "  ", "two words", "line\nbreak", "clé")) assertNull(ApiKey.of(text), text)
    }
}

/** The real client, against a server on this computer. */
class EncryptedHttpTest {
    private val loopback = InetAddress.getLoopbackAddress()
    private val threads = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(loopback, 0), 0).apply {
        executor = threads
        start()
    }
    private val address = "http://${loopback.hostAddress}:${server.address.port}"
    private val http = EncryptedHttp { it.host == loopback.hostAddress }

    @AfterTest
    fun stop() {
        server.stop(0)
        threads.shutdownNow()
    }

    private fun HttpExchange.reply(status: Int, body: String) {
        val bytes = body.toByteArray()
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }

    private fun request(path: String) = HttpRequest("$address$path", mapOf("X-Key" to SECRET), "1 päivä")

    @Test
    fun `it sends the headers and the body, and returns the reply`() = runBlocking {
        server.createContext("/") {
            it.reply(200, "${it.requestMethod} ${it.requestHeaders.getFirst("X-Key")} ${it.requestBody.readBytes().decodeToString()} ä")
        }
        val response = http.send(request("/"))
        assertEquals(200 to "POST $SECRET 1 päivä ä", response.status to response.body)
    }

    @Test
    fun `without a body it only asks, and a long response is refused`() = runBlocking {
        server.createContext("/") { it.reply(200, it.requestMethod + "x".repeat(100)) }
        assertEquals("GET" + "x".repeat(100), http.send(HttpRequest("$address/", emptyMap(), body = null)).body)
        assertFailsWith<IOException> { http.send(HttpRequest("$address/", emptyMap(), body = null, maxBytes = 50)) }
        Unit
    }

    @Test
    fun `an error's body is returned too`() = runBlocking {
        for (status in listOf(400, 402, 429, 500)) {
            server.createContext("/$status") { it.reply(status, "why") }
            val response = http.send(request("/$status"))
            assertEquals(status to "why", response.status to response.body)
        }
        // Java drops this one's body.
        server.createContext("/401") { it.reply(401, "why") }
        assertEquals(401, http.send(request("/401")).status)
    }

    @Test
    fun `a redirect isn't followed`() = runBlocking {
        var wasFollowed = false
        server.createContext("/elsewhere") {
            wasFollowed = true
            it.reply(200, "")
        }
        for (status in listOf(302, 307, 308)) {
            server.createContext("/$status") {
                it.responseHeaders.add("Location", "/elsewhere")
                it.reply(status, "")
            }
            assertEquals(status, http.send(request("/$status")).status)
        }
        assertFalse(wasFollowed)
    }

    @Test
    fun `cancelling doesn't wait for the server`() = runBlocking {
        val arrived = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        server.createContext("/") {
            arrived.complete(Unit)
            release.await()
        }
        try {
            withTimeout(5_000) {
                val sending = launch(Dispatchers.Default) { http.send(request("/")) }
                arrived.await()
                sending.cancelAndJoin()
            }
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `only encrypted requests are sent, and the error has no key in it`() {
        val error = assertFailsWith<IllegalArgumentException> { runBlocking { EncryptedHttp().send(request("/")) } }
        assertFalse(SECRET in error.toString())
    }

    @Test
    fun `no server is an IOException`() {
        server.stop(0)
        assertFailsWith<IOException> { runBlocking { http.send(request("/")) } }
    }
}
