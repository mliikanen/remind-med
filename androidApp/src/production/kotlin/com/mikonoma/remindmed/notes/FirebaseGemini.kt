package com.mikonoma.remindmed.notes

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FinishReason
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.JsonSchema
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.SerializationException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.Usage
import com.mikonoma.noteparser.engines.GoogleGemini
import com.mikonoma.noteparser.engines.OnlineModel
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.IOException

fun onlineModel(): OnlineModel = FirebaseGemini()

/** Gemini through Firebase AI Logic, which answers only signed-in users, and only the app itself: App Check proves that (docs/firebase.md). */
private class FirebaseGemini : OnlineModel {
    private val ai by lazy {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    override suspend fun ask(question: Question): EngineReply {
        val config = generationConfig {
            maxOutputTokens = MAX_TOKENS
            responseMimeType = "application/json"
            responseJsonSchema = question.schema.toSchema()
            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
        }
        val model = ai.generativeModel(GoogleGemini.ONLINE_MODEL.id, config, systemInstruction = content { text(question.instructions) })
        return try {
            model.generateContent(question.note).toReply()
        } catch (e: FirebaseAIException) {
            EngineReply.Failure(e.kind)
        }
    }

    private fun GenerateContentResponse.toReply(): EngineReply {
        val text = text.takeIf { candidates.firstOrNull()?.finishReason == FinishReason.STOP }
        // Thinking costs the same as the answer, but is counted apart.
        val usage = usageMetadata?.run { Usage(promptTokenCount, (candidatesTokenCount ?: 0) + thoughtsTokenCount) }
        return if (text.isNullOrBlank()) EngineReply.Failure(FailureKind.UNREADABLE) else EngineReply.Text(text, usage)
    }

    private companion object {
        const val MAX_TOKENS = 4000
    }
}

/** A refused sign-in or App Check is [FailureKind.OTHER]: there is nothing that the user could do about it. */
internal val FirebaseAIException.kind: FailureKind
    get() = when {
        generateSequence<Throwable>(this) { it.cause }.any { it is IOException } -> FailureKind.NO_CONNECTION
        this is QuotaExceededException -> FailureKind.TOO_MANY_REQUESTS
        this is RequestTimeoutException -> FailureKind.TIMED_OUT
        this is ResponseStoppedException || this is PromptBlockedException || this is SerializationException -> FailureKind.UNREADABLE
        else -> FailureKind.OTHER
    }

/** The answer's format in the library's own classes. It has only what the format uses. */
internal fun JsonObject.toSchema(): JsonSchema<*> {
    val types = (this["type"] as? JsonArray)?.map { it.text } ?: listOf(this["type"].text)
    val isNullable = "null" in types
    val description = this["description"].text
    return when (val type = types.first { it != "null" }) {
        "object" -> JsonSchema.obj(
            (getValue("properties") as JsonObject).mapValues {
                (it.value as JsonObject).toSchema()
            },
            emptyList(),
            description,
            isNullable,
        )

        "array" -> JsonSchema.array((getValue("items") as JsonObject).toSchema(), description, isNullable)

        "integer" -> JsonSchema.integer(description, isNullable)

        "boolean" -> JsonSchema.boolean(description, isNullable)

        "string" -> (this["enum"] as? JsonArray)?.let { JsonSchema.enumeration(it.mapNotNull { value -> value.text }, description, isNullable) }
            ?: JsonSchema.string(description, isNullable)

        else -> error("Not in the answer's format: $type")
    }
}

private val JsonElement?.text: String? get() = (this as? JsonPrimitive)?.contentOrNull
