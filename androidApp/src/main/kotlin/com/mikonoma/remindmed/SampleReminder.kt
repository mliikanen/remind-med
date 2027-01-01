package com.mikonoma.remindmed

import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.store.MedStore
import java.time.LocalDateTime
import java.util.UUID

/** Plans a reminder for meds given by name, adding those that are new. Stands in for schedules until they exist. */
fun planReminder(engine: ReminderEngine, meds: MedStore, names: List<String>, at: LocalDateTime) {
    val known = meds.meds().associateBy { it.name }
    val ids = names.map { name ->
        val med = known[name] ?: Med(MedId(UUID.randomUUID().toString()), name, "1 tablet").also(meds::save)
        med.id
    }
    engine.plan(ids.map { DoseId(it, at) })
}

val SAMPLE_MEDS = listOf("Vitamin D", "Magnesium")
