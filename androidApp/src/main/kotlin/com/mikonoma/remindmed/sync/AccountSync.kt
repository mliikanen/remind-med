package com.mikonoma.remindmed.sync

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Duration.Companion.seconds

/** Runs the [sync], and shows how it went. */
class AccountSync(private val sync: Sync, private val status: AccountStatus) {
    /** False if it should be tried again later. */
    suspend fun now(): Boolean = try {
        sync.run()
        status.isRefused = false
        true
    } catch (e: CloudException) {
        status.isRefused = e.problem == CloudException.Problem.REFUSED
        status.isRefused
    } finally {
        status.refresh()
    }

    /** Takes in changes as they come, for as long as it is collected: while the app is visible, or the phone rings. */
    suspend fun follow() = status.state
        .map { it is AccountState.SignedIn && !it.needsSignIn && !it.isSigningOut }
        .distinctUntilChanged()
        .collectLatest { canSync ->
            while (canSync) {
                try {
                    sync.follow(onTaken = status::refresh)
                } catch (e: CloudException) {
                    status.isRefused = e.problem == CloudException.Problem.REFUSED
                    status.refresh()
                }
                delay(RETRY)
            }
        }

    private companion object {
        val RETRY = 30.seconds
    }
}
