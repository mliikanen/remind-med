package com.mikonoma.remindmed.store

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mikonoma.remindmed.MedEditor
import com.mikonoma.remindmed.alarm.AlarmDevice
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.Days
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.ReminderRules
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.sql.DriverManager
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val DAY = LocalDate.of(2027, 1, 11)
private val EVENING = LocalTime.of(20, 0)

/** Both databases as files, so that a test can reopen them, or make them as a released version did. */
private class Databases(private val folder: File) {
    fun file(name: String) = File(folder, name)

    fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver = JdbcSqliteDriver("jdbc:sqlite:${file(name)}", Properties(), schema)

    fun <T> alarms(use: (AlarmStore) -> T): T = open("alarm.db", AlarmDatabase.Schema).use { use(AlarmStore(it)) }

    fun <T> meds(use: (MedStore) -> T): T = open("med.db", MedDatabase.Schema).use { use(MedStore(it)) }

    fun sql(name: String, vararg statements: String) = DriverManager.getConnection("jdbc:sqlite:${file(name)}").use { connection ->
        statements.forEach { connection.createStatement().execute(it) }
    }

    fun count(name: String, table: String): Int = DriverManager.getConnection("jdbc:sqlite:${file(name)}").use { connection ->
        connection.createStatement().executeQuery("SELECT count(*) FROM $table").getInt(1)
    }

    fun tables(name: String): Map<String, List<String>> = DriverManager.getConnection("jdbc:sqlite:${file(name)}").use { connection ->
        val rows = connection.createStatement().executeQuery(
            "SELECT m.name, c.name, c.type, c.\"notnull\", c.pk FROM sqlite_master m, pragma_table_info(m.name) c",
        )
        generateSequence { if (rows.next()) rows.getString(1) to (2..5).joinToString(" ") { rows.getString(it) } else null }
            .groupBy({ it.first }, { it.second })
    }
}

class StoresTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val databases by lazy { Databases(folder.root) }

    private val id = DoseId(MedId("m1"), DAY.atTime(EVENING))
    private val moment = Instant.parse("2027-01-11T18:00:00Z")
    private val schedule = Schedule(id.med, listOf(DoseTime("t1", EVENING, DAY.atTime(12, 0))), DAY)
    private val state = AlarmState(schedules = listOf(schedule), doses = listOf(Dose(id)))

    private fun AlarmStore.all() = load(LocalDateTime.MIN)

    @Test
    fun `a new store is empty`() = assertEquals(AlarmState(), databases.alarms { it.all() })

    @Test
    fun `the state survives reopening, in every phase`() {
        val phases =
            listOf(
                Phase.Idle,
                Phase.Ringing(moment),
                Phase.Paused(moment),
                Phase.Snoozed(moment, Duration.ofMinutes(30), moment.minusSeconds(1800), setOf(id, id.copy(med = MedId("a b")))),
                Phase.Held,
            )
        for (phase in phases) {
            val saved = AlarmState(
                schedules = listOf(schedule),
                doses = listOf(
                    Dose(id, rings = id.planned.minusMinutes(20)),
                    Dose(id.copy(med = MedId("m2")), DoseStatus.TAKEN, moment, waitAfter = Duration.ofMinutes(30)),
                ),
                phase = phase,
                missedReminders = 2,
                heldSince = moment.minusSeconds(60).takeIf { phase != Phase.Idle },
            )
            databases.alarms {
                it.all()
                it.save(saved)
            }
            assertEquals(saved, databases.alarms { it.all() })
        }
    }

    @Test
    fun `every kind of schedule survives reopening, and changing`() {
        val kinds = listOf(Days.Every, Days.OfWeek(setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY)), Days.Interval(14), Days.Cycle(21, 7))
        for (days in kinds) {
            val changed = schedule.copy(days = days, end = DAY.plusDays(9), pausedUntil = Schedule.UNTIL_FURTHER_NOTICE, waitAfter = Duration.ZERO)
            databases.alarms { it.save(it.all().copy(schedules = listOf(changed))) }
            assertEquals(listOf(changed), databases.alarms { it.all() }.schedules)
        }
        databases.alarms { it.save(it.all().copy(schedules = emptyList())) }
        assertEquals(AlarmState(), databases.alarms { it.all() })
    }

    @Test
    fun `old doses are left out, but kept`() {
        val old = Dose(id.copy(planned = id.planned.minusDays(100)), DoseStatus.TAKEN, moment)
        val oldUnanswered = Dose(id.copy(planned = id.planned.minusDays(99)))
        val recent = Dose(id)
        databases.alarms { it.save(AlarmState(doses = listOf(old, oldUnanswered, recent))) }
        databases.alarms {
            val state = it.load(id.planned.minusDays(33))
            assertEquals(listOf(oldUnanswered, recent), state.doses)
            it.save(state.copy(doses = state.doses.map { dose -> dose.missed() }))
        }
        assertEquals(listOf(old, oldUnanswered.missed(), recent.missed()), databases.alarms { it.all() }.doses)
        databases.alarms { it.clear() }
        assertEquals(AlarmState(), databases.alarms { it.all() })
    }

    @Test
    fun `the store readable before unlock has no med names`() {
        databases.meds {
            it.add(Med(id.med, "Ibuprofen", mapOf(EVENING to "400 mg"), note = "Ruoan kanssa"))
            it.keepDetails(state)
        }
        databases.alarms { it.save(state) }
        assertTrue("Ibuprofen" in databases.file("med.db").readText(Charsets.ISO_8859_1))
        val readable = databases.file("alarm.db").readText(Charsets.ISO_8859_1)
        assertFalse("Ibuprofen" in readable || "400 mg" in readable || "Ruoan kanssa" in readable)
    }

    @Test
    fun `a dose keeps the name and the amount of its time as they were when it came due`() {
        databases.meds {
            it.add(Med(id.med, "Ibuprofen", mapOf(LocalTime.of(8, 0) to "200 mg", EVENING to "400 mg")))
            it.keepDetails(state)
            it.add(Med(id.med, "Ibu", mapOf(EVENING to "100 mg"), revision = "2"))
            it.keepDetails(state.copy(schedules = listOf(schedule.copy(revision = "2"))))
        }
        assertEquals(mapOf(id to DoseDetails("Ibuprofen", "400 mg")), databases.meds { it.detailsOf(AlarmState(doses = listOf(Dose(id)))) })
    }
}

class ForgottenDetailsTest {
    @Test
    fun `a dose that came due too early gets new details when it is due`() {
        val meds = MedStore(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { MedDatabase.Schema.create(it) })
        val id = DoseId(MedId("m1"), DAY.atTime(EVENING))
        val old = id.copy(planned = id.planned.minusDays(99))
        val schedule = Schedule(id.med, listOf(DoseTime("t1", EVENING)), DAY)
        meds.add(Med(id.med, "Iron", mapOf(EVENING to "1 tablet")))
        meds.keepDetails(AlarmState(listOf(schedule), listOf(Dose(id), Dose(old))))
        meds.forgetEarlyDetails(AlarmState(listOf(schedule), listOf(Dose(old))), DAY.atTime(12, 0))
        meds.add(Med(id.med, "Iron", mapOf(EVENING to "2 tablets"), revision = "2"))
        val details = meds.detailsOf(AlarmState(listOf(schedule.copy(revision = "2")), listOf(Dose(id), Dose(old))))
        assertEquals(listOf("2 tablets", "1 tablet"), listOf(id, old).map { details[it]?.amount })
    }
}

class ReadDetailsTest {
    private val meds = MedStore(JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { MedDatabase.Schema.create(it) })
    private val id = DoseId(MedId("m1"), DAY.atTime(EVENING))
    private val schedule = Schedule(id.med, listOf(DoseTime("t1", EVENING)), DAY)

    @Test
    fun `reading an out of date state doesn't bring back its details`() {
        meds.add(Med(id.med, "Iron", mapOf(EVENING to "1 tablet")))
        val outOfDate = AlarmState(listOf(schedule), listOf(Dose(id)))
        assertEquals(DoseDetails("Iron", "1 tablet"), meds.detailsOf(outOfDate)[id])
        meds.forgetEarlyDetails(AlarmState(listOf(schedule)), DAY.atTime(12, 0))
        meds.add(Med(id.med, "Iron", mapOf(EVENING to "2 tablets"), revision = "2"))
        // A screen still reads the state from before the edit.
        meds.detailsOf(outOfDate)
        val edited = listOf(schedule.copy(revision = "2"))
        meds.deleteOthers(edited)
        assertEquals(DoseDetails("Iron", "2 tablets"), meds.detailsOf(AlarmState(edited, listOf(Dose(id))))[id])
    }
}

class MigrationTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val databases by lazy { Databases(folder.root) }

    private fun released(name: String) = checkNotNull(javaClass.getResource("/released-v2/$name.sql")).readText().split(";").filter { it.isNotBlank() }

    @Test
    fun `the released version's data is kept, without the sample meds`() {
        databases.sql(
            "alarm.db",
            *released("alarm").toTypedArray(),
            "INSERT INTO plannedDose VALUES ('m1', '2027-01-12T20:00')",
            "INSERT INTO dose VALUES ('m1', '2027-01-11T20:00', 'TAKEN', 1799690400000)",
            "INSERT INTO dose VALUES ('m2', '2027-01-11T20:00', 'UNANSWERED', NULL)",
            "INSERT INTO phase VALUES (0, 'idle', NULL, NULL, NULL, 0)",
            "PRAGMA user_version = 1",
        )
        databases.sql(
            "med.db",
            *released("med").toTypedArray(),
            "INSERT INTO med VALUES ('m1', 'Vitamin D', '1 tablet')",
            "INSERT INTO doseDetails VALUES ('m1', '2027-01-11T20:00', 'Vitamin D', '1 tablet')",
            "PRAGMA user_version = 1",
        )
        val id = DoseId(MedId("m1"), DAY.atTime(EVENING))
        val state = databases.alarms { it.load(LocalDateTime.MIN) }
        assertEquals(
            AlarmState(
                doses = listOf(Dose(id, DoseStatus.TAKEN, Instant.ofEpochMilli(1799690400000)), Dose(id.copy(med = MedId("m2")), DoseStatus.MISSED)),
            ),
            state,
        )
        assertEquals(emptyList(), databases.meds { it.meds(state.schedules) })
        assertEquals(
            mapOf(id to DoseDetails("Vitamin D", "1 tablet")),
            databases.meds {
                it.detailsOf(AlarmState(doses = listOf(Dose(id))))
            },
        )

        val fresh = Databases(folder.newFolder())
        fresh.alarms { }
        fresh.meds { }
        for (name in listOf("alarm.db", "med.db")) assertEquals(fresh.tables(name), databases.tables(name))
    }
}

class NoteMigrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `meds from before there were notes are kept, with an empty note`() {
        val databases = Databases(folder.root)
        databases.meds { }
        databases.sql("med.db", "ALTER TABLE med DROP COLUMN note", "INSERT INTO med VALUES ('m1', '1', 'Iron')", "PRAGMA user_version = 2")
        val schedule = Schedule(MedId("m1"), listOf(DoseTime("t1", EVENING)), DAY, revision = "1")
        assertEquals(listOf(Med(MedId("m1"), "Iron", emptyMap(), "1", note = "")), databases.meds { it.meds(listOf(schedule)) })
    }
}

class SyncMigrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `what was saved before there was an account is kept, and everything of it is sent after signing in`() {
        val databases = Databases(folder.root)
        val id = DoseId(MedId("m1"), DAY.atTime(EVENING))
        val saved = AlarmState(listOf(Schedule(id.med, listOf(DoseTime("t1", EVENING)), DAY)), listOf(Dose(id, DoseStatus.TAKEN, Instant.ofEpochMilli(5))))
        databases.alarms { it.save(saved) }
        val tables = databases.tables("alarm.db")
        databases.sql(
            "alarm.db",
            "ALTER TABLE schedule DROP COLUMN editedAt",
            "DROP TABLE unsent",
            "DROP TABLE membership",
            "DROP TABLE deletedMed",
            "DROP TABLE newerMed",
            "ALTER TABLE dose DROP COLUMN waitFrom",
            *BEFORE_LENGTHS,
            DROP_ZONE,
            "ALTER TABLE phase DROP COLUMN heldSince",
            "ALTER TABLE phase DROP COLUMN snoozed",
            "PRAGMA user_version = 2",
        )
        assertEquals(saved, databases.alarms { it.load(LocalDateTime.MIN) })
        assertEquals(tables, databases.tables("alarm.db"))
        databases.open("alarm.db", AlarmDatabase.Schema).use {
            val store = SyncStore(it)
            assertFalse(store.hasUnsent)
            store.join(Membership("anna", DAY.atStartOfDay()))
            assertEquals(listOf(null, id.planned), store.unsent().map { unsent -> unsent.planned })
        }
    }
}

class CallMigrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a reminder that rang before the app knew of calls goes on`() {
        val databases = Databases(folder.root)
        val saved = AlarmState(doses = listOf(Dose(DoseId(MedId("m1"), DAY.atTime(EVENING)))), phase = Phase.Ringing(Instant.ofEpochMilli(5)))
        databases.alarms { it.save(saved) }
        databases.sql(
            "alarm.db",
            *BEFORE_LENGTHS,
            DROP_ZONE,
            "ALTER TABLE phase DROP COLUMN heldSince",
            "ALTER TABLE phase DROP COLUMN snoozed",
            "PRAGMA user_version = 5",
        )
        assertEquals(saved, databases.alarms { it.load(LocalDateTime.MIN) })
    }
}

/** Turns the length of a snooze back into presses of 10 minutes. */
private val BEFORE_LENGTHS = arrayOf("UPDATE phase SET length = length / 600000", "ALTER TABLE phase RENAME COLUMN length TO presses")

/** An answer didn't have its time zone yet. */
private const val DROP_ZONE = "ALTER TABLE dose DROP COLUMN answeredZone"

class HistoryStoreTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val databases by lazy { Databases(folder.root) }

    private fun taken(med: String, day: LocalDate, zone: ZoneId? = ZoneId.of("Asia/Tokyo")) =
        Dose(DoseId(MedId(med), day.atTime(EVENING)), DoseStatus.TAKEN, Instant.ofEpochMilli(3), answeredZone = zone)

    private fun <T> history(use: (HistoryStore) -> T): T = databases.open("alarm.db", AlarmDatabase.Schema).use { use(HistoryStore(it)) }

    @Test
    fun `a month has the doses of its first and last day, and no others`() {
        val (first, last) = LocalDate.of(2026, 2, 1) to LocalDate.of(2026, 2, 28)
        val doses = listOf(first.minusDays(1), first, last, last.plusDays(1)).map { taken("m1", it) }
        assertNull(history { it.firstDay() })
        databases.alarms { it.save(AlarmState(doses = doses)) }
        assertEquals(doses.slice(1..2), history { it.doses(first, last.plusDays(1)) })
        assertEquals(first.minusDays(1), history { it.firstDay() })
    }

    @Test
    fun `answers from before their time zone was saved are kept`() {
        databases.alarms { it.save(AlarmState(doses = listOf(taken("m1", DAY)))) }
        val tables = databases.tables("alarm.db")
        databases.sql("alarm.db", DROP_ZONE, "PRAGMA user_version = 8")
        assertEquals(listOf(taken("m1", DAY, zone = null)), history { it.doses(DAY, DAY.plusDays(1)) })
        assertEquals(tables, databases.tables("alarm.db"))
    }
}

class SnoozeMigrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a running snooze from before its doses were saved is for everything unanswered, and as long as its presses`() {
        val databases = Databases(folder.root)
        val id = DoseId(MedId("m1"), DAY.atTime(EVENING))
        val taken = Dose(id.copy(med = MedId("m2")), DoseStatus.TAKEN, Instant.ofEpochMilli(3))
        val saved =
            AlarmState(
                doses = listOf(Dose(id), taken),
                phase = Phase.Snoozed(Instant.ofEpochMilli(9), Duration.ofMinutes(20), Instant.ofEpochMilli(5), setOf(id)),
            )
        databases.alarms { it.save(saved) }
        databases.sql("alarm.db", *BEFORE_LENGTHS, DROP_ZONE, "ALTER TABLE phase DROP COLUMN snoozed", "PRAGMA user_version = 6")
        assertEquals(saved, databases.alarms { it.load(LocalDateTime.MIN) })
    }
}

class MedEditorTest {
    @get:Rule
    val folder = TemporaryFolder()

    private data class Saved(val name: String, val amounts: Map<LocalTime, String>, val times: List<LocalTime>)

    private class Stopped : RuntimeException()

    /** Stops as if the process died, before the write after the first [writes] ones. */
    private class Limit(var writes: Int)

    private class StoppingDriver(private val driver: SqlDriver, private val limit: Limit) : SqlDriver by driver {
        override fun execute(identifier: Int?, sql: String, parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?): QueryResult<Long> {
            if (limit.writes-- <= 0) throw Stopped()
            return driver.execute(identifier, sql, parameters, binders)
        }
    }

    private val device = object : AlarmDevice {
        override val isRunning = true
        override val isInCall = false

        override fun schedule(at: Instant?) = Unit

        override fun start() = Unit
    }

    private val med = MedId("m1")
    private val now = DAY.atTime(12, 0).toInstant(ZoneOffset.UTC)
    private val morning = LocalTime.of(8, 0)

    private fun <T> Databases.edit(
        limit: Limit = Limit(Int.MAX_VALUE),
        now: Instant = this@MedEditorTest.now,
        use: (MedEditor, ReminderEngine, MedStore) -> T,
    ): T = open("alarm.db", AlarmDatabase.Schema).use { alarms ->
        open("med.db", MedDatabase.Schema).use { names ->
            val engine = ReminderEngine(AlarmStore(StoppingDriver(alarms, limit)), device, { ReminderRules() }, { now }, { ZoneOffset.UTC })
            val meds = MedStore(StoppingDriver(names, limit))
            use(MedEditor(engine, meds), engine, meds)
        }
    }

    private fun prepared() = Databases(folder.newFolder()).apply {
        edit { editor, engine, _ ->
            editor.save(Med(med, "Iron", mapOf(morning to "1 tablet")), Schedule(med, listOf(DoseTime("t1", morning)), DAY.minusDays(1)))
            // As if it was added the day before, so that the morning dose came due.
            engine.edit { state, _, _ -> state.copy(schedules = state.schedules.map { it.copy(times = listOf(DoseTime("t1", morning))) }) }
        }
    }

    private val iron = Saved("Iron", mapOf(morning to "1 tablet"), listOf(morning))

    /** Runs [change] stopped after every possible number of writes, then checks what the next start finds. */
    private fun stoppedAnywhere(after: Set<Saved>, change: (MedEditor) -> Unit, check: (ReminderEngine, MedStore) -> Unit) {
        val before = setOf(iron)
        var writes = 0
        do {
            val databases = prepared()
            val stopped = runCatching { databases.edit(Limit(writes++)) { editor, _, _ -> change(editor) } }.exceptionOrNull()
            if (stopped != null && stopped !is Stopped) throw stopped
            databases.edit { editor, engine, meds ->
                editor.cleanUp()
                val schedules = engine.state.value.schedules
                val found = meds.meds(schedules).map { med -> Saved(med.name, med.amounts, schedules.single { it.med == med.id }.times.map { it.time }) }
                // All of the change or nothing of it.
                assertTrue(found.toSet() == before || found.toSet() == after, "stopped after ${writes - 1} writes: $found")
                check(engine, meds)
            }
        } while (stopped != null)
        assertTrue(writes > 3)
    }

    private fun keepsMorningDose(meds: MedStore) = DoseId(med, DAY.atTime(morning)).let {
        meds.detailsOf(AlarmState(doses = listOf(Dose(it))))[it]
    }?.let { assertEquals(DoseDetails("Iron", "1 tablet"), it) }

    @Test
    fun `adding can stop anywhere`() {
        val added = MedId("m2")
        val zinc = Saved("Zinc", mapOf(EVENING to "2 drops"), listOf(EVENING))
        stoppedAnywhere(setOf(iron, zinc), {
            it.save(Med(added, "Zinc", mapOf(EVENING to "2 drops")), Schedule(added, listOf(DoseTime("t2", EVENING)), DAY))
        }) { _, _ -> }
    }

    @Test
    fun `editing can stop anywhere, and doses that came due keep their details`() {
        // The same time with another amount: with the old schedule, the new amount would be wrong.
        val changed = Med(med, "Iron plus", mapOf(morning to "3 tablets"))
        val schedule = Schedule(med, listOf(DoseTime("t1", morning)), DAY, days = Days.Interval(2))
        stoppedAnywhere(setOf(Saved("Iron plus", changed.amounts, listOf(morning))), { it.save(changed, schedule) }) { _, meds -> keepsMorningDose(meds) }
    }

    @Test
    fun `deleting can stop anywhere, and keeps the details`() = stoppedAnywhere(emptySet(), { it.delete(med) }) { _, meds -> keepsMorningDose(meds) }

    @Test
    fun `doses from long ago keep their details too`() {
        val changes = listOf<(MedEditor) -> Unit>(
            { it.save(Med(med, "Iron plus", mapOf(morning to "3 tablets")), Schedule(med, listOf(DoseTime("t1", morning)), DAY)) },
            { it.delete(med) },
        )
        val old = DoseId(med, DAY.atTime(morning))
        for (change in changes) {
            val databases = prepared()
            databases.edit { _, engine, _ -> engine.answer(setOf(old), Answer.TAKEN) }
            databases.edit(now = now.plus(Duration.ofDays(60))) { editor, engine, _ ->
                engine.wake()
                assertTrue(engine.state.value.doses.none { it.id == old })
                change(editor)
            }
            databases.edit { _, engine, meds ->
                assertTrue(engine.dosesOf(med, old.planned).contains(old))
                assertEquals(DoseDetails("Iron", "1 tablet"), meds.detailsOf(AlarmState(doses = listOf(Dose(old))))[old])
            }
        }
    }

    @Test
    fun `a finished edit leaves no old amounts`() {
        val databases = prepared()
        val changed = Med(med, "Iron", mapOf(EVENING to "2 tablets"), note = "With food")
        databases.edit { editor, _, _ -> editor.save(changed, Schedule(med, listOf(DoseTime("t1", EVENING)), DAY)) }
        databases.edit { _, engine, meds ->
            assertEquals(listOf(changed), meds.meds(engine.state.value.schedules).map { it.copy(revision = "") })
            keepsMorningDose(meds)
        }
        databases.edit { editor, _, _ -> editor.delete(med) }
        assertEquals(0, databases.count("med.db", "med"))
    }
}

/** As the app asks for everything in the state. */
private fun MedStore.detailsOf(state: AlarmState) = detailsOf(state.doses.map { it.id }, state.schedules)
