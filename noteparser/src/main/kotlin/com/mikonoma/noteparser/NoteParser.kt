package com.mikonoma.noteparser

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.SocketTimeoutException

sealed interface Reading {
    data class Read(val suggestion: Suggestion) : Reading

    data class Failed(val kind: FailureKind) : Reading
}

/** Asks an engine what a note says. The answer is a suggestion for the user to check, and has no other effect. */
class NoteParser(private val http: Http = EncryptedHttp()) {
    suspend fun read(note: String, engine: Engine, key: ApiKey): Reading = when (val reply = ask(note, engine, key)) {
        is EngineReply.Failure -> Reading.Failed(reply.kind)
        is EngineReply.Text -> reading(reply.json, note)
    }

    internal suspend fun ask(note: String, engine: Engine, key: ApiKey): EngineReply = try {
        engine.answer(withTimeout(TIMEOUT_MS) { http.send(engine.request(question(note), key)) })
    } catch (_: TimeoutCancellationException) {
        EngineReply.Failure(FailureKind.TIMED_OUT)
    } catch (_: SocketTimeoutException) {
        EngineReply.Failure(FailureKind.TIMED_OUT)
    } catch (_: IOException) {
        EngineReply.Failure(FailureKind.NO_CONNECTION)
    }

    internal companion object {
        const val TIMEOUT_MS = 30_000L

        fun question(note: String) = Question(INSTRUCTIONS, note, ANSWER_SCHEMA)

        fun reading(json: String, note: String): Reading = checkedSuggestion(json, note)?.let { Reading.Read(it) } ?: Reading.Failed(FailureKind.UNREADABLE)
    }
}
