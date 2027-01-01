package com.mikonoma.remindmed.store

import app.cash.sqldelight.db.SqlDriver
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.store.med.MedDatabase
import java.time.LocalDateTime
import java.time.LocalTime

/** What a med is called, and how much of it is taken at each time of day. */
data class Med(val id: MedId, val name: String, val amounts: Map<LocalTime, String>)

data class DoseDetails(val name: String, val amount: String)

/** Keeps what the meds are, in storage that stays encrypted until the phone is first unlocked. */
class MedStore(driver: SqlDriver) {
    private val queries = MedDatabase(driver).medQueries

    fun meds(): List<Med> = queries.transactionWithResult {
        val amounts = queries.selectAmounts().executeAsList().groupBy { it.med }
        queries.selectMeds { id, name -> Med(MedId(id), name, amounts[id].orEmpty().associate { LocalTime.parse(it.time) to it.amount }) }.executeAsList()
    }

    /** Amounts of times that [med] no longer has stay until [deleteOldAmounts], because its schedule may still have them. */
    fun save(med: Med) = queries.transaction {
        queries.replaceMed(med.id.value, med.name)
        med.amounts.forEach { (time, amount) -> queries.replaceAmount(med.id.value, time.toString(), amount) }
    }

    fun deleteOldAmounts(med: Med) {
        queries.deleteOtherAmounts(med.id.value, med.amounts.keys.map { it.toString() })
    }

    fun delete(med: MedId) = queries.transaction {
        queries.deleteMed(med.value)
        queries.deleteAmounts(med.value)
    }

    /** Keeps the name and amount each dose has now, unless they were kept before. */
    fun keepDetails(doses: Collection<DoseId>) = queries.transaction {
        doses.forEach { queries.keepDetails(planned = it.planned.toString(), med = it.med.value) }
    }

    fun details(since: LocalDateTime): Map<DoseId, DoseDetails> =
        queries.selectDetails(since.toString()) { med, planned, name, amount -> doseId(med, planned) to DoseDetails(name, amount) }.executeAsList().toMap()
}
