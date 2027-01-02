package com.mikonoma.remindmed.store

import app.cash.sqldelight.db.SqlDriver
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.med.MedDatabase
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * What a med is called, how much of it is taken at each time of day, and the user's note about it. It counts while the med's schedule
 * names its [revision].
 */
data class Med(val id: MedId, val name: String, val amounts: Map<LocalTime, String>, val revision: String = "", val note: String = "")

data class DoseDetails(val name: String, val amount: String)

/** Keeps what the meds are, in storage that stays encrypted until the phone is first unlocked. */
class MedStore(driver: SqlDriver) {
    private val queries = MedDatabase(driver).medQueries

    /** The meds of [schedules], as they were saved together. */
    fun meds(schedules: List<Schedule>): List<Med> {
        val revisions = schedules.revisions()
        return allRevisions().filter { revisions[it.id] == it.revision }
    }

    /** Adds a revision of [med]. It doesn't count before the schedule with the same revision is saved. */
    fun add(med: Med) = queries.transaction {
        queries.insertMed(med.id.value, med.revision, med.name, med.note)
        med.amounts.forEach { (time, amount) -> queries.insertAmount(med.id.value, med.revision, time.toString(), amount) }
    }

    /** Keeps what [dose] was called on the phone where it was answered. */
    fun setDetails(dose: DoseId, details: DoseDetails) {
        queries.replaceDetails(dose.med.value, dose.planned.toString(), details.name, details.amount)
    }

    /** Deletes everything that the [schedules] don't name. */
    fun deleteOthers(schedules: List<Schedule>) = queries.transaction {
        val revisions = schedules.revisions()
        allRevisions().filter { revisions[it.id] != it.revision }.forEach {
            queries.deleteMed(it.id.value, it.revision)
            queries.deleteAmounts(it.id.value, it.revision)
        }
    }

    fun clear() = queries.transaction {
        queries.deleteAllMeds()
        queries.deleteAllAmounts()
        queries.deleteAllDetails()
    }

    private fun allRevisions(): List<Med> = queries.transactionWithResult {
        val amounts = queries.selectAmounts().executeAsList().groupBy { it.med to it.revision }
        queries.selectMeds { id, revision, name, note ->
            Med(MedId(id), name, amounts[id to revision].orEmpty().associate { LocalTime.parse(it.time) to it.amount }, revision, note)
        }.executeAsList()
    }

    private fun List<Schedule>.revisions() = associate { it.med to it.revision }

    /**
     * Keeps the name and amount that each dose of [state], and of [older] ones, has now, unless they were kept before. Needed before a
     * med changes, and only with the engine's current state.
     */
    fun keepDetails(state: AlarmState, older: List<DoseId> = emptyList()) = queries.transaction {
        val revisions = state.schedules.revisions()
        (state.doses.map { it.id } + older).forEach { id ->
            revisions[id.med]?.let { queries.keepDetails(planned = id.planned.toString(), med = id.med.value, revision = it) }
        }
    }

    /**
     * Forgets the details of doses still ahead of [now] that [state] doesn't have: they came due only because the clock was wrong, and
     * will again. Needed before a med changes, or they would come due with what it was before.
     */
    fun forgetEarlyDetails(state: AlarmState, now: LocalDateTime) = queries.transaction {
        val doses = state.doses.mapTo(mutableSetOf()) { it.id }
        queries.selectUpcomingDetails(now.toString(), ::doseId).executeAsList()
            .filter { it !in doses }
            .forEach { queries.deleteDetails(it.med.value, it.planned.toString()) }
    }

    /**
     * What each of [doses] is called, and how much of it: as it was kept, or else as the med of [schedules] is now. This only reads, as
     * the schedules may be out of date by now.
     */
    fun detailsOf(doses: List<DoseId>, schedules: List<Schedule>): Map<DoseId, DoseDetails> = queries.transactionWithResult {
        if (doses.isEmpty()) return@transactionWithResult emptyMap()
        val (first, last) = doses.minOf { it.planned }.toString() to doses.maxOf { it.planned }.toString()
        val kept = queries.selectDetails(first, last) { med, planned, name, amount -> doseId(med, planned) to DoseDetails(name, amount) }
            .executeAsList().toMap()
        val meds = meds(schedules).associateBy { it.id }
        doses.filter { it.med in meds }.associateWith { meds.getValue(it.med).detailsAt(it) } + kept
    }

    /** The same for one [dose], however old. Null if it wasn't kept and the med is gone. */
    fun detailsOf(dose: DoseId, schedules: List<Schedule>): DoseDetails? =
        queries.selectDetailsOf(dose.med.value, dose.planned.toString(), ::DoseDetails).executeAsOneOrNull()
            ?: meds(schedules.filter { it.med == dose.med }).singleOrNull()?.detailsAt(dose)
}

private fun Med.detailsAt(dose: DoseId) = DoseDetails(name, amounts[dose.planned.toLocalTime()].orEmpty())
