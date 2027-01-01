package com.mikonoma.remindmed

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.mikonoma.remindmed.alarm.AndroidAlarmDevice
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Plan
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

const val REMINDER_CHANNEL = "reminders"

class RemindMedApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val readableBeforeUnlock by lazy { createDeviceProtectedStorageContext() }
    private val unlocked by lazy { MutableStateFlow(getSystemService(UserManager::class.java).isUserUnlocked) }
    private val unlockedMeds by lazy { MedStore(AndroidSqliteDriver(MedDatabase.Schema, this, "med.db")) }

    val engine by lazy {
        val store = AlarmStore(AndroidSqliteDriver(AlarmDatabase.Schema, readableBeforeUnlock, "alarm.db"))
        ReminderEngine(store, AndroidAlarmDevice(this), rules = { ReminderRules(alarmTiming(readableBeforeUnlock)) })
    }

    /** Null until the phone is first unlocked after a restart. */
    val meds: MedStore? get() = if (unlocked.value) unlockedMeds else null

    /** Null until the phone is first unlocked after a restart. */
    val editor: MedEditor? get() = meds?.let { MedEditor(engine, it) }

    val reminder: StateFlow<ReminderView> by lazy {
        combine(engine.state, unlocked) { state, _ -> view(state) }
            .stateIn(scope, SharingStarted.Eagerly, view(engine.state.value))
    }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(REMINDER_CHANNEL, getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH)
        // The service plays the sound itself: a notification's sound would stop when the notification is seen.
        channel.setSound(null, null)
        channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        if (!unlocked.value) {
            val onUnlocked = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    unlocked.value = true
                }
            }
            registerReceiver(onUnlocked, IntentFilter(Intent.ACTION_USER_UNLOCKED))
        }
        // However the process was started, the alarms are brought up to date first.
        engine.wake()
        reminder
    }

    /** Also keeps the names and amounts of doses that have come due, as they are now. */
    private fun view(state: AlarmState): ReminderView {
        val timing = alarmTiming(readableBeforeUnlock)
        val doses = state.doses.mapTo(mutableSetOf()) { it.id }
        val details = meds?.run {
            keepDetails(doses)
            details(LocalDateTime.now().minusDays(ReminderEngine.RECENT_DAYS))
        }
        val next = Plan(state.schedules, timing.group, ZoneId.systemDefault()).next(Instant.now(), doses).firstOrNull()
        return state.toView(details, next?.rings, timing.snoozeStep)
    }
}

val Context.app: RemindMedApp get() = applicationContext as RemindMedApp
