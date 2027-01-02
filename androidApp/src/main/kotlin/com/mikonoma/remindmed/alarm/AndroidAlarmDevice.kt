package com.mikonoma.remindmed.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import com.mikonoma.remindmed.MainActivity
import java.time.Instant

/** Phone calls, and those of apps that tell Android. The last two are calls whose sound is on another device. */
fun isCall(audioMode: Int): Boolean = when (audioMode) {
    AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION, AudioManager.MODE_CALL_REDIRECT, AudioManager.MODE_COMMUNICATION_REDIRECT -> true
    else -> false
}

class AndroidAlarmDevice(private val context: Context) : AlarmDevice {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    private val audio = context.getSystemService(AudioManager::class.java)

    override val isRunning get() = RingingService.isRunning

    override val isInCall get() = isCall(audio.mode)

    @SuppressLint("MissingPermission") // USE_EXACT_ALARM, in the manifest, covers setAlarmClock; lint only knows SCHEDULE_EXACT_ALARM.
    override fun schedule(at: Instant?) {
        val wakeUp = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (at == null) {
            alarms.cancel(wakeUp)
        } else {
            val showApp = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at.toEpochMilli(), showApp), wakeUp)
        }
    }

    override fun start() {
        context.startForegroundService(Intent(context, RingingService::class.java))
    }
}
