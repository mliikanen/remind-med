package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.Engines
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.Usage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * What every engine has to do. Each has its provider's replies, from the provider's documentation, in `resources/replies/<id>.json`:
 * a list of names, statuses, bodies and what they mean.
 */
class EnginesTest {
    private val engines = Engines.all
    private val key = assertNotNull(ApiKey.of("sk-secret-0123456789"))

    private class Reply(val name: String, val response: HttpResponse, val means: String)

    private fun replies(id: String): List<Reply> {
        val file = assertNotNull(javaClass.getResource("/replies/$id.json"), "$id has no replies to test with")
        return Json.parseToJsonElement(file.readText()).jsonObject.map { (name, reply) ->
            val body = reply["body"]
            Reply(
                name,
                HttpResponse(assertNotNull(reply["status"].int), if (body is JsonPrimitive) body.content else body.toString()),
                assertNotNull(reply["means"].text),
            )
        }
    }

    @Test
    fun `each has an ID and a name of its own`() {
        for (names in listOf(engines.map { it.id }, engines.map { it.name })) assertEquals(names.distinct(), names)
        for (engine in engines) assertTrue(Regex("[a-z0-9-]+").matches(engine.id), engine.id)
    }

    @Test
    fun `each understands its provider's replies`() {
        val common = setOf("answer", "key refused", "no credit", "too many requests", "refusal", "cut off")
        for (engine in engines) {
            val replies = replies(engine.id)
            assertEquals(emptySet(), common - replies.map { it.name }.toSet(), "${engine.id} lacks replies")
            for (reply in replies) {
                val expected = if (reply.means ==
                    "answer"
                ) {
                    EngineReply.Text("""{"kind":"no_schedule"}""", Usage(900, 80))
                } else {
                    EngineReply.Failure(FailureKind.valueOf(reply.means))
                }
                assertEquals(expected, engine.answer(reply.response), "${engine.id}: ${reply.name}")
            }
        }
    }

    @Test
    fun `none fails on nonsense`() {
        val bodies =
            listOf("", "nonsense", "null", "[]", "{}", "\"text\"", """{"error": 1, "content": {}, "output": 1, "choices": [[]], "candidates": [1]}""", "<html>")
        for (engine in engines) {
            for (body in bodies) {
                assertEquals(EngineReply.Failure(FailureKind.UNREADABLE), engine.answer(HttpResponse(200, body)), "${engine.id}: $body")
                assertEquals(EngineReply.Failure(FailureKind.OTHER), engine.answer(HttpResponse(500, body)), "${engine.id}: $body")
                assertEquals(EngineReply.Failure(FailureKind.KEY_REFUSED), engine.answer(HttpResponse(401, body)), "${engine.id}: $body")
            }
        }
    }

    @Test
    fun `the request has the question, encrypted, and the key only in a header`() {
        val question = NoteParser.question("""1 "tabletti"""" + "\naamulla")
        for (engine in engines) {
            val request = engine.request(question, engine.models.first(), key)
            assertTrue(request.url.startsWith("https://"), request.url)
            assertFalse(key.value in request.url || key.value in request.body.orEmpty(), engine.id)
            assertTrue(request.headers.values.any { key.value in it }, engine.id)
            val parts = Json.parseToJsonElement(request.body.orEmpty()).everything()
            for (part in listOf(
                JsonPrimitive(question.note),
                JsonPrimitive(question.instructions),
                question.schema,
            )) {
                assertTrue(part in parts, "${engine.id} leaves out $part")
            }
        }
    }

    @Test
    fun `another model is asked for`() {
        for (engine in engines) {
            assertEquals(engine.models.map { it.id }.distinct(), engine.models.map { it.id })
            val model = engine.models.first()
            val question = NoteParser.question("1 tabletti")
            val (request, other) = listOf(model, model.copy(id = "other-1")).map { engine.request(question, it, key) }.map { it.url + it.body.orEmpty() }
            assertTrue(model.id in request && "other-1" in other)
            assertFalse("other-1" in request || model.id in other)
        }
    }

    private fun JsonElement.everything(): List<JsonElement> = listOf(this) + when (this) {
        is JsonObject -> values.flatMap { it.everything() }
        else -> items.flatMap { it.everything() }
    }
}
