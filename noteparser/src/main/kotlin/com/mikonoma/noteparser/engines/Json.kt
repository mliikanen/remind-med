package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Usage
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** What the providers' APIs have in common. Reading JSON here never fails: what isn't there, or is something else, is null or empty. */
internal fun HttpResponse.json(): JsonElement? = try {
    Json.parseToJsonElement(body)
} catch (_: SerializationException) {
    null
}

internal operator fun JsonElement?.get(name: String): JsonElement? = (this as? JsonObject)?.get(name)

internal val JsonElement?.text: String? get() = (this as? JsonPrimitive)?.contentOrNull

internal val JsonElement?.int: Int? get() = (this as? JsonPrimitive)?.intOrNull

internal val JsonElement?.items: List<JsonElement> get() = (this as? JsonArray).orEmpty()

internal fun failure(kind: FailureKind) = EngineReply.Failure(kind)

/** An empty answer is none. */
internal fun textOrUnreadable(text: String?, usage: Usage?): EngineReply =
    if (text.isNullOrBlank()) failure(FailureKind.UNREADABLE) else EngineReply.Text(text, usage)

internal fun usage(input: JsonElement?, output: JsonElement?): Usage? {
    return Usage(input.int ?: return null, output.int ?: return null)
}

internal object Status {
    const val OK = 200
    const val BAD_REQUEST = 400
    const val UNAUTHORIZED = 401
    const val PAYMENT_REQUIRED = 402
    const val FORBIDDEN = 403
    const val NOT_FOUND = 404
    const val TOO_MANY = 429

    /** What the codes mean for every provider. A provider that tells more in the response's body looks there first. */
    fun failureOf(status: Int): EngineReply.Failure = failure(
        when (status) {
            UNAUTHORIZED, FORBIDDEN -> FailureKind.KEY_REFUSED
            PAYMENT_REQUIRED -> FailureKind.NO_CREDIT
            NOT_FOUND -> FailureKind.MODEL_GONE
            TOO_MANY -> FailureKind.TOO_MANY_REQUESTS
            else -> FailureKind.OTHER
        },
    )
}

/** Room for the answer, and for the thinking that some models do before it. */
internal const val MAX_TOKENS = 4000
