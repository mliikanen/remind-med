package com.mikonoma.remindmed

import android.app.Activity
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Catalogue
import com.mikonoma.noteparser.Connection
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.HttpEngine
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.Verdict
import com.mikonoma.noteparser.engines.GoogleGemini
import com.mikonoma.noteparser.engines.PhoneModel
import com.mikonoma.noteparser.engines.PhoneModelStatus
import com.mikonoma.remindmed.alarm.AlarmDevice
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.labels.LabelReader
import com.mikonoma.remindmed.labels.MedRegister
import com.mikonoma.remindmed.labels.TextLine
import com.mikonoma.remindmed.notes.ChosenModel
import com.mikonoma.remindmed.notes.Connecting
import com.mikonoma.remindmed.notes.EngineSettings
import com.mikonoma.remindmed.notes.KeyCipher
import com.mikonoma.remindmed.notes.NoteReader
import com.mikonoma.remindmed.notes.PhoneReading
import com.mikonoma.remindmed.notes.PrivateValues
import com.mikonoma.remindmed.notes.SavedSetup
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.Timing
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.HistoryStore
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.SyncStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import com.mikonoma.remindmed.sync.Account
import com.mikonoma.remindmed.sync.AccountPhotos
import com.mikonoma.remindmed.sync.AccountStatus
import com.mikonoma.remindmed.sync.Accounts
import com.mikonoma.remindmed.sync.Cloud
import com.mikonoma.remindmed.sync.CloudException
import com.mikonoma.remindmed.sync.Seen
import com.mikonoma.remindmed.sync.SharedDose
import com.mikonoma.remindmed.sync.SharedMed
import com.mikonoma.remindmed.sync.SignIn
import com.mikonoma.remindmed.sync.Sync
import com.mikonoma.remindmed.sync.SyncJobs
import com.mikonoma.remindmed.sync.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.SideEffect
import org.junit.rules.ExternalResource
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.io.path.createTempDirectory

/** The real app below the screens, with its stores in memory and a clock that only the test moves. Everything runs at once. */
@OptIn(ExperimentalCoroutinesApi::class)
class TestApp(private val cloud: Cloud = NoCloud) : ExternalResource() {
    private val dispatcher = UnconfinedTestDispatcher()
    private val scope = CoroutineScope(dispatcher)
    private var now: Instant = DAY.atTime(6, 0).toInstant(ZoneOffset.UTC)

    private val alarms = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { AlarmDatabase.Schema.create(it) }

    /** Whether the user is in a call, from when the app is woken next. */
    var isInCall = false
    private val device = object : AlarmDevice {
        override val isRunning = true
        override val isInCall get() = this@TestApp.isInCall

        override fun schedule(at: Instant?) = Unit

        override fun start() = Unit
    }
    val engine = ReminderEngine(
        AlarmStore(alarms),
        device,
        rules = { ReminderRules() },
        now = { now },
        zone = { ZoneOffset.UTC },
    )
    private val unlockedMeds = MedStore(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { MedDatabase.Schema.create(it) })
    private val meds = MutableStateFlow<MedStore?>(unlockedMeds)
    val reminders by lazy { Reminders(engine, meds, { Timing() }, scope, { now }, { ZoneOffset.UTC }, syncStore.newerMeds, dispatcher) }

    val history by lazy { History(HistoryStore(alarms), engine, meds, reminders.overview, dispatcher) }

    val user = MutableStateFlow<User?>(null)
    val syncStore = SyncStore(alarms)

    /** Runs right before the sync changes meds, such as something that the user does at that moment. */
    var beforeEdit: () -> Unit = {}

    /** What the app asked WorkManager for. */
    val jobs = mutableListOf<String>()

    /** What the server of the accounts' pictures answers. */
    var onAccountPhoto: (String) -> ByteArray = { throw IOException("No picture in this test") }
    val accountPhotos: File = createTempDirectory("photos").toFile().apply { deleteOnExit() }
    var accounts = newAccounts()

    private fun newAccounts(): Accounts {
        val account = object : Account {
            override val user = this@TestApp.user

            override suspend fun signIn(activity: Activity) = SignIn.Failed

            override suspend fun signOut() {
                user.value = null
            }
        }
        val asked = object : SyncJobs {
            override fun soon() {
                jobs += "soon"
            }

            override fun regularly() {
                jobs += "regularly"
            }

            override fun stop() {
                jobs += "stop"
            }
        }
        val sync = Sync(cloud, syncStore, engine, unlockedMeds, { now }) {
            beforeEdit()
            MedEditor(engine, unlockedMeds).it()
        }
        val status = AccountStatus(account, syncStore, engine, unlockedMeds, sync, AccountPhotos(accountPhotos) { onAccountPhoto(it) }) { ZoneOffset.UTC }
        return Accounts(account, cloud, syncStore, engine, sync, status, asked, scope, { now }, { ZoneOffset.UTC })
    }

    /** The process ends, and starts again with what was saved. */
    fun restartAccounts() {
        accounts = newAccounts().apply { start() }
    }

    /** Google's sign-in, where the user [chosen] signs in. */
    fun signIn(chosen: User = ANNA) = accounts.signIn {
        user.value = chosen
        SignIn.Done(chosen)
    }

    val medNames get() = unlockedMeds.meds(engine.state.value.schedules).map { it.name }.sorted()

    /** Stands in for the engine: what it answers to a note, or how it fails. */
    var onNote: suspend (String) -> HttpResponse = { throw IOException("No answer in this test") }
    val stored = mutableMapOf<String, String>()
    private val values = object : PrivateValues {
        override fun get(name: String) = stored[name]

        override fun set(name: String, value: String?) {
            if (value == null) stored.remove(name) else stored[name] = value
        }
    }

    /** Only so that what is stored isn't the key. Anything else can't be decrypted. */
    private val cipher = object : KeyCipher {
        override fun encrypt(text: String) = "encrypted ${text.reversed()}"

        override fun decrypt(text: String) = if (text.startsWith("encrypted ")) text.removePrefix("encrypted ").reversed() else null
    }

    private val saved = SavedSetup(values, cipher)

    /** The app as it starts with these services, and with what is [stored]. */
    fun settingsWith(vararg engines: Engine) = EngineSettings(engines.toList(), saved, dispatcher) { now }

    private val service = TestEngine()
    val engineSettings = settingsWith(service)
    val parser = NoteParser { onNote(it.body.orEmpty()) }
    val notes = NoteReader(engineSettings, parser)
    val connecting = Connecting(listOf(service), engineSettings, saved, parser, dispatcher) { now }

    /** The phone's own model. It is there, and [onPhoneModel] answers. */
    val phoneModel = MutableStateFlow<PhoneModelStatus>(PhoneModelStatus.Ready)
    var onDownload: suspend () -> Unit = { error("Only the user starts it") }
    var onPhoneModel: suspend (String) -> EngineReply = { EngineReply.Failure(FailureKind.OTHER) }
    private val phone = object : PhoneModel {
        override val status = phoneModel

        override suspend fun refresh() = Unit

        override suspend fun download() = onDownload()

        override suspend fun ask(question: Question) = onPhoneModel(question.note)
    }
    val phoneReading = PhoneReading(phone, scope)
    var onOnlineModel: suspend (String) -> EngineReply = { error("Nothing may be sent") }
    val gemini = GoogleGemini({ onOnlineModel(it.note) }, phone) { accounts.isSignedIn }

    /** Where the photos of labels are, and what is read from one. */
    val photos: File = createTempDirectory("labels").toFile()
    var onPhoto: suspend (File) -> List<TextLine> = { throw IOException("No photo in this test") }
    val labels = LabelReader(photos, { onPhoto(it) }, MedRegister { REGISTER.byteInputStream() }, dispatcher)

    /** As if the user had connected the service and chosen a model. */
    fun setUpEngine() = runBlocking {
        engineSettings.connect("one", checkNotNull(ApiKey.of(KEY)))
        engineSettings.chooseModel("one", ChosenModel("tested", "Tested 1"))
    }

    /** No service to reach. */
    private object NoCloud : Cloud {
        override suspend fun changes(user: String, since: Seen) = throw CloudException(CloudException.Problem.UNREACHABLE)

        override fun follow(user: String, since: Seen) = throw CloudException(CloudException.Problem.UNREACHABLE)

        override suspend fun send(user: String, med: SharedMed) = throw CloudException(CloudException.Problem.UNREACHABLE)

        override suspend fun send(user: String, dose: SharedDose) = throw CloudException(CloudException.Problem.UNREACHABLE)
    }

    override fun before() = Dispatchers.setMain(dispatcher)

    override fun after() {
        scope.cancel()
        photos.deleteRecursively()
        Dispatchers.resetMain()
    }

    fun lock() {
        meds.value = null
    }

    fun unlock() {
        meds.value = unlockedMeds
    }

    /** Moves the clock, and wakes the app as its alarm does. */
    fun moveTo(time: String, day: LocalDate = DAY) = moveTo(day.atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC))

    fun moveTo(until: Instant) {
        val length = Duration.between(now, until)
        now = until
        engine.wake(fromAlarm = true)
        dispatcher.scheduler.advanceTimeBy(length.toMillis() + 1)
    }

    /** Adds a med that is taken every day. Its ID is its name. */
    fun add(name: String, vararg times: String, wait: Duration? = null, note: String = "") {
        val parsed = times.map(LocalTime::parse)
        val schedule = Schedule(MedId(name), parsed.map { DoseTime("$name $it", it) }, DAY, waitAfter = wait)
        reminders.edit { save(Med(MedId(name), name, parsed.associateWith { "1 tablet" }, note = note), schedule) }
    }

    fun schedule(name: String) = engine.state.value.schedules.find { it.med.value == name }

    /** Every effect of [processor], from now on. */
    fun <E : SideEffect> effectsOf(processor: PresentationProcessor<*, *, E>): List<E> =
        mutableListOf<E>().also { effects -> scope.launch { processor.sideEffects.collect { effects += it } } }

    /** Its sign-in sends the code as the body, so [onNote] answers that too, with the key. */
    class TestEngine(
        override val id: String = "one",
        override val models: List<Model> = listOf(Model("tested", "Tested 1", Verdict.TESTED), Model("candidate", "Candidate 1", Verdict.CANDIDATE)),
        override val catalogue: Catalogue? = null,
    ) : HttpEngine {
        override val name = "Service $id"
        override val connection = object : Connection.SignIn {
            override val keysPage = "https://$id.example/keys"

            override fun page(challenge: String, state: String, returnTo: String) = "https://$id.example/auth?state=$state"

            override fun exchange(code: String, verifier: String) = HttpRequest("https://$id.example/key", emptyMap(), code)

            override fun key(response: HttpResponse) = ApiKey.of(response.body).takeIf { response.status == 200 }
        }

        override fun request(question: Question, model: Model, key: ApiKey) = HttpRequest("https://$id.example", mapOf("key" to key.value), question.note)

        override fun answer(response: HttpResponse) =
            if (response.status == 200) EngineReply.Text(response.body) else EngineReply.Failure(FailureKind.entries[response.status])
    }

    companion object {
        /** Made up. The numbers differ by one digit. */
        private val REGISTER =
            """
            2027-01-11
            123456|Testamed|20 mg|testamiini
            123457|Otherol|5 mg|otheriini
            """.trimIndent().replace('|', '\t')
        val ANNA = User("anna", "anna@example.com")
        const val KEY = "sk-secret-0123456789"

        /** A Monday. */
        val DAY: LocalDate = LocalDate.of(2027, 1, 11)

        fun dose(med: String, time: String) = DoseId(MedId(med), LocalDateTime.of(DAY, LocalTime.parse(time)))
    }
}
