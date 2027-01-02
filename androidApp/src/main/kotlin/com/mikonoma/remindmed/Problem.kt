package com.mikonoma.remindmed

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes

/** A phone setting that gets in the way of reminders, and where to change it. Those that [can make the user miss one][canMissReminder] come first. */
enum class Problem(@param:StringRes val text: Int, val canMissReminder: Boolean) {
    NOTIFICATIONS(R.string.problem_notifications, canMissReminder = true) {
        override fun exists(context: Context): Boolean {
            val notifications = context.getSystemService(NotificationManager::class.java)
            return !notifications.areNotificationsEnabled() ||
                notifications.getNotificationChannel(REMINDER_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        }

        override fun settings(context: Context): Intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    },
    VOLUME(R.string.problem_volume, canMissReminder = true) {
        override fun exists(context: Context): Boolean {
            val audio = context.getSystemService(AudioManager::class.java)
            return audio.getStreamVolume(AudioManager.STREAM_ALARM) <= audio.getStreamMinVolume(AudioManager.STREAM_ALARM)
        }

        override fun settings(context: Context) = Intent(Settings.ACTION_SOUND_SETTINGS)
    },
    FULL_SCREEN(R.string.problem_full_screen, canMissReminder = false) {
        override fun exists(context: Context) = !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

        override fun settings(context: Context) = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.fromParts("package", context.packageName, null))
    }, ;

    abstract fun exists(context: Context): Boolean

    abstract fun settings(context: Context): Intent
}
