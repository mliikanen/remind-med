package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.KeyHint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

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

/** An engine that the user can choose, and the last characters of its key. [keyEnding] is null if there is no key. */
data class EngineItem(val id: String, val name: String, val keyHint: KeyHint, val keyEnding: String?) {
    val hasKey get() = keyEnding != null
}

/** [chosen] is the ID of an engine, or null if notes aren't sent anywhere. */
data class EngineChoice(val engines: List<EngineItem>, val chosen: String?) {
    /** What reads the notes, if it has all it needs. */
    val usable: EngineItem? get() = engines.find { it.id == chosen && it.hasKey }
}

class ReadyEngine(val engine: Engine, val key: ApiKey)

/** Which of [engines] the user has chosen, and their keys for them. Only [NoteReader] gets to see a key. */
class EngineSettings(
    private val engines: List<Engine>,
    private val values: PrivateValues,
    private val cipher: KeyCipher,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val changes = MutableStateFlow(0)

    val choice: Flow<EngineChoice> = changes.map { read() }.flowOn(dispatcher)

    suspend fun choose(id: String?) = change { values[CHOSEN] = id }

    suspend fun saveKey(id: String, key: ApiKey) = change { values[keyName(id)] = cipher.encrypt(key.value) }

    suspend fun removeKey(id: String) = change { values[keyName(id)] = null }

    /** The chosen engine with its key, or null if one of them is missing. */
    suspend fun ready(): ReadyEngine? = withContext(dispatcher) {
        engines.find { it.id == values[CHOSEN] }?.let { engine -> key(engine.id)?.let { ReadyEngine(engine, it) } }
    }

    private suspend fun change(write: () -> Unit) = withContext(dispatcher) {
        write()
        changes.update { it + 1 }
    }

    private fun read() = EngineChoice(
        engines.map { EngineItem(it.id, it.name, it.keyHint, key(it.id)?.ending) },
        // An engine that is no longer offered isn't chosen either.
        chosen = values[CHOSEN]?.takeIf { id -> engines.any { it.id == id } },
    )

    private fun key(id: String): ApiKey? = values[keyName(id)]?.let(cipher::decrypt)?.let(ApiKey::of)

    private fun keyName(id: String) = "key-$id"

    private companion object {
        const val CHOSEN = "chosen"
    }
}
