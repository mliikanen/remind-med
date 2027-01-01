package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Connected
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.SignInAttempt
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class OpenRouterTest {
    private val key = assertNotNull(ApiKey.of("sk-or-v1-secret-0123456789"))
    private val question = NoteParser.question("1 tabletti")

    @Test
    fun `only those who don't keep the note may run the model`() {
        for (model in OpenRouter.models) {
            val provider = Json.parseToJsonElement(OpenRouter.request(question, model, key).body.orEmpty())["provider"]
            assertEquals(listOf("deny", "true", "true"), listOf("data_collection", "zdr", "require_parameters").map { provider[it].text })
        }
    }

    /** OpenRouter would go on to another model by itself if it were given one, and that could cost money the user hasn't agreed to. */
    @Test
    fun `it never names a second model`() {
        val body = Json.parseToJsonElement(OpenRouter.request(question, OpenRouter.models.first(), key).body.orEmpty())
        assertEquals(null, body["models"])
        assertEquals(null, body["route"])
    }

    @Test
    fun `a model that can't be told how much to think isn't`() {
        val model = OpenRouter.models.first()
        assertTrue("reasoning" in OpenRouter.request(question, model, key).body.orEmpty())
        assertFalse("reasoning" in OpenRouter.request(question, model.copy(canLimitThinking = false), key).body.orEmpty())
    }
}

class SignInTest {
    /** From appendix B of RFC 7636. */
    private val attempt = SignInAttempt("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk", "state-1")
    private val returnTo = "https://example.com/connected"

    private fun connect(reply: (HttpRequest) -> HttpResponse) = runBlocking { NoteParser { reply(it) }.connect(OpenRouterSignIn, "code-1", attempt) }

    @Test
    fun `the page is told the challenge and not the verifier`() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", attempt.challenge)
        val page = URI(OpenRouterSignIn.page(attempt.challenge, attempt.state, returnTo))
        val parameters = page.rawQuery.split("&").associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        assertEquals("https" to "openrouter.ai", page.scheme to page.host)
        assertEquals(
            listOf(returnTo, attempt.challenge, "S256", "state-1"),
            listOf("callback_url", "code_challenge", "code_challenge_method", "state").map(parameters::get),
        )
        assertFalse(attempt.verifier in "$page")
    }

    @Test
    fun `every attempt is different, and doesn't show`() {
        val (one, two) = SignInAttempt.new() to SignInAttempt.new()
        assertNotEquals(one.verifier, two.verifier)
        assertNotEquals(one.state, two.state)
        // As long as the standard demands.
        assertTrue(one.verifier.length >= 43)
        assertEquals("***", "$one")
    }

    @Test
    fun `the code becomes a key`() {
        val connected = connect { request ->
            val body = Json.parseToJsonElement(request.body.orEmpty())
            assertEquals(listOf("code-1", attempt.verifier, "S256"), listOf("code", "code_verifier", "code_challenge_method").map { body[it].text })
            assertTrue(request.url.startsWith("https://openrouter.ai/"))
            HttpResponse(200, """{"key":"sk-or-v1-secret-0123456789","user_id":"user_1"}""")
        }
        assertEquals<Connected>(Connected.WithKey(assertNotNull(ApiKey.of("sk-or-v1-secret-0123456789"))), connected)
        assertFalse("secret" in "$connected")
    }

    @Test
    fun `without a key it has failed`() {
        for (reply in listOf(HttpResponse(403, """{"error":"Invalid code"}"""), HttpResponse(200, "nonsense"), HttpResponse(200, """{"key":""}"""))) {
            assertEquals<Connected>(Connected.Failed(FailureKind.OTHER), connect { reply })
        }
        assertEquals<Connected>(Connected.Failed(FailureKind.NO_CONNECTION), connect { throw IOException("offline") })
    }
}
