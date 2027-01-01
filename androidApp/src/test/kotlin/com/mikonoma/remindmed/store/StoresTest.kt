package com.mikonoma.remindmed.store

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.med.MedDatabase
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoresTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val id = DoseId(MedId("m1"), LocalDateTime.of(2027, 1, 11, 20, 0))
    private val moment = Instant.parse("2027-01-11T18:00:00Z")

    private fun <T> alarmStore(use: (AlarmStore) -> T): T =
        JdbcSqliteDriver("jdbc:sqlite:${file("alarm.db")}", Properties(), AlarmDatabase.Schema).use { use(AlarmStore(it)) }

    private fun <T> medStore(use: (MedStore) -> T): T =
        JdbcSqliteDriver("jdbc:sqlite:${file("med.db")}", Properties(), MedDatabase.Schema).use { use(MedStore(it)) }

    private fun file(name: String) = File(folder.root, name)

    @Test
    fun `a new store is empty`() = assertEquals(AlarmState(), alarmStore { it.load() })

    @Test
    fun `the state survives reopening, in every phase`() {
        val phases = listOf(Phase.Idle, Phase.Ringing(moment), Phase.Paused(moment), Phase.Snoozed(moment, 3, moment.minusSeconds(1800)))
        for (phase in phases) {
            val state = AlarmState(
                planned = listOf(id.copy(planned = id.planned.plusDays(1))),
                doses = listOf(Dose(id), Dose(id.copy(med = MedId("m2")), DoseStatus.TAKEN, moment)),
                phase = phase,
                missedReminders = 2,
            )
            alarmStore { it.save(state) }
            assertEquals(state, alarmStore { it.load() })
        }
    }

    @Test
    fun `the store readable before unlock has no med names`() {
        medStore {
            it.save(Med(id.med, "Ibuprofen", "400 mg"))
            it.keepDetails(listOf(id))
        }
        alarmStore { it.save(AlarmState(doses = listOf(Dose(id)))) }
        assertTrue("Ibuprofen" in file("med.db").readText(Charsets.ISO_8859_1))
        val readable = file("alarm.db").readText(Charsets.ISO_8859_1)
        assertFalse("Ibuprofen" in readable || "400 mg" in readable)
    }

    @Test
    fun `a dose keeps the name and amount it had when it came due`() {
        medStore {
            it.save(Med(id.med, "Ibuprofen", "400 mg"))
            it.keepDetails(listOf(id))
            it.save(Med(id.med, "Ibuprofen", "200 mg"))
            it.keepDetails(listOf(id))
        }
        assertEquals(mapOf(id to DoseDetails("Ibuprofen", "400 mg")), medStore { it.details() })
    }
}
