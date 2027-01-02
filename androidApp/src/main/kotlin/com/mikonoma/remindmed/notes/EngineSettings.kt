package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Catalogue
import com.mikonoma.noteparser.Connection
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Price
import com.mikonoma.noteparser.Verdict
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * The model that the user chose, with the name it had then. So the app can say which one it was when neither the app nor the service knows it
 * any more.
 */
@Serializable
data class ChosenModel(
    val id: String,
    val name: String,
    val canLimitThinking: Boolean = true,
    /** When it was chosen. */
    val price: Price? = null,
)

/** Why the service couldn't be used the last time, if that doesn't pass by itself. */
@Serializable
data class LastingProblem(val kind: FailureKind, val atEpochSecond: Long)

/** A service that reads notes, and what the user has set up of it. [keyEnding] has the last characters of the key, and is null without one. */
data class EngineItem(
    val id: String,
    val name: String,
    val connection: Connection,
    val catalogue: Catalogue?,
    /** Those that we have evaluated. */
    val models: List<Model>,
    val keyEnding: String?,
    val model: ChosenModel?,
    val problem: LastingProblem?,
) {
    /** A service that uses the app's own account takes no connecting: choosing how it reads is enough. */
    val isConnected get() = keyEnding != null || (usesAppAccount && model != null)
    val usesAppAccount get() = connection == Connection.AppAccount
    val flaw get() = models.find { it.id == model?.id }?.flaw
    val isModelTested get() = models.any { it.id == model?.id && it.verdict == Verdict.TESTED }
}

/** [chosen] is the ID of a service, or null while the user has to choose between several. */
data class EngineChoice(val engines: List<EngineItem>, val chosen: String?) {
    val current: EngineItem? get() = engines.find { it.id == chosen }
}

/** [key] is null if the engine needs none. */
class ReadyEngine(val engine: Engine, val model: Model, val key: ApiKey?)

/**
 * The services in [engines], the user's keys for them, and the model that the user chose. Only [NoteReader] gets to see a key.
 *
 * There is no default model, and nothing but [chooseModel] sets one. That isn't a missing convenience: the model decides what the user pays,
 * who reads their notes and how well, so a default would decide that for them, and changing it in an update would do so again without their
 * knowing. For the same reason a model that stops working stays chosen until the user chooses another.
 */
class EngineSettings(
    private val engines: List<Engine>,
    private val saved: SavedSetup,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Instant,
) {
    private val changes = MutableStateFlow(0)
    private val writing = Mutex()

    val choice: Flow<EngineChoice> = changes.map { read() }.flowOn(dispatcher)

    suspend fun current(): EngineChoice = withContext(dispatcher) { read() }

    suspend fun choose(engine: String) = change { saved.chosen = engine }

    suspend fun chooseModel(engine: String, model: ChosenModel) = change {
        saved.setModel(engine, model)
        saved.setProblem(engine, null)
    }

    suspend fun connect(engine: String, key: ApiKey) = change {
        saved.setKey(engine, key)
        saved.setProblem(engine, null)
    }

    /** As [connect], unless the sign-in with this [state] has been overtaken, which returns false. Without a [key] it only ends the sign-in. */
    suspend fun finishSignIn(engine: String, state: String, key: ApiKey?): Boolean {
        var isCurrent = false
        change {
            isCurrent = saved.finishSignIn(engine, state, key)
            if (isCurrent && key != null) saved.setProblem(engine, null)
        }
        return isCurrent
    }

    /** Forgets everything about the service, also the model. */
    suspend fun disconnect(engine: String) = change { saved.forget(engine) }

    /** What the last answer said about [used]. Null means that it works. Says nothing about a model or a key that the user has changed to since. */
    suspend fun saveProblem(used: ReadyEngine, kind: FailureKind?) = change {
        val engine = used.engine.id
        if (saved.model(engine)?.id == used.model.id &&
            saved.key(engine) == used.key
        ) {
            saved.setProblem(engine, kind?.let { LastingProblem(it, now().epochSecond) })
        }
    }

    /** The current service with its key and the chosen model, or null if something is missing. */
    suspend fun ready(): ReadyEngine? = withContext(dispatcher) {
        val engine = engines.find { it.id == chosen() } ?: return@withContext null
        val model = saved.model(engine.id) ?: return@withContext null
        val verdict = engine.models.find { it.id == model.id }?.verdict ?: Verdict.CANDIDATE
        val key = saved.key(engine.id)
        if (key == null && engine.connection != Connection.AppAccount) return@withContext null
        ReadyEngine(engine, Model(model.id, model.name, verdict, canLimitThinking = model.canLimitThinking), key)
    }

    /** One at a time, as [saveProblem] first looks at what the user may be changing. */
    private suspend fun change(write: () -> Unit) = withContext(dispatcher) {
        writing.withLock { write() }
        changes.update { it + 1 }
    }

    private fun read() = EngineChoice(
        engines.map { engine ->
            EngineItem(
                engine.id,
                engine.name,
                engine.connection,
                engine.catalogue,
                engine.models,
                saved.key(engine.id)?.ending,
                saved.model(engine.id),
                saved.problem(engine.id),
            )
        },
        chosen(),
    )

    /**
     * With only one service there is nothing to choose. One that is no longer offered isn't chosen either. Whoever connected the only one
     * there was, and then got an update that adds another, has chosen that one without it being saved.
     */
    private fun chosen(): String? = engines.singleOrNull()?.id
        ?: when (val id = saved.chosen) {
            null -> engines.singleOrNull { saved.key(it.id) != null }?.id
            else -> id.takeIf { engines.any { it.id == id } }
        }
}
