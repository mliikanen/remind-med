package com.mikonoma.remindmed.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.mikonoma.remindmed.MainActivity
import java.time.Instant

class AndroidAlarmDevice(private val context: Context) : AlarmDevice {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    override val isRinging get() = RingingService.isRunning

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

    override fun startRinging() {
        context.startForegroundService(Intent(context, RingingService::class.java))
    }
}
