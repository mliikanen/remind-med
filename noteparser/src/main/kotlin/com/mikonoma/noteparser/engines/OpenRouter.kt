package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.KeyHint
import com.mikonoma.noteparser.Question
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Passes requests on to many companies' models. https://openrouter.ai/docs/guides/features/structured-outputs */
class OpenRouter(override val model: String = "google/gemini-3.5-flash-lite") : Engine {
    override val id = "openrouter"
    override val name = "OpenRouter"
    override val keyHint = KeyHint("openrouter.ai/keys", "The key needs an account with credit. Give it a spending limit.")

    override fun withModel(model: String) = OpenRouter(model)

    override fun request(question: Question, key: ApiKey): HttpRequest {
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", MAX_TOKENS)
            putJsonObject("reasoning") { put("effort", "low") }
            // Who may run the model: only those that don't keep the note or train on it, and that hold the answer to the schema.
            putJsonObject("provider") {
                put("data_collection", "deny")
                put("zdr", true)
                put("require_parameters", true)
            }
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
        return HttpRequest("https://openrouter.ai/api/v1/chat/completions", mapOf("Authorization" to "Bearer ${key.value}"), body.toString())
    }

    override fun answer(response: HttpResponse): EngineReply {
        val json = response.json()
        if (response.status == Status.FORBIDDEN) {
            // The key itself is fine: its spending limit is reached, or something in the request was blocked.
            val isOverLimit = json["error"]["metadata"]["limit_source"].text != null
            return failure(if (isOverLimit) FailureKind.NO_CREDIT else FailureKind.OTHER)
        }
        if (response.status != Status.OK) return Status.failureOf(response.status)
        val choice = json["choices"].items.firstOrNull()
        if (choice["finish_reason"].text != "stop") return failure(FailureKind.UNREADABLE)
        return textOrUnreadable(choice["message"]["content"].text, usage(json["usage"]["prompt_tokens"], json["usage"]["completion_tokens"]))
    }
}
