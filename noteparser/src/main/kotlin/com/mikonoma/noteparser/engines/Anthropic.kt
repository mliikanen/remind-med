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
import com.mikonoma.noteparser.Verdict
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** https://platform.claude.com/docs/en/api/messages */
object Anthropic : HttpEngine {
    override val id = "anthropic"
    override val name = "Anthropic"
    override val models = listOf(Model("claude-haiku-5-5", "Claude Haiku 5.5", Verdict.CANDIDATE))
    override val connection = Connection.PastedKey(
        "https://platform.claude.com/settings/keys",
        "A Claude subscription isn't enough. The key needs an account with API credit.",
    )

    override fun request(question: Question, model: Model, key: ApiKey): HttpRequest {
        val body = buildJsonObject {
            put("model", model.id)
            put("max_tokens", MAX_TOKENS)
            put("system", question.instructions)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    put("content", question.note)
                }
            }
            putJsonObject("output_config") {
                put("effort", "low")
                putJsonObject("format") {
                    put("type", "json_schema")
                    put("schema", question.schema)
                }
            }
        }
        val headers = mapOf("x-api-key" to key.value, "anthropic-version" to "2026-10-21")
        return HttpRequest("https://api.anthropic.com/v1/messages", headers, body.toString())
    }

    override fun answer(response: HttpResponse): EngineReply {
        val json = response.json()
        if (response.status != Status.OK) {
            val isOutOfCredit = "credit balance" in json["error"]["message"].text.orEmpty()
            return if (isOutOfCredit) failure(FailureKind.NO_CREDIT) else Status.failureOf(response.status)
        }
        // Anything else is a refusal, or an answer that was cut off or doesn't match the schema.
        if (json["stop_reason"].text != "end_turn") return failure(FailureKind.UNREADABLE)
        val text = json["content"].items.lastOrNull { it["type"].text == "text" }["text"].text
        return textOrUnreadable(text, usage(json["usage"]["input_tokens"], json["usage"]["output_tokens"]))
    }
}
