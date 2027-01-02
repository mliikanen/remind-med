package com.mikonoma.remindmed.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.IBinder
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.net.toUri
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.REMINDER_CHANNEL
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.graph
import com.mikonoma.remindmed.reminder.Phase
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

/** Owns the sound and vibration of a ringing reminder, and the notification that opens [RingingActivity]. */
class RingingService : Service() {
    private val scope = MainScope()
    private var player: MediaPlayer? = null
    private var notificationId = FIRST_NOTIFICATION_ID

    // The ringing screen keeps the display on, so if it was in front, the power button was pressed. That snoozes.
    // Otherwise the display timed out in another app, and the ringing screen takes over (design decision 5).
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (graph.engine.state.value.phase !is Phase.Ringing) return
            if (RingingActivity.isInFront) graph.engine.snooze() else openRingingScreen()
        }
    }

    private val vibrator: Vibrator get() = getSystemService(VibratorManager::class.java).defaultVibrator

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        openRingingScreen()
        if (player == null) {
            startSound()
            // Only after startForeground, which Android requires even if the reminder has ended by now.
            scope.launch {
                graph.engine.state.first { it.phase !is Phase.Ringing }
                stopSelf()
            }
            scope.launch {
                graph.reminders.reminder.collect {
                    if (it.isRinging) getSystemService(NotificationManager::class.java).notify(notificationId, notification(it))
                }
            }
            // It may be answered on another phone.
            scope.launch { graph.followAccount() }
        }
        // Not sticky: the scheduled alarm restarts the sound if the process dies (design decision 3).
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        scope.cancel()
        unregisterReceiver(screenOff)
        player?.release()
        vibrator.cancel()
        super.onDestroy()
    }

    /** Android opens a full-screen intent only for a new notification, so each call posts under the other of two IDs. */
    private fun openRingingScreen() {
        notificationId = if (notificationId == FIRST_NOTIFICATION_ID) SECOND_NOTIFICATION_ID else FIRST_NOTIFICATION_ID
        startForeground(notificationId, notification(graph.reminders.reminder.value), ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
    }

    private fun notification(reminder: ReminderView): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, RingingActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val snooze = PendingIntent.getBroadcast(this, 0, Intent(this, SnoozeReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        val minutes = reminder.snoozeStep.toMinutes().toInt()
        val snoozeText = resources.getQuantityString(R.plurals.snooze, minutes, minutes)
        return Notification.Builder(this, REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_pill)
            .setContentTitle(getString(R.string.reminder_due))
            .setContentText(
                reminder.meds?.joinToString { it.name } ?: resources.getQuantityString(R.plurals.meds_due, reminder.doses.size, reminder.doses.size),
            )
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            // Without this Android holds the notification, and so the ringing screen, back for 10 seconds.
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_pill), snoozeText, snooze).build())
            .build()
    }

    private fun startSound() {
        // The chosen sound may be missing, set to none or, before the phone is first unlocked, unreadable.
        val chosen = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
        player = chosen?.let(::play) ?: play("android.resource://$packageName/${R.raw.alarm}".toUri())
        vibrator.vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, VIBRATE_MS, VIBRATE_MS), 0),
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
        )
    }

    private fun play(sound: Uri): MediaPlayer? {
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(ALARM_AUDIO)
            player.setDataSource(this, sound)
            player.isLooping = true
            player.prepare()
            player.start()
            player
        } catch (e: IOException) {
            player.abandon(e)
        } catch (e: SecurityException) {
            player.abandon(e)
        } catch (e: IllegalStateException) {
            player.abandon(e)
        }
    }

    private fun MediaPlayer.abandon(cause: Exception): MediaPlayer? {
        Log.w("RemindMed", "can't play the alarm sound", cause)
        release()
        return null
    }

    companion object {
        /** Whether the sound is on in this process. */
        @Volatile
        var isRunning = false
            private set

        private const val FIRST_NOTIFICATION_ID = 1
        private const val SECOND_NOTIFICATION_ID = 2
        private const val VIBRATE_MS = 800L
        private val ALARM_AUDIO = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
