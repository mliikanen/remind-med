package com.mikonoma.remindmed.store

import app.cash.sqldelight.db.SqlDriver
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import java.time.Instant
import java.time.LocalDateTime

/** Keeps the [AlarmState], in storage that is readable before the phone is first unlocked. */
class AlarmStore(driver: SqlDriver) {
    private val queries = AlarmDatabase(driver).alarmQueries

    fun load(): AlarmState = queries.transactionWithResult {
        val phase = queries.selectPhase().executeAsOneOrNull()
        AlarmState(
            planned = queries.selectPlanned { med, planned -> doseId(med, planned) }.executeAsList(),
            doses = queries.selectDoses { med, planned, status, answeredAt ->
                Dose(doseId(med, planned), DoseStatus.valueOf(status), answeredAt?.let(Instant::ofEpochMilli))
            }.executeAsList(),
            phase = phase?.run { toPhase(kind, moment, presses, lastPress) } ?: Phase.Idle,
            missedReminders = phase?.missedReminders?.toInt() ?: 0,
        )
    }

    fun save(state: AlarmState) = queries.transaction {
        queries.deletePlanned()
        state.planned.forEach { queries.insertPlanned(it.med.value, it.planned.toString()) }
        queries.deleteDoses()
        state.doses.forEach {
            queries.insertDose(it.id.med.value, it.id.planned.toString(), it.status.name, it.answeredAt?.toEpochMilli())
        }
        val missed = state.missedReminders.toLong()
        when (val phase = state.phase) {
            Phase.Idle -> queries.replacePhase(IDLE, null, null, null, missed)

            is Phase.Ringing -> queries.replacePhase(RINGING, phase.since.toEpochMilli(), null, null, missed)

            is Phase.Paused -> queries.replacePhase(PAUSED, phase.until.toEpochMilli(), null, null, missed)

            is Phase.Snoozed ->
                queries.replacePhase(SNOOZED, phase.until.toEpochMilli(), phase.presses.toLong(), phase.lastPress.toEpochMilli(), missed)
        }
    }

    private fun toPhase(kind: String, moment: Long?, presses: Long?, lastPress: Long?): Phase {
        val at = Instant.ofEpochMilli(moment ?: return Phase.Idle)
        return when (kind) {
            RINGING -> Phase.Ringing(at)
            PAUSED -> Phase.Paused(at)
            SNOOZED -> Phase.Snoozed(at, presses?.toInt() ?: 1, lastPress?.let(Instant::ofEpochMilli) ?: at)
            else -> Phase.Idle
        }
    }

    private companion object {
        const val IDLE = "idle"
        const val RINGING = "ringing"
        const val PAUSED = "paused"
        const val SNOOZED = "snoozed"
    }
}

internal fun doseId(med: String, planned: String) = DoseId(MedId(med), LocalDateTime.parse(planned))
