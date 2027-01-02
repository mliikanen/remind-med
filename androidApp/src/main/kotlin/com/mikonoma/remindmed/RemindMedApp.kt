package com.mikonoma.remindmed

import android.annotation.SuppressLint
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.work.Configuration
import com.mikonoma.remindmed.labels.MlKitRecognizer
import com.mikonoma.remindmed.labels.TextRecognizer
import com.mikonoma.remindmed.ui.registerScreens
import java.time.Instant
import java.time.ZoneId

const val REMINDER_CHANNEL = "reminders"

open class RemindMedApp :
    Application(),
    Configuration.Provider {
    /** WorkManager starts when it is first used, as it can't before the phone is unlocked. */
    override val workManagerConfiguration get() = Configuration.Builder().build()

    /** The only place that reads the clock. Everything else is given this, so that tests can give their own. */
    @SuppressLint("ClockRead")
    protected open fun now(): Instant = Instant.now()

    /** Reads photos of labels. Robolectric can't run the real one. */
    protected open fun recognizer(): TextRecognizer = MlKitRecognizer()

    val graph by lazy { AppGraph(this, ::recognizer, ::now, ZoneId::systemDefault) }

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
                    graph.startSync()
                }
            }
            registerReceiver(onUnlocked, IntentFilter(Intent.ACTION_USER_UNLOCKED))
        }
        // However the process was started, the alarms are brought up to date first.
        graph.engine.wake()
        graph.reminders.edit { cleanUp() }
        graph.startSync()
        registerScreens(graph)
    }
}

/** Only for what Android creates itself: activities, receivers and services. Everything else is given what it needs. */
val Context.graph: AppGraph get() = (applicationContext as RemindMedApp).graph
