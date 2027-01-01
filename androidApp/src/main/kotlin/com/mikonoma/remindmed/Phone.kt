package com.mikonoma.remindmed

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.edit

/** What the app needs from the phone's settings. */
interface Phone {
    fun problems(): List<Problem>

    /** Whether Android is still to ask about notifications, which the app explains first. */
    fun isNotificationQuestionAhead(): Boolean

    fun onNotificationsExplained()
}

class AndroidPhone(private val context: Context) : Phone {
    private val preferences by lazy { context.getSharedPreferences("first-use", Context.MODE_PRIVATE) }

    override fun problems() = Problem.entries.filter { it.exists(context) }

    override fun isNotificationQuestionAhead() = !preferences.getBoolean(ASKED, false) &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    override fun onNotificationsExplained() = preferences.edit { putBoolean(ASKED, true) }

    private companion object {
        const val ASKED = "asked-for-notifications"
    }
}
