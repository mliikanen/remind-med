package com.mikonoma.noteparser

import kotlinx.serialization.json.JsonObject

/**
 * A language model that reads instructions. It only translates between the app's question and the provider's API: sending, checking the
 * answer and everything else is the same for all. docs/adding-an-engine.md has the steps for adding one.
 */
interface Engine {
    /** Names the engine in the app's settings and in the evals' results, so it never changes. */
    val id: String
    val name: String
    val model: String
    val keyHint: KeyHint

    /** The same engine with another model, for comparing them in the evals. */
    fun withModel(model: String): Engine

    fun request(question: Question, key: ApiKey): HttpRequest

    fun answer(response: HttpResponse): EngineReply
}

/** Where the user gets a key for the engine, and what to know about it. */
data class KeyHint(val page: String, val advice: String? = null)

/** Everything an engine is told. [note] is the only thing in it that comes from the user. */
class Question(val instructions: String, val note: String, val schema: JsonObject)

class HttpRequest(val url: String, val headers: Map<String, String>, val body: String)

class HttpResponse(val status: Int, val body: String)

sealed interface EngineReply {
    /** [json] should match the question's schema, but nothing has checked it yet. */
    data class Text(val json: String, val usage: Usage? = null) : EngineReply

    data class Failure(val kind: FailureKind) : EngineReply
}

/** How many tokens a question and its answer took. */
data class Usage(val input: Int, val output: Int)

enum class FailureKind {
    NO_CONNECTION,
    KEY_REFUSED,
    NO_CREDIT,
    TOO_MANY_REQUESTS,
    TIMED_OUT,

    /** The engine didn't answer the question, or the answer didn't pass the checks. */
    UNREADABLE,
    OTHER,
}

/** A secret, which never shows when something that has it is printed. */
class ApiKey private constructor(val value: String) {
    /** Enough for the user to recognise the key. A short one shows nothing, as that would be most of it. */
    val ending: String get() = if (value.length >= SHOWABLE_LENGTH) value.takeLast(ENDING) else ""

    override fun equals(other: Any?) = other is ApiKey && other.value == value

    override fun hashCode() = value.hashCode()

    override fun toString() = "***"

    companion object {
        private const val ENDING = 4
        private const val SHOWABLE_LENGTH = 16

        /** Null if [text] can't be a key. Anything else couldn't be sent, and the error about that would have the key in it. */
        fun of(text: String): ApiKey? = text.trim().takeIf { key -> key.isNotEmpty() && key.all { it in '!'..'~' } }?.let(::ApiKey)
    }
}
