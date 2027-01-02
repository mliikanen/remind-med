package com.mikonoma.noteparser

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.SocketTimeoutException

sealed interface Reading {
    /** [place] is null if the engine has only one. */
    data class Read(val suggestion: Suggestion, val place: Place? = null) : Reading

    data class Failed(val kind: FailureKind) : Reading
}

/** Asks an engine what a note says. The answer is a suggestion for the user to check, and has no other effect. */
class NoteParser(private val http: Http = EncryptedHttp()) {
    /** [key] is null for an engine that needs none. */
    suspend fun read(note: String, engine: Engine, model: Model, key: ApiKey?): Reading = when (val reply = ask(note, engine, model, key)) {
        is EngineReply.Failure -> Reading.Failed(reply.kind)
        is EngineReply.Text -> reading(reply.json, note, reply.place)
    }

    internal suspend fun ask(note: String, engine: Engine, model: Model, key: ApiKey?): EngineReply = when (engine) {
        is HttpEngine ->
            if (key == null) {
                EngineReply.Failure(FailureKind.KEY_REFUSED)
            } else {
                send(engine.request(question(note), model, key), EngineReply::Failure, engine::answer)
            }

        is DirectEngine -> withTimeoutOrNull(TIMEOUT_MS) { engine.ask(question(note), model) } ?: EngineReply.Failure(FailureKind.TIMED_OUT)
    }

    /** Finishes a sign-in with the [code] that the browser returned. */
    suspend fun connect(signIn: Connection.SignIn, code: String, attempt: SignInAttempt): Connected =
        send(signIn.exchange(code, attempt.verifier), Connected::Failed) { response ->
            signIn.key(response)?.let { Connected.WithKey(it) } ?: Connected.Failed(FailureKind.OTHER)
        }

    /** What the provider has now, or null if that can't be told. */
    suspend fun list(catalogue: Catalogue): Listing? {
        val responses = coroutineScope { catalogue.requests.map { async { send(it, { null }, { response -> response }) } }.awaitAll() }
        return if (null in responses) null else catalogue.read(responses.filterNotNull())
    }

    private suspend fun <T> send(request: HttpRequest, failed: (FailureKind) -> T, read: (HttpResponse) -> T): T = try {
        read(withTimeout(TIMEOUT_MS) { http.send(request) })
    } catch (_: TimeoutCancellationException) {
        failed(FailureKind.TIMED_OUT)
    } catch (_: SocketTimeoutException) {
        failed(FailureKind.TIMED_OUT)
    } catch (_: IOException) {
        failed(FailureKind.NO_CONNECTION)
    }

    companion object {
        internal const val TIMEOUT_MS = 30_000L

        fun question(note: String) = Question(INSTRUCTIONS, note, ANSWER_SCHEMA)

        internal fun reading(json: String, note: String, place: Place? = null): Reading =
            checkedSuggestion(json, note)?.let { Reading.Read(it, place) } ?: Reading.Failed(FailureKind.UNREADABLE)
    }
}
