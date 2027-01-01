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

/**
 * Changes meds, whose names and schedules are in different stores. In each step order, losing the process in between leaves at worst a
 * name without a schedule, never an alarm without a name (design decision 5).
 */
class MedEditor(private val engine: ReminderEngine, private val meds: MedStore) {

    fun save(med: Med, schedule: Schedule) {
        engine.edit(before = { due ->
            // Doses that have come due keep the name and amount they had.
            meds.keepDetails(due)
            meds.save(med)
        }) { state, now, zone -> save(state, schedule, now, zone) }
        meds.deleteOldAmounts(med)
    }

    fun pause(med: MedId, until: LocalDate) = engine.edit { state, now, _ -> pause(state, med, until, now) }

    fun resume(med: MedId) = engine.edit { state, now, _ -> resume(state, med, now) }

    fun delete(med: MedId) {
        engine.edit(before = meds::keepDetails) { state, now, _ -> delete(state, med, now) }
        meds.delete(med)
    }

    /** Finishes what was interrupted: removes names without a schedule. */
    fun cleanUp() {
        val scheduled = engine.state.value.schedules.mapTo(mutableSetOf()) { it.med }
        meds.meds().filter { it.id !in scheduled }.forEach { meds.delete(it.id) }
    }
}
