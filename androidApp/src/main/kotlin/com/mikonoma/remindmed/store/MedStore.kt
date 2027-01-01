package com.mikonoma.remindmed.store

import app.cash.sqldelight.db.SqlDriver
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.store.med.MedDatabase

data class Med(val id: MedId, val name: String, val amount: String)

data class DoseDetails(val name: String, val amount: String)

/** Keeps what the meds are, in storage that stays encrypted until the phone is first unlocked. */
class MedStore(driver: SqlDriver) {
    private val queries = MedDatabase(driver).medQueries

    fun meds(): List<Med> = queries.selectMeds { id, name, amount -> Med(MedId(id), name, amount) }.executeAsList()

    fun save(med: Med) {
        queries.upsertMed(med.id.value, med.name, med.amount)
    }

    /** Keeps the name and amount each dose has now, unless they were kept before. */
    fun keepDetails(doses: Collection<DoseId>) = queries.transaction {
        doses.forEach { queries.keepDetails(planned = it.planned.toString(), med = it.med.value) }
    }

    fun details(): Map<DoseId, DoseDetails> =
        queries.selectDetails { med, planned, name, amount -> doseId(med, planned) to DoseDetails(name, amount) }.executeAsList().toMap()
}
