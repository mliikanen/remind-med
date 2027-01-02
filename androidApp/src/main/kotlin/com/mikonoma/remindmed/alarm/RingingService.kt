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
import android.media.AudioManager
import android.os.IBinder
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.REMINDER_CHANNEL
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.graph
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.isRingingOrHeld
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Owns the sound and vibration of a ringing reminder, and the notification that opens [RingingActivity]. During a call it stays quiet and
 * listens for the end of the call.
 */
class RingingService : Service() {
    private val scope = MainScope()
    private val sound by lazy { AlarmSound(this) }
    private var isStarted = false

    /** Whether the ringing screen has to open once the call ends. */
    private var mustOpenLater = false
    private var callCheck: Job? = null
    private var notificationId = FIRST_NOTIFICATION_ID

    // The ringing screen keeps the display on, so if it was in front, the power button was pressed. That snoozes.
    // Otherwise the display timed out in another app, and the ringing screen takes over (design decision 5).
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (graph.engine.state.value.phase !is Phase.Ringing) return
            if (RingingActivity.isInFront) graph.engine.snooze() else openRingingScreen()
        }
    }

    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val callListener = AudioManager.OnModeChangedListener(::onAudioMode)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        audio.addOnModeChangedListener(mainExecutor, callListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        openRingingScreen()
        if (!isStarted) {
            isStarted = true
            // Only after startForeground, which Android requires even if the reminder has ended by now.
            scope.launch { graph.engine.state.map { it.phase }.distinctUntilChanged().collect(::follow) }
            scope.launch {
                graph.reminders.reminder.collect {
                    if (phase.isRingingOrHeld) getSystemService(NotificationManager::class.java).notify(notificationId, notification(it))
                }
            }
            // A call may have begun or ended since the engine looked.
            if (isCall(audio.mode) != (phase == Phase.Held)) onAudioMode(audio.mode)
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
        audio.removeOnModeChangedListener(callListener)
        sound.stop()
        super.onDestroy()
    }

    private val phase get() = graph.engine.state.value.phase

    private fun follow(phase: Phase) = when (phase) {
        is Phase.Ringing -> {
            if (mustOpenLater) openRingingScreen()
            sound.start()
        }

        Phase.Held -> {
            sound.stop()
            // The screen opens anew after the call, also if it was open before.
            mustOpenLater = true
        }

        Phase.Idle, is Phase.Paused, is Phase.Snoozed -> stopSelf()
    }

    /** A call silences the alarm at once. Its end is believed only after a moment, as another call may follow, or the phone be at the ear. */
    private fun onAudioMode(mode: Int) {
        callCheck?.cancel()
        callCheck = scope.launch {
            if (!isCall(mode)) delay(AFTER_CALL_MS)
            graph.engine.wake()
        }
    }

    /**
     * Android opens a full-screen intent only for a new notification, so each call posts under the other of two IDs. While the reminder
     * waits for a call, the notification doesn't open the screen.
     */
    private fun openRingingScreen() {
        mustOpenLater = phase == Phase.Held
        notificationId = if (notificationId == FIRST_NOTIFICATION_ID) SECOND_NOTIFICATION_ID else FIRST_NOTIFICATION_ID
        startForeground(notificationId, notification(graph.reminders.reminder.value), ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
    }

    private fun notification(reminder: ReminderView): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, RingingActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val snooze = PendingIntent.getBroadcast(this, 0, Intent(this, SnoozeReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        val minutes = reminder.snoozeStep.toMinutes().toInt()
        val snoozeText = resources.getQuantityString(R.plurals.snooze, minutes, minutes)
        val isHeld = phase == Phase.Held
        return Notification.Builder(this, REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_pill)
            .setContentTitle(getString(R.string.reminder_due))
            .setContentText(
                reminder.meds?.joinToString { it.name } ?: resources.getQuantityString(R.plurals.meds_due, reminder.doses.size, reminder.doses.size),
            )
            .setSubText(if (isHeld) getString(R.string.waits_for_call) else null)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            // Without this Android holds the notification, and so the ringing screen, back for 10 seconds.
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .setFullScreenIntent(if (isHeld) null else open, true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_pill), snoozeText, snooze).build())
            .build()
    }

    companion object {
        /** Whether it rings in this process, or waits for a call to end. */
        @Volatile
        var isRunning = false
            private set

        private const val FIRST_NOTIFICATION_ID = 1
        private const val SECOND_NOTIFICATION_ID = 2
        private const val AFTER_CALL_MS = 3_000L
    }
}
