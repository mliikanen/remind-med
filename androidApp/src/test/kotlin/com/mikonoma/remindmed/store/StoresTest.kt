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
import java.time.ZoneOffset
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
    private val schedule = Schedule(id.med, listOf(DoseTime("t1", EVENING, moment)), DAY)

    private fun AlarmStore.all() = load(LocalDateTime.MIN)

    @Test
    fun `a new store is empty`() = assertEquals(AlarmState(), databases.alarms { it.all() })

    @Test
    fun `the state survives reopening, in every phase`() {
        val phases = listOf(Phase.Idle, Phase.Ringing(moment), Phase.Paused(moment), Phase.Snoozed(moment, 3, moment.minusSeconds(1800)))
        for (phase in phases) {
            val state = AlarmState(
                schedules = listOf(schedule),
                doses = listOf(
                    Dose(id, rings = id.planned.minusMinutes(20)),
                    Dose(id.copy(med = MedId("m2")), DoseStatus.TAKEN, moment, waitAfter = Duration.ofMinutes(30)),
                ),
                phase = phase,
                missedReminders = 2,
            )
            databases.alarms {
                it.all()
                it.save(state)
            }
            assertEquals(state, databases.alarms { it.all() })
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
            it.save(Med(id.med, "Ibuprofen", mapOf(EVENING to "400 mg")))
            it.keepDetails(listOf(id))
        }
        databases.alarms { it.save(AlarmState(schedules = listOf(schedule), doses = listOf(Dose(id)))) }
        assertTrue("Ibuprofen" in databases.file("med.db").readText(Charsets.ISO_8859_1))
        val readable = databases.file("alarm.db").readText(Charsets.ISO_8859_1)
        assertFalse("Ibuprofen" in readable || "400 mg" in readable)
    }

    @Test
    fun `a dose keeps the name and the amount of its time as they were when it came due`() {
        databases.meds {
            it.save(Med(id.med, "Ibuprofen", mapOf(LocalTime.of(8, 0) to "200 mg", EVENING to "400 mg")))
            it.keepDetails(listOf(id))
            it.save(Med(id.med, "Ibu", mapOf(EVENING to "100 mg")))
            it.keepDetails(listOf(id))
        }
        assertEquals(mapOf(id to DoseDetails("Ibuprofen", "400 mg")), databases.meds { it.details(LocalDateTime.MIN) })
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
        assertEquals(AlarmState(doses = listOf(Dose(id, DoseStatus.TAKEN, Instant.ofEpochMilli(1799690400000)))), state)
        assertEquals(emptyList(), databases.meds { it.meds() })
        assertEquals(mapOf(id to DoseDetails("Vitamin D", "1 tablet")), databases.meds { it.details(LocalDateTime.MIN) })

        val fresh = Databases(folder.newFolder())
        fresh.alarms { }
        fresh.meds { }
        for (name in listOf("alarm.db", "med.db")) assertEquals(fresh.tables(name), databases.tables(name))
    }
}

class MedEditorTest {
    @get:Rule
    val folder = TemporaryFolder()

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
        override val isRinging = true

        override fun schedule(at: Instant?) = Unit

        override fun startRinging() = Unit
    }

    private val med = MedId("m1")
    private val now = DAY.atTime(12, 0).toInstant(ZoneOffset.UTC)
    private val morning = LocalTime.of(8, 0)

    private fun <T> Databases.edit(limit: Limit = Limit(Int.MAX_VALUE), use: (MedEditor, ReminderEngine, MedStore) -> T): T =
        open("alarm.db", AlarmDatabase.Schema).use { alarms ->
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

    /** Runs [change] stopped after every possible number of writes, then checks what the next start finds. */
    private fun stoppedAnywhere(change: (MedEditor) -> Unit, check: (ReminderEngine, MedStore) -> Unit) {
        var writes = 0
        do {
            val databases = prepared()
            val stopped = runCatching { databases.edit(Limit(writes++)) { editor, _, _ -> change(editor) } }.exceptionOrNull()
            if (stopped != null && stopped !is Stopped) throw stopped
            databases.edit { editor, engine, meds ->
                editor.cleanUp()
                val names = meds.meds().associateBy { it.id }
                assertEquals(engine.state.value.schedules.mapTo(mutableSetOf()) { it.med }, names.keys)
                for (schedule in engine.state.value.schedules) {
                    assertTrue(schedule.times.all { !names[schedule.med]?.amounts?.get(it.time).isNullOrEmpty() }, "stopped after ${writes - 1} writes")
                }
                check(engine, meds)
            }
        } while (stopped != null)
        assertTrue(writes > 3)
    }

    private fun keepsMorningDose(meds: MedStore) =
        meds.details(LocalDateTime.MIN)[DoseId(med, DAY.atTime(morning))]?.let { assertEquals(DoseDetails("Iron", "1 tablet"), it) }

    @Test
    fun `adding can stop anywhere`() {
        val added = MedId("m2")
        stoppedAnywhere({ it.save(Med(added, "Zinc", mapOf(EVENING to "2 drops")), Schedule(added, listOf(DoseTime("t2", EVENING)), DAY)) }) { _, _ -> }
    }

    @Test
    fun `editing can stop anywhere, and doses that came due keep their details`() = stoppedAnywhere({
        it.save(Med(med, "Iron plus", mapOf(EVENING to "3 tablets")), Schedule(med, listOf(DoseTime("t1", EVENING)), DAY))
    }) { _, meds -> keepsMorningDose(meds) }

    @Test
    fun `deleting can stop anywhere, and keeps the details`() = stoppedAnywhere({ it.delete(med) }) { _, meds -> keepsMorningDose(meds) }

    @Test
    fun `a finished edit leaves no old amounts`() {
        val databases = prepared()
        val changed = Med(med, "Iron", mapOf(EVENING to "2 tablets"))
        databases.edit { editor, _, _ -> editor.save(changed, Schedule(med, listOf(DoseTime("t1", EVENING)), DAY)) }
        databases.edit { _, _, meds ->
            assertEquals(listOf(changed), meds.meds())
            keepsMorningDose(meds)
        }
    }
}
