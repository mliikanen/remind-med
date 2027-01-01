package com.mikonoma.remindmed

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes

/** A phone setting that would keep a reminder from being seen or heard, and where to change it. */
enum class Problem(@param:StringRes val text: Int) {
    NOTIFICATIONS(R.string.problem_notifications) {
        override fun exists(context: Context): Boolean {
            val notifications = context.getSystemService(NotificationManager::class.java)
            return !notifications.areNotificationsEnabled() ||
                notifications.getNotificationChannel(REMINDER_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
        }

        override fun settings(context: Context): Intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    },
    FULL_SCREEN(R.string.problem_full_screen) {
        override fun exists(context: Context) = !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

        override fun settings(context: Context) = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.fromParts("package", context.packageName, null))
    },
    VOLUME(R.string.problem_volume) {
        override fun exists(context: Context): Boolean {
            val audio = context.getSystemService(AudioManager::class.java)
            return audio.getStreamVolume(AudioManager.STREAM_ALARM) <= audio.getStreamMinVolume(AudioManager.STREAM_ALARM)
        }

        override fun settings(context: Context) = Intent(Settings.ACTION_SOUND_SETTINGS)
    }, ;

    abstract fun exists(context: Context): Boolean

    abstract fun settings(context: Context): Intent
}
