package com.mikonoma.remindmed

import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.delete
import com.mikonoma.remindmed.reminder.pause
import com.mikonoma.remindmed.reminder.resume
import com.mikonoma.remindmed.reminder.save
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.store.MedStore
import java.time.LocalDate
import java.util.UUID

/**
 * Changes meds, whose names and schedules are in different stores. Saving the schedule is what makes a change count: if the process is
 * lost before that, everything stays as it was (design decision 5).
 */
class MedEditor(private val engine: ReminderEngine, private val meds: MedStore) {

    fun save(med: Med, schedule: Schedule) {
        val revision = UUID.randomUUID().toString()
        engine.edit(before = { state, now ->
            meds.forgetEarlyDetails(state, now)
            // Doses that have come due keep the name and amount they had.
            meds.keepDetails(state, engine.dosesOf(med.id, now))
            meds.add(med.copy(revision = revision))
        }) { state, now, zone -> save(state, schedule.copy(revision = revision), now, zone) }
        cleanUp()
    }

    fun pause(med: MedId, until: LocalDate) = engine.edit { state, now, zone -> pause(state, med, until, now, zone) }

    fun resume(med: MedId) = engine.edit { state, now, zone -> resume(state, med, now, zone) }

    fun delete(med: MedId) {
        engine.edit(before = { state, now -> meds.keepDetails(state, engine.dosesOf(med, now)) }) { state, now, zone -> delete(state, med, now, zone) }
        cleanUp()
    }

    /** Removes what no longer counts, or never did because saving was interrupted. */
    fun cleanUp() = meds.deleteOthers(engine.state.value.schedules)
}
