package com.mikonoma.remindmed

import android.content.Context
import android.os.UserManager
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.mikonoma.remindmed.alarm.AndroidAlarmDevice
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/** Builds the parts of the app that live as long as its process. Each screen's processor is given what it needs from here. */
class AppGraph(private val context: Context) {
    private val readableBeforeUnlock = context.createDeviceProtectedStorageContext()

    /** Null until the phone is first unlocked after a restart. */
    val meds = MutableStateFlow(if (context.getSystemService(UserManager::class.java).isUserUnlocked) openMeds() else null)

    val engine = ReminderEngine(
        AlarmStore(AndroidSqliteDriver(AlarmDatabase.Schema, readableBeforeUnlock, "alarm.db")),
        AndroidAlarmDevice(context),
        rules = { ReminderRules(alarmTiming(readableBeforeUnlock)) },
    )

    val reminders by lazy { Reminders(engine, meds, { alarmTiming(readableBeforeUnlock) }, CoroutineScope(SupervisorJob() + Dispatchers.Default)) }

    val phone: Phone by lazy { AndroidPhone(context) }

    fun onUnlocked() {
        if (meds.value == null) meds.value = openMeds()
    }

    private fun openMeds() = MedStore(AndroidSqliteDriver(MedDatabase.Schema, context, "med.db"))
}
