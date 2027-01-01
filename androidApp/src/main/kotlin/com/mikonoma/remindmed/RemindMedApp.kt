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
import com.mikonoma.remindmed.meds.Overview
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

const val REMINDER_CHANNEL = "reminders"

class RemindMedApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val readableBeforeUnlock by lazy { createDeviceProtectedStorageContext() }
    private val unlocked by lazy { MutableStateFlow(getSystemService(UserManager::class.java).isUserUnlocked) }
    private val edits = Dispatchers.Default.limitedParallelism(1)
    private val edited = MutableStateFlow(0)
    private val unlockedMeds by lazy { MedStore(AndroidSqliteDriver(MedDatabase.Schema, this, "med.db")) }

    val engine by lazy {
        val store = AlarmStore(AndroidSqliteDriver(AlarmDatabase.Schema, readableBeforeUnlock, "alarm.db"))
        ReminderEngine(store, AndroidAlarmDevice(this), rules = { ReminderRules(alarmTiming(readableBeforeUnlock)) })
    }

    /** Null until the phone is first unlocked after a restart. */
    val meds: MedStore? get() = if (unlocked.value) unlockedMeds else null

    val reminder: StateFlow<ReminderView> by lazy {
        combine(engine.state, unlocked) { state, _ -> view(state) }
            .stateIn(scope, SharingStarted.Eagerly, view(engine.state.value))
    }

    /** What the day and the meds look like now, kept up to date while it is shown. Null until it is known. */
    val overview: StateFlow<Overview?> by lazy {
        combine(engine.state, unlocked, edited, minutes()) { state, _, _, _ -> overview(state) }
            .stateIn(scope, SharingStarted.WhileSubscribed(), null)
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
                    edit { cleanUp() }
                }
            }
            registerReceiver(onUnlocked, IntentFilter(Intent.ACTION_USER_UNLOCKED))
        }
        // However the process was started, the alarms are brought up to date first.
        engine.wake()
        reminder
        edit { cleanUp() }
    }

    /** Changes meds, one change at a time, even if the screen that asked for it is left. */
    fun edit(change: MedEditor.() -> Unit) {
        scope.launch(edits) {
            MedEditor(engine, meds ?: return@launch).change()
            edited.update { it + 1 }
        }
    }

    private fun view(state: AlarmState) = state.toView(meds?.detailsOf(state), alarmTiming(readableBeforeUnlock).snoozeStep)

    private fun overview(state: AlarmState): Overview? = meds?.let { store ->
        val details = store.detailsOf(state)
        Overview(state, store.meds(), details, alarmTiming(readableBeforeUnlock).group, Instant.now(), ZoneId.systemDefault())
    }

    /** Also keeps the names and amounts of doses that have come due, as they are now. */
    private fun MedStore.detailsOf(state: AlarmState): Map<DoseId, DoseDetails> {
        keepDetails(state.doses.map { it.id })
        return details(LocalDateTime.now().minusDays(ReminderEngine.RECENT_DAYS))
    }
}

/** Now, and at the start of each minute. */
private fun minutes() = flow {
    while (true) {
        emit(Unit)
        delay(MINUTE - System.currentTimeMillis() % MINUTE)
    }
}

private const val MINUTE = 60_000L

val Context.app: RemindMedApp get() = applicationContext as RemindMedApp
