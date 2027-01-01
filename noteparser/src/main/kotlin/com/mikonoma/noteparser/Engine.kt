package com.mikonoma.noteparser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * A service with language models that read instructions. It only translates between the app's question and the provider's API: sending, checking the
 * answer and everything else is the same for all. docs/adding-an-engine.md has the steps for adding one.
 */
interface Engine {
    /** Names the engine in the app's settings and in the evals' results, so it never changes. */
    val id: String
    val name: String

    /** Those that we have evaluated or mean to. None of them is a default: the user chooses. */
    val models: List<Model>
    val connection: Connection

    /** How to ask what models the provider has now, if it tells. */
    val catalogue: Catalogue? get() = null

    fun request(question: Question, model: Model, key: ApiKey): HttpRequest

    fun answer(response: HttpResponse): EngineReply
}

/**
 * [canLimitThinking] is false for a model that refuses to be told how much to think before it answers. [flaw] is why it isn't recommended, for
 * the user to read.
 */
data class Model(
    val id: String,
    val name: String,
    val verdict: Verdict,
    val price: Price? = null,
    val canLimitThinking: Boolean = true,
    val flaw: Flaw? = null,
)

/** The worst that a model did in our evals. */
enum class Flaw {
    /** Such as every day for every other day. */
    WRONG_DAYS,

    /** It did what a note told it to, instead of reading it. */
    OBEYS_NOTES,

    /** Answers that don't follow the format. */
    OFTEN_UNREADABLE,
}

/** What our evals say about a model. */
enum class Verdict {
    /** Its saved results pass, which a test checks. */
    TESTED,

    /** Not evaluated yet. The app doesn't show it as one of ours. */
    CANDIDATE,

    /** Its results don't pass, and it has a [Flaw]. */
    NOT_RECOMMENDED,
}

/** In dollars for a million tokens. */
@Serializable
data class Price(val input: Double, val output: Double) {
    val isFree get() = input == 0.0 && output == 0.0

    /** About what a note costs, in cents. Rather too much than too little, as how long a model thinks varies. */
    val centsForNote get() = (input * NOTE_INPUT + output * NOTE_OUTPUT) / TOKENS_FOR_CENT

    private companion object {
        /** Mostly the instructions, which are the same for every note. */
        const val NOTE_INPUT = 2_000
        const val NOTE_OUTPUT = 600
        const val TOKENS_FOR_CENT = 10_000
    }
}

/** How the app gets a key. */
sealed interface Connection {
    /** Where the user sees, limits and removes their keys. */
    val keysPage: String

    /** Where the user adds credit, if the provider has such a page. */
    val creditPage: String? get() = null

    /** The user gets a key from [keysPage] and enters it in the app. */
    data class PastedKey(override val keysPage: String, val advice: String) : Connection

    /** The user approves the app in the browser. This is OAuth with PKCE: the code that the browser returns is useless without the verifier. */
    interface SignIn : Connection {
        /** What to open in the browser, which then goes to [returnTo] with a `code` and the [state]. */
        fun page(challenge: String, state: String, returnTo: String): String

        fun exchange(code: String, verifier: String): HttpRequest

        /** Null if the response has no key. */
        fun key(response: HttpResponse): ApiKey?
    }
}

/** Everything an engine is told. [note] is the only thing in it that comes from the user. */
class Question(val instructions: String, val note: String, val schema: JsonObject)

/** Without a [body] it only asks for what is at the [url]. */
class HttpRequest(val url: String, val headers: Map<String, String>, val body: String?, val maxBytes: Int = 1_000_000)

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

    /** The provider doesn't have the model any more, or not in its free version. */
    MODEL_GONE,

    /** Nobody who runs the model promises not to keep the note. */
    NOT_PRIVATE,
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
