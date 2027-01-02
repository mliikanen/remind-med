package com.mikonoma.remindmed.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mikonoma.remindmed.MedEditor
import com.mikonoma.remindmed.alarm.AlarmDevice
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.store.AlarmStore
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.Membership
import com.mikonoma.remindmed.store.SyncStore
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import com.mikonoma.remindmed.sync.CloudException.Problem.UNREACHABLE
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private val DAY = LocalDate.of(2027, 1, 11)
private val IRON = MedId("iron")
private val ZINC = MedId("zinc")

/** Two phones with the same account, each with its own stores, connection and time zone. */
class SyncTest {
    private var now: Instant = at("06:00")
    private val accounts = FakeAccounts()
    private val a = Phone()
    private val b = Phone()

    private fun at(time: String, day: LocalDate = DAY): Instant = day.atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC)

    private fun dose(med: MedId, time: String, day: LocalDate = DAY) = DoseId(med, day.atTime(LocalTime.parse(time)))

    private inner class Phone(private val zone: ZoneId = ZoneOffset.UTC) {
        private val alarms = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { AlarmDatabase.Schema.create(it) }
        private val names = MedStore(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { MedDatabase.Schema.create(it) })
        private val device = object : AlarmDevice {
            override val isRunning = true
            override val isInCall = false

            override fun schedule(at: Instant?) = Unit

            override fun start() = Unit
        }
        val cloud = FakeCloud(accounts)
        val store = SyncStore(alarms)
        var engine = newEngine()
        var sync = newSync()
        val editor get() = MedEditor(engine, names)
        val phase get() = engine.state.value.phase
        val meds get() = names.meds(engine.state.value.schedules).associate { it.id to it.name }

        private fun newEngine() = ReminderEngine(AlarmStore(alarms), device, { ReminderRules() }, { now }, { zone })

        private fun newSync() = Sync(cloud, store, engine, names, { now }) { editor.it() }

        /** The process ends, and starts again with what was saved. */
        fun restart() {
            engine = newEngine()
            sync = newSync()
        }

        fun signIn() = store.join(Membership("anna", now.local(zone)))

        fun sync() = runBlocking { sync.run() }

        fun save(med: MedId, vararg times: String, name: String = med.value, wait: Duration? = null) {
            val parsed = times.map(LocalTime::parse)
            editor.save(
                Med(
                    med,
                    name,
                    parsed.associateWith {
                        "1 tablet"
                    },
                    note = "With food",
                ),
                Schedule(med, parsed.map { DoseTime("${med.value} $it", it) }, DAY, waitAfter = wait),
            )
        }

        fun status(dose: DoseId) = engine.state.value.doses.find { it.id == dose }?.status

        fun details(dose: DoseId) = names.detailsOf(engine.state.value)[dose]

        fun times(med: MedId) = engine.state.value.schedules.find { it.med == med }?.times?.map { it.time.toString() }

        fun goOffline() {
            cloud.problem = UNREACHABLE
        }

        fun goOnline() {
            cloud.problem = null
        }
    }

    private fun moveTo(time: String, day: LocalDate = DAY) {
        now = at(time, day)
        listOf(a, b).forEach { it.engine.wake(fromAlarm = true) }
    }

    private fun syncAll() = repeat(2) { listOf(a, b).forEach { it.sync() } }

    /** Both have iron at 08:00, and are signed in. */
    private fun bothHaveIron() {
        a.save(IRON, "08:00")
        listOf(a, b).forEach { it.signIn() }
        syncAll()
    }

    @Test
    fun `a med gets to the other phone with all it has`() {
        bothHaveIron()
        assertEquals(a.engine.state.value.schedules, b.engine.state.value.schedules)
        assertEquals(mapOf(IRON to "iron"), b.meds)
        assertFalse(a.store.hasUnsent || b.store.hasUnsent)
    }

    @Test
    fun `nothing is listed or sent without an account`() {
        a.save(IRON, "08:00")
        moveTo("08:00")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        a.sync()
        assertFalse(a.store.hasUnsent)
        b.signIn()
        b.sync()
        assertEquals(emptyMap(), b.meds)
    }

    @Test
    fun `nothing is sent or taken in while the user chooses`() {
        bothHaveIron()
        b.store.membership = checkNotNull(b.store.membership).copy(isChoosing = true)
        a.save(ZINC, "20:00")
        b.save(IRON, "09:00")
        syncAll()
        assertEquals(setOf(IRON), b.meds.keys)
        assertEquals(listOf("08:00"), a.times(IRON))
    }

    @Test
    fun `an answer ends the alarm on the other phone`() {
        bothHaveIron()
        moveTo("08:00")
        assertIs<Phase.Ringing>(b.phase)
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        syncAll()
        assertEquals(Phase.Idle, b.phase)
        assertEquals(DoseStatus.TAKEN, b.status(dose(IRON, "08:00")))
    }

    @Test
    fun `an answer before the other phone rings keeps it quiet`() {
        bothHaveIron()
        // The first phone is two hours ahead.
        val ahead = Phone(ZoneOffset.ofHours(2)).apply { signIn() }
        ahead.sync()
        now = at("07:00")
        ahead.save(ZINC, "09:30")
        now = at("07:30")
        ahead.engine.wake(fromAlarm = true)
        ahead.engine.answer(setOf(dose(ZINC, "09:30")), Answer.TAKEN)
        ahead.sync()
        b.sync()
        moveTo("09:31")
        assertEquals(DoseStatus.TAKEN, b.status(dose(ZINC, "09:30")))
        assertEquals(setOf(IRON), b.engine.state.value.unanswered.map { it.id.med }.toSet())
    }

    @Test
    fun `one of two answered meds leaves the other ringing`() {
        bothHaveIron()
        a.save(ZINC, "08:10")
        syncAll()
        moveTo("08:00")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.SKIPPED)
        syncAll()
        assertIs<Phase.Ringing>(b.phase)
        assertEquals(listOf(dose(ZINC, "08:10")), b.engine.state.value.asked.map { it.id })
    }

    @Test
    fun `others wait on every phone for a med taken on its own`() {
        a.save(IRON, "08:00", wait = Duration.ofMinutes(30))
        a.save(ZINC, "08:10")
        listOf(a, b).forEach { it.signIn() }
        syncAll()
        moveTo("08:10")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        now = at("08:15")
        syncAll()
        assertEquals(Phase.Idle, b.phase)
        assertEquals(at("08:40"), b.engine.state.value.waiting.until)
        moveTo("08:40")
        assertIs<Phase.Ringing>(b.phase)
    }

    @Test
    fun `an answer that waits to be sent survives the end of the process`() {
        bothHaveIron()
        moveTo("08:00")
        a.goOffline()
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        assertFailsWith<CloudException> { a.sync() }
        a.restart()
        assertIs<Phase.Ringing>(b.phase)
        a.goOnline()
        syncAll()
        assertEquals(Phase.Idle, b.phase)
        assertFalse(a.store.hasUnsent)
    }

    @Test
    fun `the most recent answer counts, whichever arrives first`() {
        for (isOlderLate in listOf(true, false)) {
            val (first, second) = Phone() to Phone()
            val med = MedId("med $isOlderLate")
            first.save(med, "08:00")
            first.signIn()
            second.signIn()
            first.sync()
            second.sync()
            now = at("08:00")
            listOf(first, second).forEach { it.engine.wake(fromAlarm = true) }
            now = at("08:05")
            first.engine.answer(setOf(dose(med, "08:00")), Answer.SKIPPED)
            now = at("08:10")
            second.engine.answer(setOf(dose(med, "08:00")), Answer.TAKEN)
            val order = if (isOlderLate) listOf(second, first, second) else listOf(first, second, first)
            order.forEach { it.sync() }
            assertEquals(listOf(DoseStatus.TAKEN, DoseStatus.TAKEN), listOf(first, second).map { it.status(dose(med, "08:00")) }, "older late: $isOlderLate")
            now = at("06:00")
        }
    }

    @Test
    fun `the answer chosen last counts on both phones, also if one of them had to be unlocked first`() {
        bothHaveIron()
        var day = DAY
        for (elsewhere in listOf("08:01", "08:03")) {
            for (arrivesBeforeUnlocking in listOf(true, false)) {
                moveTo("08:00", day)
                val iron = setOf(dose(IRON, "08:00", day))
                now = at(elsewhere, day)
                b.engine.answer(iron, Answer.SKIPPED)
                now = at("08:04", day)
                if (arrivesBeforeUnlocking) syncAll()
                // Chosen on the locked phone at 08:02, and unlocked now.
                a.engine.answer(iron, Answer.TAKEN, at("08:02", day))
                syncAll()
                val last = if (elsewhere == "08:01") DoseStatus.TAKEN else DoseStatus.SKIPPED
                assertEquals(listOf(last, last), listOf(a, b).map { it.status(iron.single()) }, "$elsewhere, $arrivesBeforeUnlocking")
                day = day.plusDays(1)
            }
        }
    }

    @Test
    fun `answers given in the same millisecond end up the same`() {
        bothHaveIron()
        moveTo("08:00")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        b.engine.answer(setOf(dose(IRON, "08:00")), Answer.SKIPPED)
        syncAll()
        assertEquals(a.status(dose(IRON, "08:00")), b.status(dose(IRON, "08:00")))
    }

    @Test
    fun `a missed dose gives way to an answer, and never ends an alarm`() {
        bothHaveIron()
        moveTo("08:00")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        // The other phone was offline, and records it as missed when the next day's comes due.
        moveTo("08:00", DAY.plusDays(1))
        assertEquals(DoseStatus.MISSED, b.status(dose(IRON, "08:00")))
        syncAll()
        assertEquals(DoseStatus.TAKEN, b.status(dose(IRON, "08:00")))
        assertEquals(DoseStatus.TAKEN, a.status(dose(IRON, "08:00")))
        assertIs<Phase.Ringing>(a.phase)
        assertIs<Phase.Ringing>(b.phase)
    }

    @Test
    fun `the later edit counts, whichever arrives first`() {
        bothHaveIron()
        now = at("07:00")
        b.save(IRON, "09:00")
        now = at("07:10")
        a.save(IRON, "10:00", name = "Iron plus")
        a.sync()
        b.sync()
        a.sync()
        for (phone in listOf(a, b)) {
            assertEquals(listOf("10:00"), phone.times(IRON))
            assertEquals(mapOf(IRON to "Iron plus"), phone.meds)
        }
    }

    @Test
    fun `an edit counts also after one from a phone whose clock is ahead`() {
        bothHaveIron()
        now = at("07:00", DAY.plusDays(1))
        b.save(IRON, "09:00")
        b.sync()
        now = at("07:00")
        a.sync()
        a.save(IRON, "10:00")
        syncAll()
        assertEquals(listOf("10:00"), b.times(IRON))
    }

    @Test
    fun `pausing ends the other phone's alarm, and resuming brings the med back`() {
        bothHaveIron()
        moveTo("08:00")
        a.editor.pause(IRON, Schedule.UNTIL_FURTHER_NOTICE)
        syncAll()
        assertEquals(Phase.Idle, b.phase)
        moveTo("08:00", DAY.plusDays(1))
        assertEquals(Phase.Idle, b.phase)
        b.editor.resume(IRON)
        syncAll()
        moveTo("08:00", DAY.plusDays(2))
        assertIs<Phase.Ringing>(a.phase)
    }

    @Test
    fun `a deleted med goes from a phone that was offline for weeks`() {
        bothHaveIron()
        b.goOffline()
        a.editor.delete(IRON)
        a.sync()
        moveTo("08:00", DAY.plusDays(20))
        assertIs<Phase.Ringing>(b.phase)
        b.goOnline()
        syncAll()
        assertEquals(Phase.Idle, b.phase)
        assertEquals(emptyMap(), b.meds + a.meds)
    }

    @Test
    fun `an edit waits here while the account has a newer version's med, and the rest is sent`() {
        bothHaveIron()
        a.cloud.newer += IRON
        a.save(IRON, "20:00")
        a.save(ZINC, "12:00")
        a.sync()
        assertTrue(a.sync.needsUpdate)
        assertEquals(setOf(IRON), a.store.newerMeds.value)
        assertEquals(listOf(IRON), a.store.unsent().map { it.med })
        b.sync()
        assertEquals(listOf("08:00"), b.times(IRON))
        assertEquals(listOf("12:00"), b.times(ZINC))
        a.cloud.newer.clear()
        syncAll()
        assertFalse(a.sync.needsUpdate)
        assertFalse(a.store.hasUnsent)
        assertEquals(emptySet(), a.store.newerMeds.value)
        assertEquals(listOf("20:00"), b.times(IRON))
    }

    @Test
    fun `an older read that arrives after hearing of a newer version doesn't unlock the med`() {
        bothHaveIron()
        a.save(IRON, "09:00")
        a.sync()
        val edited = checkNotNull(a.engine.state.value.schedules.single().editedAt)
        b.cloud.onRead = { b.store.changeNewer(mapOf(IRON to edited.plusMillis(1))) }
        b.sync()
        assertEquals(setOf(IRON), b.store.newerMeds.value)
        b.store.changeNewer(emptyMap(), readable = mapOf(IRON to edited.plusMillis(1)))
        assertEquals(emptySet(), b.store.newerMeds.value)
    }

    @Test
    fun `a newer version's med rings as this phone knew it, and can still be answered`() {
        bothHaveIron()
        b.cloud.newer += IRON
        b.sync()
        assertEquals(setOf(IRON), b.store.newerMeds.value)
        moveTo("08:00")
        assertIs<Phase.Ringing>(b.phase)
        b.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        b.sync()
        a.sync()
        assertEquals(DoseStatus.TAKEN, a.status(dose(IRON, "08:00")))
        assertFalse(b.store.hasUnsent)
    }

    @Test
    fun `saving a form after a deletion from a phone whose clock is ahead brings the med back`() {
        bothHaveIron()
        now = at("07:30")
        a.editor.delete(IRON)
        a.sync()
        now = at("07:00")
        b.sync()
        assertEquals(emptyMap(), b.meds)
        b.save(IRON, "20:00")
        syncAll()
        assertEquals(listOf("20:00"), a.times(IRON))
        assertEquals(listOf("20:00"), b.times(IRON))
    }

    @Test
    fun `an edit after deleting brings the med back`() {
        bothHaveIron()
        now = at("07:00")
        a.editor.delete(IRON)
        now = at("07:10")
        b.save(IRON, "09:00")
        syncAll()
        assertEquals(listOf("09:00"), a.times(IRON))
    }

    @Test
    fun `a new phone rings only for what is still to come, and shows the answers`() {
        a.save(IRON, "08:00", "20:00")
        a.save(ZINC, "12:00")
        a.signIn()
        moveTo("08:00")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        moveTo("12:00")
        a.save(IRON, "08:00", "20:00", name = "Iron plus")
        a.sync()
        now = at("15:00")
        b.signIn()
        b.sync()
        b.engine.wake()
        assertEquals(Phase.Idle, b.phase)
        assertEquals(DoseStatus.TAKEN, b.status(dose(IRON, "08:00")))
        assertEquals(DoseDetails("iron", "1 tablet"), b.details(dose(IRON, "08:00")))
        moveTo("20:00")
        assertEquals(listOf(dose(IRON, "20:00")), b.engine.state.value.asked.map { it.id })
    }

    @Test
    fun `answers from long ago reach a new phone too`() {
        a.save(IRON, "08:00")
        a.signIn()
        moveTo("08:00")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        now = at("09:00", DAY.plusDays(90))
        a.engine.wake()
        a.sync()
        val new = Phone().apply { signIn() }
        new.sync()
        assertEquals(DoseStatus.TAKEN, new.store.dose(dose(IRON, "08:00"))?.status)
    }

    @Test
    fun `a ringing phone follows changes as they come`() = runTest {
        bothHaveIron()
        moveTo("08:00")
        @OptIn(ExperimentalCoroutinesApi::class)
        val following = launch(UnconfinedTestDispatcher(testScheduler)) { b.sync.follow() }
        assertIs<Phase.Ringing>(b.phase)
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        a.sync()
        testScheduler.advanceUntilIdle()
        assertEquals(Phase.Idle, b.phase)
        following.cancel()
    }

    @Test
    fun `what can't be read is asked for again, until the app is updated`() {
        bothHaveIron()
        val seen = b.store.membership?.seen
        b.cloud.hasUnreadable = true
        now = at("07:00")
        a.save(IRON, "09:00")
        syncAll()
        assertTrue(b.sync.needsUpdate)
        assertEquals(listOf("09:00"), b.times(IRON))
        assertEquals(seen, b.store.membership?.seen)
        b.cloud.hasUnreadable = false
        b.sync()
        assertFalse(b.sync.needsUpdate)
        assertEquals(a.store.membership?.seen, b.store.membership?.seen)
    }

    @Test
    fun `following doesn't remember how far it is, as something older may still come`() = runTest {
        bothHaveIron()
        val seen = b.store.membership?.seen

        @OptIn(ExperimentalCoroutinesApi::class)
        val following = launch(UnconfinedTestDispatcher(testScheduler)) { b.sync.follow() }
        now = at("07:00")
        a.save(IRON, "09:00")
        a.sync()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("09:00"), b.times(IRON))
        assertEquals(seen, b.store.membership?.seen)
        following.cancel()
    }

    @Test
    fun `a pause or deletion that arrives before the answer never replaces it`() {
        for (isDeleted in listOf(true, false)) {
            val (first, second) = Phone() to Phone()
            val med = MedId("med $isDeleted")
            now = at("06:00")
            first.save(med, "08:00")
            first.signIn()
            first.sync()
            second.signIn()
            second.sync()
            now = at("08:00")
            listOf(first, second).forEach { it.engine.wake(fromAlarm = true) }
            now = at("08:05")
            first.engine.answer(setOf(dose(med, "08:00")), Answer.TAKEN)
            now = at("08:06")
            if (isDeleted) first.editor.delete(med) else first.editor.pause(med, Schedule.UNTIL_FURTHER_NOTICE)
            val schedule = first.engine.state.value.schedules.find { it.med == med }
            val content = schedule?.let { SharedMed.Content(Med(med, "x", emptyMap(), it.revision), it) }
            now = at("08:07")
            second.editor.takeIn(Changes(listOf(SharedMed(med, at("08:06"), content))), DAY.atTime(6, 0))
            assertEquals(Phase.Idle, second.phase)
            repeat(2) {
                second.sync()
                first.sync()
            }
            assertEquals(listOf(DoseStatus.TAKEN, DoseStatus.TAKEN), listOf(first, second).map { it.status(dose(med, "08:00")) }, "deleted: $isDeleted")
        }
    }

    @Test
    fun `reading the account's older version doesn't undo a deletion that isn't sent yet`() {
        bothHaveIron()
        now = at("07:00")
        a.editor.delete(IRON)
        a.store.membership = checkNotNull(a.store.membership).copy(seen = Seen())
        syncAll()
        assertEquals(emptyMap(), a.meds + b.meds)
    }

    @Test
    fun `an older version that arrives late doesn't bring a deleted med back`() {
        bothHaveIron()
        val older = accounts.meds.toMap()
        now = at("07:00")
        a.editor.delete(IRON)
        syncAll()
        accounts.meds.putAll(older)
        for (phone in listOf(a, b)) {
            phone.store.membership = checkNotNull(phone.store.membership).copy(seen = Seen())
            phone.restart()
            phone.sync()
            assertEquals(emptyMap(), phone.meds)
        }
    }

    @Test
    fun `an answer brings the wait that the med had on the phone where it was given`() {
        bothHaveIron()
        a.save(ZINC, "08:10")
        syncAll()
        moveTo("08:00")
        a.save(IRON, "08:00", wait = Duration.ofMinutes(30))
        now = at("08:05")
        val taken = b.engine.state.value.doses.single {
            it.id.med == IRON
        }.copy(status = DoseStatus.TAKEN, answeredAt = now, waitAfter = Duration.ofMinutes(30))
        b.editor.takeIn(Changes(doses = listOf(SharedDose(taken, DoseDetails("iron", "1 tablet")))), DAY.atTime(6, 0))
        moveTo("08:10")
        assertEquals(Phase.Idle, b.phase)
        assertEquals(at("08:35"), b.engine.state.value.waiting.until)
    }

    @Test
    fun `moving the clock back doesn't make an answer older`() {
        a.save(IRON, "08:00", wait = Duration.ofMinutes(30))
        listOf(a, b).forEach { it.signIn() }
        syncAll()
        moveTo("08:00")
        now = at("08:04")
        b.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        now = at("08:05")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.SKIPPED)
        moveTo("08:03")
        a.restart()
        b.sync()
        syncAll()
        assertEquals(listOf(DoseStatus.SKIPPED, DoseStatus.SKIPPED), listOf(a, b).map { it.status(dose(IRON, "08:00")) })
    }

    @Test
    fun `getting the same answer again doesn't lengthen a wait after the clock moved back`() {
        a.save(IRON, "08:00", wait = Duration.ofMinutes(30))
        a.save(ZINC, "08:10")
        a.signIn()
        moveTo("08:00")
        now = at("09:00")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        a.sync()
        moveTo("08:20")
        assertEquals(at("08:50"), a.engine.state.value.waiting.until)
        moveTo("08:51")
        assertIs<Phase.Ringing>(a.phase)
        a.store.membership = checkNotNull(a.store.membership).copy(seen = Seen())
        a.sync()
        assertIs<Phase.Ringing>(a.phase)
    }

    @Test
    fun `the phone is up to date only after everything was read and sent`() {
        bothHaveIron()
        now = at("07:00")
        a.save(ZINC, "20:00")
        a.cloud.onSend = { throw CloudException(UNREACHABLE) }
        assertFailsWith<CloudException> { a.sync() }
        assertEquals(at("06:00"), a.store.membership?.upToDateAt)
        a.cloud.onSend = {}
        a.cloud.hasUnreadable = true
        a.sync()
        assertEquals(at("06:00"), a.store.membership?.upToDateAt)
        a.cloud.hasUnreadable = false
        a.sync()
        assertEquals(at("07:00"), a.store.membership?.upToDateAt)
    }

    @Test
    fun `the name and amount are those of the answer that counts`() {
        bothHaveIron()
        moveTo("08:00")
        now = at("08:05")
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.SKIPPED)
        now = at("08:10")
        b.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        val older = a.engine.state.value.doses.single()
        b.editor.takeIn(Changes(doses = listOf(SharedDose(older, DoseDetails("Other", "9 tablets")))), DAY.atTime(6, 0))
        assertEquals(DoseDetails("iron", "1 tablet"), b.details(dose(IRON, "08:00")))
    }

    @Test
    fun `times that differ by less than a millisecond are the same everywhere`() {
        bothHaveIron()
        moveTo("08:00")
        now = at("08:05").plusNanos(100_000)
        a.engine.answer(setOf(dose(IRON, "08:00")), Answer.TAKEN)
        a.save(ZINC, "20:00")
        a.sync()
        now = at("08:05").plusNanos(900_000)
        b.engine.answer(setOf(dose(IRON, "08:00")), Answer.SKIPPED)
        b.save(ZINC, "21:00")
        syncAll()
        assertEquals(listOf(DoseStatus.TAKEN, DoseStatus.TAKEN), listOf(a, b).map { it.status(dose(IRON, "08:00")) })
        assertEquals(listOf(listOf("20:00"), listOf("20:00")), listOf(a, b).map { it.times(ZINC) })
    }

    @Test
    fun `a ringing phone hears an answer while it is sending, and after it was offline`() = runTest {
        for (isOffline in listOf(true, false)) {
            val (first, second) = Phone() to Phone()
            val med = MedId("med $isOffline")
            now = at("06:00")
            first.save(med, "08:00")
            first.signIn()
            first.sync()
            second.signIn()
            second.sync()
            second.save(MedId("more $isOffline"), "20:00")
            now = at("08:00")
            listOf(first, second).forEach { it.engine.wake(fromAlarm = true) }
            if (isOffline) second.goOffline() else second.cloud.onSend = { awaitCancellation() }
            @OptIn(ExperimentalCoroutinesApi::class)
            val following = launch(UnconfinedTestDispatcher(testScheduler)) { second.sync.follow() }
            assertIs<Phase.Ringing>(second.phase)
            first.engine.answer(setOf(dose(med, "08:00")), Answer.TAKEN)
            first.sync()
            second.goOnline()
            testScheduler.advanceUntilIdle()
            assertEquals(Phase.Idle, second.phase, "offline: $isOffline")
            following.cancel()
        }
    }

    @Test
    fun `signing out while sending never looks like deleted meds`() = runTest {
        a.save(IRON, "08:00")
        a.save(ZINC, "20:00")
        a.signIn()
        val slow = CompletableDeferred<Unit>()
        a.cloud.onSend = { slow.await() }
        @OptIn(ExperimentalCoroutinesApi::class)
        val sending = launch(UnconfinedTestDispatcher(testScheduler)) { a.sync.run() }
        a.sync.clearPhone(leaves = true, losesChanges = true)
        a.signIn()
        slow.complete(Unit)
        sending.join()
        assertTrue(accounts.meds.values.all { it.value.content != null })
    }

    @Test
    fun `a change made while an older one is sent is sent too`() {
        bothHaveIron()
        a.save(IRON, "09:00")
        val older = a.store.unsent().single()
        now = at("06:01")
        a.save(IRON, "10:00")
        a.store.remove(older)
        assertTrue(a.store.hasUnsent)
        syncAll()
        assertEquals(listOf("10:00"), b.times(IRON))
    }

    @Test
    fun `signing out forgets what was to be sent`() {
        bothHaveIron()
        a.save(ZINC, "20:00")
        a.store.membership = null
        assertFalse(a.store.hasUnsent)
        syncAll()
        assertEquals(setOf(IRON), b.meds.keys)
    }
}

/** As the app asks for everything in the state. */
private fun MedStore.detailsOf(state: AlarmState) = detailsOf(state.doses.map { it.id }, state.schedules)
