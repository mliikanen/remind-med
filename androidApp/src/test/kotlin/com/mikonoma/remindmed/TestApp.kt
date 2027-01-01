package com.mikonoma.remindmed

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mikonoma.remindmed.alarm.AlarmDevice
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.Timing
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.fuusio.kide.presentation.PresentationProcessor
import org.fuusio.kide.presentation.SideEffect
import org.junit.rules.ExternalResource
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** The real app below the screens, with its stores in memory and a clock that only the test moves. Everything runs at once. */
@OptIn(ExperimentalCoroutinesApi::class)
class TestApp : ExternalResource() {
    private val dispatcher = UnconfinedTestDispatcher()
    private val scope = CoroutineScope(dispatcher)
    private var now: Instant = DAY.atTime(6, 0).toInstant(ZoneOffset.UTC)

    private val device = object : AlarmDevice {
        override val isRinging = true

        override fun schedule(at: Instant?) = Unit

        override fun startRinging() = Unit
    }
    val engine = ReminderEngine(
        AlarmStore(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { AlarmDatabase.Schema.create(it) }),
        device,
        rules = { ReminderRules() },
        now = { now },
        zone = { ZoneOffset.UTC },
    )
    private val unlockedMeds = MedStore(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { MedDatabase.Schema.create(it) })
    private val meds = MutableStateFlow<MedStore?>(unlockedMeds)
    val reminders by lazy { Reminders(engine, meds, { Timing() }, scope, { now }, { ZoneOffset.UTC }, dispatcher) }

    override fun before() = Dispatchers.setMain(dispatcher)

    override fun after() {
        scope.cancel()
        Dispatchers.resetMain()
    }

    fun lock() {
        meds.value = null
    }

    fun unlock() {
        meds.value = unlockedMeds
    }

    /** Moves the clock, and wakes the app as its alarm does. */
    fun moveTo(time: String, day: LocalDate = DAY) {
        val until = day.atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC)
        val length = Duration.between(now, until)
        now = until
        engine.wake(fromAlarm = true)
        dispatcher.scheduler.advanceTimeBy(length.toMillis() + 1)
    }

    /** Adds a med that is taken every day. Its ID is its name. */
    fun add(name: String, vararg times: String, wait: Duration? = null) {
        val parsed = times.map(LocalTime::parse)
        val schedule = Schedule(MedId(name), parsed.map { DoseTime("$name $it", it) }, DAY, waitAfter = wait)
        reminders.edit { save(Med(MedId(name), name, parsed.associateWith { "1 tablet" }), schedule) }
    }

    fun schedule(name: String) = engine.state.value.schedules.find { it.med.value == name }

    /** Every effect of [processor], from now on. */
    fun <E : SideEffect> effectsOf(processor: PresentationProcessor<*, *, E>): List<E> =
        mutableListOf<E>().also { effects -> scope.launch { processor.sideEffects.collect { effects += it } } }

    companion object {
        /** A Monday. */
        val DAY: LocalDate = LocalDate.of(2027, 1, 11)

        fun dose(med: String, time: String) = DoseId(MedId(med), LocalDateTime.of(DAY, LocalTime.parse(time)))
    }
}
