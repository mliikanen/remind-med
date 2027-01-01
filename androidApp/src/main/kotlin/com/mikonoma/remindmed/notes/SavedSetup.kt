package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.SignInAttempt
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.Instant

/** Small values that only this app can read. */
interface PrivateValues {
    operator fun get(name: String): String?

    /** Null removes the value. */
    operator fun set(name: String, value: String?)
}

interface KeyCipher {
    fun encrypt(text: String): String

    /** Null if it can't be decrypted any more. */
    fun decrypt(text: String): String?
}

/** What the phone keeps of each service, by the service's ID. What can't be read any more is missing. */
class SavedSetup(private val values: PrivateValues, private val cipher: KeyCipher) {
    var chosen: String?
        get() = values[CHOSEN]
        set(engine) {
            values[CHOSEN] = engine
        }

    fun key(engine: String): ApiKey? = values["$KEY$engine"]?.let(cipher::decrypt)?.let(ApiKey::of)

    fun setKey(engine: String, key: ApiKey) {
        values["$KEY$engine"] = cipher.encrypt(key.value)
    }

    fun model(engine: String): ChosenModel? = read("$MODEL$engine", ChosenModel.serializer())

    fun setModel(engine: String, model: ChosenModel) {
        values["$MODEL$engine"] = Json.encodeToString(ChosenModel.serializer(), model)
    }

    fun problem(engine: String): LastingProblem? = read("$PROBLEM$engine", LastingProblem.serializer())

    fun setProblem(engine: String, problem: LastingProblem?) {
        values["$PROBLEM$engine"] = problem?.let { Json.encodeToString(LastingProblem.serializer(), it) }
    }

    fun startSignIn(engine: String, attempt: SignInAttempt, now: Instant) {
        values["$SIGN_IN$engine"] = cipher.encrypt("${now.epochSecond} ${attempt.state} ${attempt.verifier}")
    }

    /** The sign-in that was started with this [state], once. Null if there is none, or it is too old. */
    fun takeSignIn(engine: String, state: String, now: Instant): SignInAttempt? {
        val (started, savedState, verifier) = values["$SIGN_IN$engine"]?.let(cipher::decrypt)?.split(" ") ?: return null
        // One with another state isn't ours, and doesn't end ours either.
        if (savedState != state) return null
        values["$SIGN_IN$engine"] = null
        return SignInAttempt(verifier, state).takeIf { now.epochSecond - started.toLong() <= SIGN_IN_SECONDS }
    }

    fun forget(engine: String) {
        for (name in listOf(KEY, MODEL, PROBLEM, SIGN_IN)) values["$name$engine"] = null
    }

    private fun <T> read(name: String, serializer: KSerializer<T>): T? = try {
        values[name]?.let { Json.decodeFromString(serializer, it) }
    } catch (_: SerializationException) {
        null
    }

    private companion object {
        const val CHOSEN = "chosen"
        const val KEY = "key-"
        const val MODEL = "model-"
        const val PROBLEM = "problem-"
        const val SIGN_IN = "sign-in-"

        /** Long enough for making an account first. */
        const val SIGN_IN_SECONDS = 3600
    }
}
