package com.mikonoma.remindmed

import android.content.Context
import android.os.UserManager
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.remindmed.alarm.AndroidAlarmDevice
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineSettings
import com.mikonoma.remindmed.notes.KeystoreCipher
import com.mikonoma.remindmed.notes.NoteReader
import com.mikonoma.remindmed.notes.Preferences
import com.mikonoma.remindmed.notes.SavedSetup
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Builds the parts of the app that live as long as its process. Each screen's processor is given what it needs from here. */
class AppGraph(private val context: Context, val now: () -> Instant, val zone: () -> ZoneId) {
    private val readableBeforeUnlock = context.createDeviceProtectedStorageContext()

    /** Null until the phone is first unlocked after a restart. */
    val meds = MutableStateFlow(if (context.getSystemService(UserManager::class.java).isUserUnlocked) openMeds() else null)

    val engine = ReminderEngine(
        AlarmStore(AndroidSqliteDriver(AlarmDatabase.Schema, readableBeforeUnlock, "alarm.db")),
        AndroidAlarmDevice(context),
        rules = { ReminderRules(alarmTiming(readableBeforeUnlock)) },
        now = now,
        zone = zone,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val reminders by lazy { Reminders(engine, meds, { alarmTiming(readableBeforeUnlock) }, scope, now, zone) }

    private val savedSetup by lazy { SavedSetup(Preferences(context), KeystoreCipher()) }

    val engineSettings by lazy { EngineSettings(noteEngines, savedSetup, now = now) }

    val parser by lazy { NoteParser(noteHttp) }

    val notes by lazy { NoteReader(engineSettings, parser) }

    val connecting by lazy { Connecting(noteEngines, engineSettings, savedSetup, parser, now = now) }

    val phone: Phone by lazy { AndroidPhone(context) }

    val lock: PhoneLock = AndroidPhoneLock(context)

    /** The browser came back from a sign-in. It is finished here, as the activity may be recreated meanwhile. */
    fun onSignedIn(state: String?, code: String?) {
        scope.launch { connecting.finish(state, code) }
    }

    fun onUnlocked() {
        if (meds.value == null) meds.value = openMeds()
    }

    private fun openMeds() = MedStore(AndroidSqliteDriver(MedDatabase.Schema, context, "med.db"))
}
