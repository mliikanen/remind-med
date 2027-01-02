package com.mikonoma.remindmed.store

import app.cash.sqldelight.db.SqlDriver
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import java.time.LocalDate
import java.time.LocalDateTime

/** Reads every dose on record, also those too old for the alarm. It uses the same database as [AlarmStore], and changes nothing. */
class HistoryStore(driver: SqlDriver) {
    private val queries = AlarmDatabase(driver).alarmQueries

    /** The doses planned from [from] to the day before [until]. */
    fun doses(from: LocalDate, until: LocalDate): List<Dose> =
        queries.selectDosesBetween(from.atStartOfDay().toString(), until.atStartOfDay().toString(), ::toDose).executeAsList()

    /** Null if nothing is on record. */
    fun firstDay(): LocalDate? = queries.selectFirstPlanned().executeAsOne().min?.let { LocalDateTime.parse(it).toLocalDate() }
}
