package com.mikonoma.remindmed

import android.content.Context
import android.os.UserManager
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.engines.GoogleGemini
import com.mikonoma.remindmed.alarm.AndroidAlarmDevice
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.labels.LabelReader
import com.mikonoma.remindmed.labels.MedRegister
import com.mikonoma.remindmed.labels.TextRecognizer
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineSettings
import com.mikonoma.remindmed.notes.KeystoreCipher
import com.mikonoma.remindmed.notes.NoteReader
import com.mikonoma.remindmed.notes.PhoneReading
import com.mikonoma.remindmed.notes.Preferences
import com.mikonoma.remindmed.notes.SavedSetup
import com.mikonoma.remindmed.notes.onlineModel
import com.mikonoma.remindmed.notes.phoneModel
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.HistoryStore
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.SyncStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import com.mikonoma.remindmed.sync.AccountPhotos
import com.mikonoma.remindmed.sync.AccountStatus
import com.mikonoma.remindmed.sync.Accounts
import com.mikonoma.remindmed.sync.Sync
import com.mikonoma.remindmed.sync.WorkManagerJobs
import com.mikonoma.remindmed.sync.account
import com.mikonoma.remindmed.sync.cloud
import com.mikonoma.remindmed.sync.fetchPhoto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId

/** Builds the parts of the app that live as long as its process. Each screen's processor is given what it needs from here. */
class AppGraph(private val context: Context, private val recognizer: () -> TextRecognizer, val now: () -> Instant, val zone: () -> ZoneId) {
    private val readableBeforeUnlock = context.createDeviceProtectedStorageContext()

    /** Null until the phone is first unlocked after a restart. */
    val meds = MutableStateFlow(if (context.getSystemService(UserManager::class.java).isUserUnlocked) openMeds() else null)

    private val alarms = AndroidSqliteDriver(AlarmDatabase.Schema, readableBeforeUnlock, "alarm.db")

    val engine = ReminderEngine(
        AlarmStore(alarms),
        AndroidAlarmDevice(context),
        rules = { ReminderRules(alarmTiming(readableBeforeUnlock)) },
        now = now,
        zone = zone,
    )

    private val syncStore = SyncStore(alarms)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val reminders by lazy { Reminders(engine, meds, { alarmTiming(readableBeforeUnlock) }, scope, now, zone, syncStore.newerMeds) }

    val history by lazy { History(HistoryStore(alarms), engine, meds, reminders.overview) }

    private val savedSetup by lazy { SavedSetup(Preferences(context), KeystoreCipher()) }

    val onlineModel by lazy { onlineModel() }

    /** The phone's own language model. */
    val phoneModel by lazy { phoneModel() }

    val phoneReading by lazy { PhoneReading(phoneModel, scope) }

    private val engines by lazy { noteEngines + GoogleGemini(onlineModel, phoneModel) { accounts?.isSignedIn == true } }

    val engineSettings by lazy { EngineSettings(engines, savedSetup, now = now) }

    val parser by lazy { NoteParser(noteHttp) }

    val notes by lazy { NoteReader(engineSettings, parser) }

    val connecting by lazy { Connecting(engines, engineSettings, savedSetup, parser, now = now) }

    val labels by lazy { LabelReader(File(context.cacheDir, "labels"), recognizer(), MedRegister { context.assets.open("med-register.tsv") }) }

    /** Null until the phone is first unlocked: Firebase and WorkManager can't be used before that. */
    val accounts: Accounts? get() = if (meds.value == null) null else unlockedAccounts

    /** Screens that need it only open once the phone has been unlocked. */
    val accountsOnScreen: Accounts get() {
        // The screen may open before the app is told of it.
        onUnlocked()
        return unlockedAccounts
    }

    private val unlockedAccounts by lazy {
        val names = checkNotNull(meds.value)
        val cloud = cloud(context)
        val sync = Sync(cloud, syncStore, engine, names, now, reminders::editNow)
        val account = account(context)
        val status = AccountStatus(account, syncStore, engine, names, sync, AccountPhotos(File(context.cacheDir, "account"), ::fetchPhoto), zone)
        Accounts(account, cloud, syncStore, engine, sync, status, WorkManagerJobs(context), scope, now, zone)
    }

    /** Off the main thread, and only after the alarms are up to date. */
    fun startSync() {
        scope.launch { accounts?.start() }
    }

    /** Hears of changes at once while it runs, from when the phone has been unlocked. */
    suspend fun followAccount() = withContext(Dispatchers.Default) {
        meds.first { it != null }
        accounts?.sync?.follow()
    }

    val phone: Phone by lazy { AndroidPhone(context) }

    val lock: PhoneLock = AndroidPhoneLock(context)

    /** The browser came back from a sign-in. It is finished here, as the activity may be recreated meanwhile. */
    fun onSignedIn(state: String?, code: String?) {
        scope.launch { connecting.finish(state, code) }
    }

    /** The app is opened. If that [isAnew], no screen from before is waiting for a photo. */
    fun onOpened(isAnew: Boolean) {
        scope.launch { labels.discardPhotos(isWaiting = !isAnew) }
    }

    fun onUnlocked() {
        if (meds.value == null) meds.value = openMeds()
    }

    private fun openMeds() = MedStore(AndroidSqliteDriver(MedDatabase.Schema, context, "med.db"))
}
