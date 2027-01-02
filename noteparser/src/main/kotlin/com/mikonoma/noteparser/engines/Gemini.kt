package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Connection
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpEngine
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.Usage
import com.mikonoma.noteparser.Verdict
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** https://ai.google.dev/api/generate-content. Google's newer interactions API is left alone, because it keeps what is sent to it. */
object Gemini : HttpEngine {
    override val id = "gemini"
    override val name = "Gemini"
    override val models = listOf(Model("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", Verdict.CANDIDATE))
    override val connection = Connection.PastedKey(
        "https://aistudio.google.com/api-keys",
        "The key must be from a project with billing enabled. Google doesn't allow the free tier here.",
    )

    override fun request(question: Question, model: Model, key: ApiKey): HttpRequest {
        val body = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { addJsonObject { put("text", question.instructions) } }
            }
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") { addJsonObject { put("text", question.note) } }
                }
            }
            putJsonObject("generationConfig") {
                put("maxOutputTokens", MAX_TOKENS)
                put("responseMimeType", "application/json")
                put("responseJsonSchema", question.schema)
                putJsonObject("thinkingConfig") { put("thinkingLevel", "LOW") }
            }
        }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/${model.id}:generateContent"
        return HttpRequest(url, mapOf("x-goog-api-key" to key.value), body.toString())
    }

    override fun answer(response: HttpResponse): EngineReply {
        val json = response.json()
        if (response.status != Status.OK) return refusal(response)
        val candidate = json["candidates"].items.firstOrNull()
        if (candidate["finishReason"].text != "STOP") return failure(FailureKind.UNREADABLE)
        val text = candidate["content"]["parts"].items.filter { it["thought"].text != "true" }.joinToString("") { it["text"].text.orEmpty() }
        val counts = json["usageMetadata"]
        val usage = usage(counts["promptTokenCount"], counts["candidatesTokenCount"])
        // Thinking costs the same as the answer, but is counted apart.
        return textOrUnreadable(text, usage?.let { Usage(it.input, it.output + (counts["thoughtsTokenCount"].int ?: 0)) })
    }

    private fun refusal(response: HttpResponse): EngineReply {
        val message = response.json()["error"]["message"].text.orEmpty().lowercase()
        return when {
            // An unknown key is a bad request here.
            response.status == Status.BAD_REQUEST && "api key" in message -> failure(FailureKind.KEY_REFUSED)

            response.status == Status.TOO_MANY && ("credit" in message || "prepay" in message) -> failure(FailureKind.NO_CREDIT)

            else -> Status.failureOf(response.status)
        }
    }
}
