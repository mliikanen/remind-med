package com.mikonoma.remindmed.settings

import com.mikonoma.remindmed.labels.LabelReader
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineItem
import com.mikonoma.remindmed.notes.EngineSettings
import com.mikonoma.remindmed.notes.PhoneReading
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.sync.Accounts
import org.fuusio.kide.presentation.Action
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.reduce
import org.fuusio.kide.presentation.sideEffect

class SettingsProcessor(
    private val settings: EngineSettings,
    private val connecting: Connecting,
    private val labels: LabelReader,
    private val accounts: Accounts,
    private val phoneReading: PhoneReading,
) : PresentationProcessor<SettingsIntent, SettingsState, SettingsEffect>(SettingsState()) {

    override suspend fun map(intent: SettingsIntent): Action<SettingsState, SettingsEffect>? = when (intent) {
        SettingsIntent.Show -> {
            if (!isObserving(CHOICE)) {
                observe(CHOICE, settings.choice) { reduce { copy(choice = it) } }
                observe(CONNECTING, connecting.progress) { reduce { copy(connecting = it) } }
                observe(ACCOUNT, accounts.state) { reduce { copy(account = it) } }
                observe(PHONE_MODEL, phoneReading.status) { reduce { copy(phoneModel = it) } }
            }
            phoneReading.refresh()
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

        SettingsIntent.DownloadModel -> {
            phoneReading.download()
            null
        }

        SettingsIntent.Close -> sideEffect { SettingsEffect.Close }

        is SettingsIntent.OfAccount -> mapAccount(intent)
    }

    private fun mapAccount(intent: SettingsIntent.OfAccount): Action<SettingsState, SettingsEffect>? = when (intent) {
        SettingsIntent.SignIn -> sideEffect { SettingsEffect.AskGoogle }

        is SettingsIntent.ChooseMeds -> {
            accounts.choose(intent.choice)
            null
        }

        SettingsIntent.SignOut -> reduce { copy(isSigningOut = true) }

        SettingsIntent.ConfirmSignOut -> {
            accounts.signOut(losesChanges = (state.account as? AccountState.SignedIn)?.wouldLoseChanges == true)
            reduce { copy(isSigningOut = false) }
        }

        SettingsIntent.CancelSignOut -> {
            accounts.staySignedIn()
            reduce { copy(isSigningOut = false) }
        }
    }

    private val current: EngineItem? get() = state.choice?.current

    private companion object {
        const val CHOICE = "choice"
        const val CONNECTING = "connecting"
        const val ACCOUNT = "account"
        const val PHONE_MODEL = "phone-model"
    }
}
