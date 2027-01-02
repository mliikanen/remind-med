package com.mikonoma.remindmed.sync

import android.app.Activity
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.store.Membership
import com.mikonoma.remindmed.store.SyncStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.seconds

/** What the user does when both the phone and the account have meds. */
enum class MedsChoice { KEEP_BOTH, KEEP_ACCOUNTS, CANCEL, ASK_AGAIN }

/** Signing in and out, and what happens to the phone's meds then. Nothing that reminders need waits for this. */
class Accounts(
    private val account: Account,
    private val cloud: Cloud,
    private val store: SyncStore,
    private val engine: ReminderEngine,
    private val phone: Sync,
    private val status: AccountStatus,
    private val jobs: SyncJobs,
    private val scope: CoroutineScope,
    private val now: () -> Instant,
    private val zone: () -> ZoneId,
) {
    val state: StateFlow<AccountState> = status.state
    val sync = AccountSync(phone, status)

    /** With Google, also while the user still chooses which meds to keep. */
    val isSignedIn: Boolean get() = account.user.value != null

    /** One of signing in, choosing and signing out at a time. */
    private val changing = Mutex()
    private val isStarted = AtomicBoolean()

    /** Goes on from where the app was when it ended. */
    fun start() {
        if (isStarted.getAndSet(true)) return
        scope.launch { account.user.collect { status.updatePhoto() } }
        scope.launch {
            changing.withLock {
                // Ended in the middle of signing in, before anything was shared.
                if (store.membership == null && account.user.value != null) account.signOut()
                if (store.membership?.isChoosing == true) askWhichToKeep()
                if (status.isMember) jobs.regularly()
            }
            var asked: Long? = null
            combine(engine.state, account.user) { _, _ -> }.collect {
                val newest = store.unsent().maxOfOrNull { it.entry }
                if (status.isMember && newest != null && newest != asked) jobs.soon()
                asked = newest
                status.refresh()
            }
        }
    }

    /** Google's sign-in is shown over [activity]. */
    fun signIn(activity: Activity) = signIn { account.signIn(activity) }

    /** Does nothing if the user is signing in or out already. */
    fun signIn(ask: suspend () -> SignIn) {
        if (!changing.tryLock()) return
        scope.launch {
            try {
                status.show(AccountState.SigningIn)
                when (val result = ask()) {
                    SignIn.Cancelled -> status.show()
                    SignIn.Failed -> status.show(SignInProblem.FAILED)
                    is SignIn.Done -> join(result.user)
                }
            } finally {
                changing.unlock()
            }
        }
    }

    private suspend fun join(user: User) {
        val member = store.membership
        when {
            member == null -> try {
                val inAccount = cloud.changes(user.id)
                val membership = Membership(user.id, now().local(zone()))
                val isPhoneEmpty = engine.state.value.schedules.isEmpty()
                if (!isPhoneEmpty && inAccount.hasUnreadable) {
                    cancel(SignInProblem.NEEDS_UPDATE)
                } else if (!isPhoneEmpty && inAccount.meds.any { it.content != null }) {
                    store.membership = membership.copy(isChoosing = true)
                    askWhichToKeep()
                } else {
                    begin(membership, inAccount)
                }
            } catch (e: CloudException) {
                account.signOut()
                status.show(if (e.problem == CloudException.Problem.UNREACHABLE) SignInProblem.UNREACHABLE else SignInProblem.FAILED)
            }

            member.user == user.id -> {
                sync.now()
                status.show()
            }

            // This phone's meds belong to another account, which has to be signed out of first.
            else -> {
                account.signOut()
                status.show(SignInProblem.OTHER_ACCOUNT)
            }
        }
    }

    /** Takes in what was just read [inAccount] first, so that its reminders are here even if the connection is lost now. */
    private suspend fun begin(membership: Membership, inAccount: Changes?) {
        store.join(membership.copy(isChoosing = false))
        inAccount?.let { phone.takeIn(membership.user, it) }
        jobs.regularly()
        sync.now()
        status.show()
    }

    private suspend fun askWhichToKeep() {
        val member = store.membership ?: return
        // The phone's own were removed, but the app ended right after that.
        if (engine.state.value.schedules.isEmpty()) return begin(member, inAccount = null)
        status.show()
        val inAccount = try {
            cloud.changes(member.user)
        } catch (_: CloudException) {
            null
        }
        if (inAccount?.hasUnreadable == true) cancel(SignInProblem.NEEDS_UPDATE) else status.ask(inAccount)
    }

    /** Ends a sign-in that hasn't shared anything yet. */
    private suspend fun cancel(problem: SignInProblem) {
        store.membership = null
        account.signOut()
        status.show(problem)
    }

    fun choose(choice: MedsChoice) = scope.launch {
        changing.withLock {
            val member = store.membership?.takeIf { it.isChoosing } ?: return@withLock
            when (choice) {
                MedsChoice.KEEP_BOTH, MedsChoice.KEEP_ACCOUNTS -> keep(member, isOnlyAccounts = choice == MedsChoice.KEEP_ACCOUNTS)

                MedsChoice.CANCEL -> {
                    store.membership = null
                    account.signOut()
                    status.show()
                }

                MedsChoice.ASK_AGAIN -> askWhichToKeep()
            }
        }
    }

    /** The account may have changed since the user was asked. Until it has been read, nothing changes here, and the user can choose again. */
    private suspend fun keep(member: Membership, isOnlyAccounts: Boolean) {
        val inAccount = try {
            cloud.changes(member.user)
        } catch (_: CloudException) {
            return status.ask(inAccount = null)
        }
        if (inAccount.hasUnreadable) return cancel(SignInProblem.NEEDS_UPDATE)
        if (isOnlyAccounts) phone.clearPhone(leaves = false, losesChanges = true)
        begin(member, inAccount)
    }

    /** Sends what the account doesn't have yet, and then clears the phone. If that can't be sent, only when the user accepts losing it ([losesChanges]). */
    fun signOut(losesChanges: Boolean = false) = scope.launch {
        changing.withLock {
            if (!status.isMember) return@withLock
            status.changeSignedIn { it.copy(isSigningOut = true, wouldLoseChanges = false) }
            if (!losesChanges) withTimeoutOrNull(SENDING) { sync.now() }
            if (!phone.clearPhone(leaves = true, losesChanges = losesChanges)) {
                status.changeSignedIn { it.copy(isSigningOut = false, wouldLoseChanges = true) }
            } else {
                jobs.stop()
                status.isRefused = false
                account.signOut()
                status.show()
            }
        }
    }

    fun staySignedIn() = status.changeSignedIn { it.copy(wouldLoseChanges = false) }

    private companion object {
        val SENDING = 10.seconds
    }
}
