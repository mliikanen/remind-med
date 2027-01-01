package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.remindmed.notes.EngineChoice
import org.fuusio.kide.presentation.SideEffect
import org.fuusio.kide.presentation.ViewIntent
import org.fuusio.kide.presentation.ViewState

/** It never has a key: Kide's debug tools show the state. */
data class SettingsState(
    /** Null until it is known. */
    val choice: EngineChoice? = null,
    val test: EngineTest? = null,
) : ViewState

sealed interface EngineTest {
    data object Running : EngineTest

    data object Works : EngineTest

    data class Failed(val kind: FailureKind) : EngineTest
}

sealed interface SettingsIntent : ViewIntent {
    data object Show : SettingsIntent

    /** Null is no engine. */
    data class Choose(val engine: String?) : SettingsIntent

    /** For the chosen engine. What the user types stays in the text field until then, and an [ApiKey] never prints. */
    data class SaveKey(val key: ApiKey) : SettingsIntent
    data object RemoveKey : SettingsIntent
    data object Test : SettingsIntent
    data object Close : SettingsIntent
}

sealed interface SettingsEffect : SideEffect {
    data object Close : SettingsEffect
}
