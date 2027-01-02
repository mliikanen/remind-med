package com.mikonoma.remindmed.sync

import android.app.Activity
import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow

/** The account's service for the whole process. */
val scriptedAccounts = FakeAccounts()
val scriptedUser = User("scripted", "anna@example.com")

/** Signs in at once, without Google. */
class ScriptedAccount(context: Context) : Account {
    private val saved = context.getSharedPreferences("scripted-account", Context.MODE_PRIVATE)
    override val user = MutableStateFlow(scriptedUser.takeIf { saved.contains(it.id) })

    override suspend fun signIn(activity: Activity): SignIn {
        saved.edit(commit = true) { putBoolean(scriptedUser.id, true) }
        user.value = scriptedUser
        return SignIn.Done(scriptedUser)
    }

    override suspend fun signOut() {
        saved.edit(commit = true) { clear() }
        user.value = null
    }
}

fun account(context: Context): Account = ScriptedAccount(context)

@Suppress("UNUSED_PARAMETER") // The production app needs it.
fun cloud(context: Context): Cloud = FakeCloud(scriptedAccounts)
