package com.mikonoma.remindmed

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.Timing
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.sync.OtherPhone
import com.mikonoma.remindmed.sync.scriptedAccounts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

private const val PREFERENCES = "test-controls"
private const val GROUP = "groupSeconds"
private val LENGTHS = listOf("ringSeconds", "pauseSeconds", "snoozeSeconds", "lateSeconds", "recentSeconds", "holdSeconds", GROUP)

/**
 * Reads Maestro's `launchApp` arguments.
 *
 * - `ringSeconds`, `pauseSeconds`, `snoozeSeconds`, `lateSeconds`, `recentSeconds`, `holdSeconds`, `groupSeconds`: shorten the app's lengths. Kept, so that they survive
 *   a restart.
 * - `reminders`: adds meds due once, in seconds from now, which may be in the past: `"-600: Iron; 8: Vitamin D, Magnesium"`. A med with
 *   a number, as in `"8: Thyroxine/20"`, is taken on its own, and others wait that many seconds after it. Meds due at different seconds
 *   are only grouped if `groupSeconds` is given too. A note is in brackets, without commas: `"8: Iron [With food]"`.
 * - `otherPhone`: what another phone with the scripted account does, in seconds from now: `"5: add Zinc; 30: take Iron"`.
 */
fun applyTestControls(context: Context, graph: AppGraph, intent: Intent) {
    val reminders = intent.getStringExtra("reminders")
    val preferences = context.createDeviceProtectedStorageContext().getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    preferences.edit(commit = true) {
        if (reminders != null) putInt(GROUP, 0)
        LENGTHS.filter(intent::hasExtra).forEach { putInt(it, intent.getIntExtra(it, 0)) }
    }
    intent.getStringExtra("otherPhone")?.let { script ->
        CoroutineScope(Dispatchers.Default).launch { OtherPhone(scriptedAccounts, graph.now, graph.zone).act(script) }
    }
    val now = graph.now().local(graph.zone()).truncatedTo(ChronoUnit.SECONDS)
    // In turn with the app's own changes.
    graph.reminders.edit {
        reminders?.split(";")?.forEach { reminder ->
            val (seconds, names) = reminder.split(":")
            names.split(",").forEach { graph.addMed(it.trim(), now.plusSeconds(seconds.trim().toLong())) }
        }
    }
}

private fun AppGraph.addMed(text: String, at: LocalDateTime) {
    val nameAndWait = text.substringBefore("[").trim()
    val note = text.substringAfter("[", "").substringBefore("]")
    val med = Med(MedId(UUID.randomUUID().toString()), nameAndWait.substringBefore("/"), mapOf(at.toLocalTime() to "1 tablet"), note = note)
    val wait = nameAndWait.substringAfter("/", "").toLongOrNull()?.let(Duration::ofSeconds)
    // Not through the editor, which never lets a dose in the past come due.
    val time = DoseTime(UUID.randomUUID().toString(), at.toLocalTime())
    val schedule = Schedule(med.id, listOf(time), start = at.toLocalDate(), end = at.toLocalDate(), waitAfter = wait)
    engine.edit(before = { _, _ -> checkNotNull(meds.value).add(med) }) { state, _, _ -> state.copy(schedules = state.schedules + schedule) }
}

/** [context] must be readable before the phone is first unlocked. */
fun alarmTiming(context: Context): Timing {
    val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    fun length(name: String, real: Duration) = if (preferences.contains(name)) Duration.ofSeconds(preferences.getInt(name, 0).toLong()) else real
    val real = Timing()
    return real.copy(
        ring = length("ringSeconds", real.ring),
        pause = length("pauseSeconds", real.pause),
        snoozeStep = length("snoozeSeconds", real.snoozeStep),
        late = length("lateSeconds", real.late),
        recent = length("recentSeconds", real.recent),
        longestHold = length("holdSeconds", real.longestHold),
        group = length(GROUP, real.group),
    )
}
