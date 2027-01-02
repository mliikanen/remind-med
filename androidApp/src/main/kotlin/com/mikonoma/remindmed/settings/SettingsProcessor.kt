package com.mikonoma.remindmed.settings

import com.mikonoma.remindmed.labels.LabelReader
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineItem
import com.mikonoma.remindmed.notes.EngineSettings
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

class SettingsProcessor(private val settings: EngineSettings, private val connecting: Connecting, private val labels: LabelReader) :
    PresentationProcessor<SettingsIntent, SettingsState, SettingsEffect>(SettingsState()) {

    override suspend fun map(intent: SettingsIntent): Action<SettingsState, SettingsEffect>? = when (intent) {
        SettingsIntent.Show -> {
            if (!isObserving(CHOICE)) {
                observe(CHOICE, settings.choice) { reduce { copy(choice = it) } }
                observe(CONNECTING, connecting.progress) { reduce { copy(connecting = it) } }
            }
            val date = labels.registerDate()
            reduce { copy(registerDate = date) }
        }

        is SettingsIntent.Choose -> {
            settings.choose(intent.engine)
            null
        }

        SettingsIntent.Connect -> current?.let { connecting.start(it) }?.let { page -> sideEffect { SettingsEffect.OpenPage(page) } }

        is SettingsIntent.SaveKey -> {
            current?.let { settings.connect(it.id, intent.key) }
            null
        }

        SettingsIntent.ChooseModel -> sideEffect { SettingsEffect.ShowModels }

        SettingsIntent.Disconnect -> {
            current?.let { settings.disconnect(it.id) }
            null
        }

        SettingsIntent.Close -> sideEffect { SettingsEffect.Close }
    }

    private val current: EngineItem? get() = state.choice?.current

    private companion object {
        const val CHOICE = "choice"
        const val CONNECTING = "connecting"
    }
}
