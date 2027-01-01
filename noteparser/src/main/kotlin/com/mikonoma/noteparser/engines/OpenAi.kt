package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.KeyHint
import com.mikonoma.noteparser.Question
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** https://developers.openai.com/api/docs/guides/structured-outputs */
class OpenAi(override val model: String = "gpt-6-luna") : Engine {
    override val id = "openai"
    override val name = "OpenAI"
    override val keyHint = KeyHint("platform.openai.com", "A ChatGPT subscription isn't enough. The key needs an account with API credit.")

    override fun withModel(model: String) = OpenAi(model)

    override fun request(question: Question, key: ApiKey): HttpRequest {
        val body = buildJsonObject {
            put("model", model)
            // Otherwise OpenAI keeps the note for later requests to refer to.
            put("store", false)
            put("max_output_tokens", MAX_TOKENS)
            put("instructions", question.instructions)
            put("input", question.note)
            putJsonObject("reasoning") { put("effort", "low") }
            putJsonObject("text") {
                putJsonObject("format") {
                    put("type", "json_schema")
                    put("name", "dosing_instructions")
                    put("strict", true)
                    put("schema", question.schema)
                }
            }
        }
        return HttpRequest("https://api.openai.com/v1/responses", mapOf("Authorization" to "Bearer ${key.value}"), body.toString())
    }

    override fun answer(response: HttpResponse): EngineReply {
        val json = response.json()
        if (response.status != Status.OK) {
            val error = json["error"]
            val isOutOfCredit = error["type"].text == "insufficient_quota" || error["code"].text in OUT_OF_CREDIT
            return if (isOutOfCredit) failure(FailureKind.NO_CREDIT) else Status.failureOf(response.status)
        }
        if (json["status"].text != "completed") return failure(FailureKind.UNREADABLE)
        // A refusal is a part of another type.
        val parts = json["output"].items.filter { it["type"].text == "message" }.flatMap { it["content"].items }
        val text = parts.filter { it["type"].text == "output_text" }.joinToString("") { it["text"].text.orEmpty() }
        return textOrUnreadable(text, usage(json["usage"]["input_tokens"], json["usage"]["output_tokens"]))
    }

    private companion object {
        val OUT_OF_CREDIT = setOf(
            "insufficient_quota",
            "credit_balance_exhausted",
            "organization_spend_limit_exceeded",
            "project_spend_limit_exceeded",
            "api_key_spend_limit_exceeded",
            "organization_usage_limit_exceeded",
        )
    }
}
