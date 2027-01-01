package com.mikonoma.remindmed

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.mikonoma.remindmed.reminder.Timing
import java.time.Duration
import java.time.LocalDateTime

private const val PREFERENCES = "test-controls"
private val LENGTHS = listOf("ringSeconds", "pauseSeconds", "snoozeSeconds", "lateSeconds")

/**
 * Reads Maestro's `launchApp` arguments.
 *
 * - `ringSeconds`, `pauseSeconds`, `snoozeSeconds`, `lateSeconds`: shorten the alarm's lengths. Kept, so that they survive a restart.
 * - `reminders`: plans reminders in seconds from now, which may be in the past: `"-600: Iron; 8: Vitamin D, Magnesium"`.
 */
fun applyTestControls(app: RemindMedApp, intent: Intent) {
    val preferences = app.createDeviceProtectedStorageContext().getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    preferences.edit(commit = true) {
        LENGTHS.filter(intent::hasExtra).forEach { putInt(it, intent.getIntExtra(it, 0)) }
    }
    val now = LocalDateTime.now()
    intent.getStringExtra("reminders")?.split(";")?.forEach { reminder ->
        val (seconds, names) = reminder.split(":")
        planReminder(app.engine, checkNotNull(app.meds), names.split(",").map(String::trim), now.plusSeconds(seconds.trim().toLong()))
    }
}

/** [context] must be readable before the phone is first unlocked. */
fun alarmTiming(context: Context): Timing {
    val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    fun length(name: String, real: Duration) = preferences.getInt(name, 0).takeIf { it > 0 }?.let { Duration.ofSeconds(it.toLong()) } ?: real
    val real = Timing()
    return real.copy(
        ring = length("ringSeconds", real.ring),
        pause = length("pauseSeconds", real.pause),
        snoozeStep = length("snoozeSeconds", real.snoozeStep),
        late = length("lateSeconds", real.late),
    )
}
