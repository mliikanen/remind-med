package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.Reading
import com.mikonoma.remindmed.notes.EngineSettings
import com.mikonoma.remindmed.notes.NoteReader
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.async
import org.fuusio.kide.presentation.sideEffect

class SettingsProcessor(private val settings: EngineSettings, private val notes: NoteReader) :
    PresentationProcessor<SettingsIntent, SettingsState, SettingsEffect>(SettingsState()) {

    override suspend fun map(intent: SettingsIntent): Action<SettingsState, SettingsEffect>? = when (intent) {
        SettingsIntent.Show -> {
            if (!isObserving(CHOICE)) observe(CHOICE, settings.choice) { reduce { copy(choice = it) } }
            null
        }

        is SettingsIntent.Choose -> change { settings.choose(intent.engine) }

        is SettingsIntent.SaveKey -> change { chosen -> chosen?.let { settings.saveKey(it, intent.key) } }

        SettingsIntent.RemoveKey -> change { chosen -> chosen?.let { settings.removeKey(it) } }

        SettingsIntent.Test -> async(TEST) {
            reduce { copy(test = EngineTest.Running) }
            val test = when (val reading = notes.test()) {
                is Reading.Read -> EngineTest.Works
                is Reading.Failed -> EngineTest.Failed(reading.kind)
                null -> null
            }
            reduce { copy(test = test) }
        }

        SettingsIntent.Close -> sideEffect { SettingsEffect.Close }
    }

    /** What a test said no longer holds, and one that is running is cancelled. */
    private suspend fun change(change: suspend (chosen: String?) -> Unit): Action<SettingsState, SettingsEffect> {
        change(state.choice?.chosen)
        return async(TEST) { reduce { copy(test = null) } }
    }

    private companion object {
        const val CHOICE = "choice"
        const val TEST = "test"
    }
}
