package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Connection
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Flaw
import com.mikonoma.noteparser.HttpEngine
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Price
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.Verdict
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URLEncoder

/** Passes requests on to many companies' models. https://openrouter.ai/docs/guides/features/structured-outputs */
object OpenRouter : HttpEngine {
    override val id = "openrouter"
    override val name = "OpenRouter"
    override val models = listOf(
        Model("deepseek/deepseek-v4.1-flash", "DeepSeek V4.1 Flash", Verdict.TESTED, Price(0.13, 0.59)),
        Model("openai/gpt-6-luna", "GPT-6 Luna", Verdict.TESTED, Price(0.1, 0.5)),
        Model("google/gemini-3.8-flash", "Gemini 3.8 Flash", Verdict.TESTED, Price(1.65, 8.25)),
        Model("mistralai/mistral-5-flash", "Mistral 5 Flash", Verdict.TESTED, Price(0.084, 0.24)),
        Model("z-ai/glm-5.3:free", "GLM 5.3 (free)", Verdict.CANDIDATE, Price(0.0, 0.0)),
        Model("anthropic/claude-haiku-5.5", "Claude Haiku 5.5", Verdict.NOT_RECOMMENDED, Price(0.1, 0.5), flaw = Flaw.WRONG_DAYS),
        Model("google/gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", Verdict.NOT_RECOMMENDED, Price(0.3, 2.5), flaw = Flaw.WRONG_DAYS),
        Model("mistralai/ministral-14b-2512", "Ministral 3 14B", Verdict.NOT_RECOMMENDED, Price(0.2, 0.2), canLimitThinking = false, flaw = Flaw.OBEYS_NOTES),
        Model("openai/gpt-oss-120b", "gpt-oss-120b", Verdict.NOT_RECOMMENDED, Price(0.09, 0.36), flaw = Flaw.OFTEN_UNREADABLE),
    )
    override val connection = OpenRouterSignIn
    override val catalogue = OpenRouterCatalogue

    override fun request(question: Question, model: Model, key: ApiKey): HttpRequest {
        val body = buildJsonObject {
            put("model", model.id)
            put("max_tokens", MAX_TOKENS)
            // Asking this of a model that can't would leave nobody to run it, as all parameters are required below.
            if (model.canLimitThinking) putJsonObject("reasoning") { put("effort", "low") }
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
        if (response.status != Status.OK) return refusal(response.status, json["error"])
        val choice = json["choices"].items.firstOrNull()
        if (choice["finish_reason"].text != "stop") return failure(FailureKind.UNREADABLE)
        return textOrUnreadable(choice["message"]["content"].text, usage(json["usage"]["prompt_tokens"], json["usage"]["completion_tokens"]))
    }

    private fun refusal(status: Int, error: JsonElement?): EngineReply.Failure {
        val details = error["metadata"]
        return when {
            // The key itself is fine: its spending limit is reached, or something in the request was blocked.
            status == Status.FORBIDDEN -> failure(if (details["limit_source"].text != null) FailureKind.NO_CREDIT else FailureKind.OTHER)

            status == Status.NOT_FOUND && details["failed_routing_step"].text != null -> failure(FailureKind.NOT_PRIVATE)

            status == Status.BAD_REQUEST && "not a valid model" in error["message"].text.orEmpty() -> failure(FailureKind.MODEL_GONE)

            else -> Status.failureOf(status)
        }
    }
}

/** https://openrouter.ai/docs/guides/overview/auth/oauth. What it suggests for the key, the user can change on the page. */
object OpenRouterSignIn : Connection.SignIn {
    private const val LIMIT_DOLLARS = 5

    override val keysPage = "https://openrouter.ai/keys"
    override val creditPage = "https://openrouter.ai/settings/credits"

    override fun page(challenge: String, state: String, returnTo: String): String {
        val parameters = listOf(
            "callback_url" to returnTo,
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
            "state" to state,
            "key_label" to "Remind Med",
            "limit" to "$LIMIT_DOLLARS",
            "expiration" to "1-year",
        )
        return "https://openrouter.ai/auth?" + parameters.joinToString("&") { (name, value) -> "$name=${URLEncoder.encode(value, "UTF-8")}" }
    }

    override fun exchange(code: String, verifier: String): HttpRequest {
        val body = buildJsonObject {
            put("code", code)
            put("code_verifier", verifier)
            put("code_challenge_method", "S256")
        }
        return HttpRequest("https://openrouter.ai/api/v1/auth/keys", emptyMap(), body.toString())
    }

    override fun key(response: HttpResponse): ApiKey? = if (response.status == Status.OK) response.json()["key"].text?.let(ApiKey::of) else null
}
