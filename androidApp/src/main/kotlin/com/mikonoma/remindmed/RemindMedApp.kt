package com.mikonoma.remindmed

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.mikonoma.remindmed.ui.registerScreens

const val REMINDER_CHANNEL = "reminders"

class RemindMedApp : Application() {
    val graph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        startDebugging(this)
        val channel = NotificationChannel(REMINDER_CHANNEL, getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH)
        // The service plays the sound itself: a notification's sound would stop when the notification is seen.
        channel.setSound(null, null)
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        if (graph.meds.value == null) {
            val onUnlocked = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    graph.onUnlocked()
                    graph.reminders.edit { cleanUp() }
                }
            }
            registerReceiver(onUnlocked, IntentFilter(Intent.ACTION_USER_UNLOCKED))
        }
        // However the process was started, the alarms are brought up to date first.
        graph.engine.wake()
        graph.reminders.edit { cleanUp() }
        registerScreens(graph)
    }
}

/** Only for what Android creates itself: activities, receivers and services. Everything else is given what it needs. */
val Context.graph: AppGraph get() = (applicationContext as RemindMedApp).graph
