package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.SyncStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

sealed interface AccountState {
    data class SignedOut(val problem: SignInProblem? = null) : AccountState

    data object SigningIn : AccountState

    /** Both the phone and the account have meds. The account's names are null while it can't be reached. */
    data class Choosing(val onPhone: List<String>, val inAccount: List<String>?) : AccountState

    data class SignedIn(
        val email: String?,
        val upToDateAt: LocalDateTime? = null,
        val hasUnsent: Boolean = false,
        val needsSignIn: Boolean = false,
        /** The account has something that only a newer version of the app can read. */
        val needsUpdate: Boolean = false,
        val problem: SignInProblem? = null,
        /** The user wants to sign out, but not everything could be sent. */
        val wouldLoseChanges: Boolean = false,
        val isSigningOut: Boolean = false,
        /** Their picture, once it is on the phone. */
        val photo: File? = null,
    ) : AccountState
}

enum class SignInProblem {
    FAILED,
    UNREACHABLE,
    OTHER_ACCOUNT,

    /** The account has something that only a newer version of the app can read, so the user can't be asked which meds to keep. */
    NEEDS_UPDATE,
}

/** What the screens show of the account: what is stored, and what the user is doing. */
class AccountStatus(
    private val account: Account,
    private val store: SyncStore,
    private val engine: ReminderEngine,
    private val meds: MedStore,
    private val sync: Sync,
    private val photos: AccountPhotos,
    private val zone: () -> ZoneId,
) {
    /** Whether the service has refused this phone, until it accepts it again. */
    var isRefused = false

    private val current = MutableStateFlow(stored())
    val state: StateFlow<AccountState> = current.asStateFlow()

    /** Whether this phone shares its meds. */
    val isMember get() = store.membership?.isChoosing == false

    fun show(state: AccountState = stored()) {
        current.value = state
    }

    fun show(problem: SignInProblem) = when (val stored = stored()) {
        is AccountState.SignedIn -> show(stored.copy(problem = problem))
        else -> show(AccountState.SignedOut(problem))
    }

    /** Shows what has changed, unless the user is signing in or choosing. */
    fun refresh() = changeSignedIn { shown ->
        (stored() as? AccountState.SignedIn)?.copy(
            problem = shown.problem,
            wouldLoseChanges = shown.wouldLoseChanges,
            isSigningOut = shown.isSigningOut,
        ) ?: shown
    }

    fun changeSignedIn(change: (AccountState.SignedIn) -> AccountState.SignedIn) = current.update { if (it is AccountState.SignedIn) change(it) else it }

    /** Keeps only the picture of whoever is signed in. */
    suspend fun updatePhoto() {
        photos.keepOnly(account.user.value?.photo)
        refresh()
    }

    /** Asks which meds to keep. Null [inAccount] if the account can't be reached. */
    fun ask(inAccount: Changes?) = show(AccountState.Choosing(namesOnPhone(), inAccount?.run { meds.mapNotNull { it.content?.med?.name }.sorted() }))

    private fun namesOnPhone() = meds.meds(engine.state.value.schedules).map { it.name }.sorted()

    private fun stored(): AccountState {
        val member = store.membership ?: return AccountState.SignedOut()
        if (member.isChoosing) return AccountState.Choosing(namesOnPhone(), inAccount = null)
        return AccountState.SignedIn(
            email = account.user.value?.email,
            upToDateAt = member.upToDateAt?.local(zone()),
            hasUnsent = store.hasUnsent,
            needsSignIn = isRefused || account.user.value == null,
            needsUpdate = sync.needsUpdate || store.newerMeds.value.isNotEmpty(),
            photo = photos.saved(account.user.value?.photo),
        )
    }
}
