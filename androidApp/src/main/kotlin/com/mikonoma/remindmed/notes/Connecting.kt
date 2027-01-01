package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.Connected
import com.mikonoma.noteparser.Connection
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.SignInAttempt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant

/** Signing in to a service in the browser. The browser comes back through the activity, so this lives longer than a screen. */
class Connecting(
    private val engines: List<Engine>,
    private val settings: EngineSettings,
    private val saved: SavedSetup,
    private val parser: NoteParser,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Instant = Instant::now,
) {
    sealed interface Progress {
        data object None : Progress

        /** The browser came back, and its code is being exchanged for a key. */
        data object Finishing : Progress

        data class Failed(val kind: FailureKind) : Progress
    }

    private val finishing = Mutex()
    private val current = MutableStateFlow<Progress>(Progress.None)
    val progress: StateFlow<Progress> = current.asStateFlow()

    /** What to open in the browser. */
    suspend fun start(engine: EngineItem): String? {
        val signIn = engine.connection as? Connection.SignIn ?: return null
        val attempt = SignInAttempt.new()
        withContext(dispatcher) { saved.startSignIn(engine.id, attempt, now()) }
        current.value = Progress.None
        return signIn.page(attempt.challenge, attempt.state, RETURN_TO)
    }

    /** The browser opened [RETURN_TO] with these. Anyone can do that, so nothing happens unless the app started this very sign-in. */
    suspend fun finish(state: String?, code: String?) {
        // One at a time, as the same address can be opened twice, and its code works once.
        if (state != null) finishing.withLock { finishStarted(state, code) }
    }

    private suspend fun finishStarted(state: String, code: String?) {
        val (engine, attempt) = withContext(dispatcher) {
            engines.firstNotNullOfOrNull { engine -> saved.takeSignIn(engine.id, state, now())?.let { engine to it } }
        } ?: return
        val signIn = engine.connection as? Connection.SignIn ?: return
        // Without a code the user didn't approve, and knows it.
        if (code == null) return
        current.value = Progress.Finishing
        val connected = parser.connect(signIn, code, attempt)
        val isCurrent = settings.finishSignIn(engine.id, state, (connected as? Connected.WithKey)?.key)
        current.value = if (isCurrent && connected is Connected.Failed) Progress.Failed(connected.kind) else Progress.None
    }

    companion object {
        /** Android opens it in the app, as hosting/.well-known/assetlinks.json tells it to. The manifest has it too. */
        const val RETURN_TO = "https://remind-med-e8889.web.app/connected"
    }
}
