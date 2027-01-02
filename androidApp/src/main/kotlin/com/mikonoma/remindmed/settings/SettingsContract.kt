package com.mikonoma.remindmed.settings

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.engines.PhoneModelStatus
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineChoice
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.sync.MedsChoice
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
    /** Null until it is known. */
    val account: AccountState? = null,
    val phoneModel: PhoneModelStatus = PhoneModelStatus.Unknown,
    /** Whether the user is asked to confirm signing out. */
    val isSigningOut: Boolean = false,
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

    /** The phone's own model, which isn't downloaded before the user asks for it. */
    data object DownloadModel : SettingsIntent
    data object Close : SettingsIntent

    sealed interface OfAccount : SettingsIntent

    /** With Google, also again. */
    data object SignIn : OfAccount
    data class ChooseMeds(val choice: MedsChoice) : OfAccount
    data object SignOut : OfAccount
    data object ConfirmSignOut : OfAccount
    data object CancelSignOut : OfAccount
}

sealed interface SettingsEffect : SideEffect {
    data object Close : SettingsEffect
    data object ShowModels : SettingsEffect

    /** Google's sign-in needs the activity. */
    data object AskGoogle : SettingsEffect

    /** In the browser. */
    data class OpenPage(val url: String) : SettingsEffect {
        // The address has the sign-in's state.
        override fun toString() = "OpenPage"
    }
}
