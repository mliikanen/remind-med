package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.Reading

/** Reads notes with the model that the user has chosen. Nothing else in the app sends a note anywhere. */
class NoteReader(private val settings: EngineSettings, private val parser: NoteParser) {
    /**
     * Sends [note], and nothing else about the user. Null if the service isn't connected or no model is chosen. It doesn't check first if the
     * model can be used: the answer tells, and what doesn't pass by itself is kept for the settings.
     */
    suspend fun read(note: String): Reading? {
        val ready = settings.ready() ?: return null
        val reading = parser.read(note, ready.engine, ready.model, ready.key)
        when {
            reading !is Reading.Failed || reading.kind == FailureKind.UNREADABLE -> settings.saveProblem(ready, null)
            reading.kind in LASTING -> settings.saveProblem(ready, reading.kind)
        }
        return reading
    }

    private companion object {
        val LASTING = setOf(FailureKind.KEY_REFUSED, FailureKind.NO_CREDIT, FailureKind.MODEL_GONE, FailureKind.NOT_PRIVATE)
    }
}
