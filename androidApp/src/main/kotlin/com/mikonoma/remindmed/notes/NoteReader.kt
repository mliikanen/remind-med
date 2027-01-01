package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.Reading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Reads notes with the engine that the user has set up. Nothing else in the app sends anything anywhere. */
class NoteReader(private val settings: EngineSettings, private val parser: NoteParser) {
    /** The name of the engine that notes go to, or null if none is set up. */
    val engine: Flow<String?> = settings.choice.map { it.usable?.name }.distinctUntilChanged()

    /** Sends [note], and nothing else about the user. Null if no engine is set up. */
    suspend fun read(note: String): Reading? = settings.ready()?.let { parser.read(note, it.engine, it.key) }

    /** Tries the engine with an instruction that is nobody's. */
    suspend fun test(): Reading? = read("1 tabletti aamulla ja 2 tablettia illalla 10 päivän ajan.")
}
