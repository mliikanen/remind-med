package com.mikonoma.remindmed.sync

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

data class User(val id: String, val email: String)

sealed interface SignIn {
    data class Done(val user: User) : SignIn

    data object Cancelled : SignIn

    data object Failed : SignIn
}

/** Who is signed in with Google on this phone. */
interface Account {
    val user: StateFlow<User?>

    /** Shows Google's own dialogs over [activity]. */
    suspend fun signIn(activity: Activity): SignIn

    suspend fun signOut()
}

/** Syncs while the app isn't in use. Each needs a connection, and waits for one. */
interface SyncJobs {
    fun soon()

    fun regularly()

    fun stop()
}
