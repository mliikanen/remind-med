package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.KeyHint
import com.mikonoma.noteparser.Question
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** https://docs.mistral.ai/api/endpoint/chat */
class Mistral(override val model: String = "mistral-small-2603") : Engine {
    override val id = "mistral"
    override val name = "Mistral"
    override val keyHint = KeyHint("console.mistral.ai", "The key needs a paid plan: the free one doesn't include use through other apps.")

    override fun withModel(model: String) = Mistral(model)

    override fun request(question: Question, key: ApiKey): HttpRequest {
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", MAX_TOKENS)
            put("temperature", 0)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", question.instructions)
                }
                addJsonObject {
                    put("role", "user")
                    put("content", question.note)
                }
            }
            putJsonObject("response_format") {
                put("type", "json_schema")
                putJsonObject("json_schema") {
                    put("name", "dosing_instructions")
                    put("strict", true)
                    put("schema", question.schema)
                }
            }
        }
        return HttpRequest("https://api.mistral.ai/v1/chat/completions", mapOf("Authorization" to "Bearer ${key.value}"), body.toString())
    }

    override fun answer(response: HttpResponse): EngineReply {
        if (response.status != Status.OK) return Status.failureOf(response.status)
        val json = response.json()
        val choice = json["choices"].items.firstOrNull()
        if (choice["finish_reason"].text != "stop") return failure(FailureKind.UNREADABLE)
        return textOrUnreadable(text(choice["message"]["content"]), usage(json["usage"]["prompt_tokens"], json["usage"]["completion_tokens"]))
    }

    /** A model that thinks answers in parts, with its thoughts apart. */
    private fun text(content: JsonElement?): String? =
        if (content is JsonArray) content.filter { it["type"].text == "text" }.joinToString("") { it["text"].text.orEmpty() } else content.text
}
