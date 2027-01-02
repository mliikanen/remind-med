package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineChoice
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState
import java.time.LocalDate

/** It never has a key: Kide's debug tools show the state. */
data class SettingsState(
    /** Null until it is known. */
    val choice: EngineChoice? = null,
    val connecting: Connecting.Progress = Connecting.Progress.None,
    /** As of when the app knows the names of meds. Null until it is known. */
    val registerDate: LocalDate? = null,
) : ViewState

sealed interface SettingsIntent : ViewIntent {
    data object Show : SettingsIntent

    /** Between several services. */
    data class Choose(val engine: String) : SettingsIntent
    data object Connect : SettingsIntent

    /** For a service without a sign-in. What the user types stays in the text field until then, and an [ApiKey] never prints. */
    data class SaveKey(val key: ApiKey) : SettingsIntent
    data object ChooseModel : SettingsIntent
    data object Disconnect : SettingsIntent
    data object Close : SettingsIntent
}

sealed interface SettingsEffect : SideEffect {
    data object Close : SettingsEffect
    data object ShowModels : SettingsEffect

    /** In the browser. */
    data class OpenPage(val url: String) : SettingsEffect {
        // The address has the sign-in's state.
        override fun toString() = "OpenPage"
    }
}
