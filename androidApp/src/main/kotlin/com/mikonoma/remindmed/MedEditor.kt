package com.mikonoma.remindmed

import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.delete
import com.mikonoma.remindmed.reminder.pause
import com.mikonoma.remindmed.reminder.resume
import com.mikonoma.remindmed.reminder.save
import com.mikonoma.remindmed.reminder.takeIn
import com.mikonoma.remindmed.reminder.takeInDeletion
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.Received
import com.mikonoma.remindmed.sync.Changes
import com.mikonoma.remindmed.sync.SharedDose
import java.time.LocalDate
import java.time.LocalDateTime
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
        }) { state, now, zone -> save(state, schedule.copy(revision = revision), now, zone, engine.deletedAt(med.id)) }
        cleanUp()
    }

    fun pause(med: MedId, until: LocalDate) = engine.edit { state, now, zone -> pause(state, med, until, now, zone) }

    fun resume(med: MedId) = engine.edit { state, now, zone -> resume(state, med, now, zone) }

    fun delete(med: MedId) {
        engine.edit(before = { state, now -> meds.keepDetails(state, engine.dosesOf(med, now)) }) { state, now, zone -> delete(state, med, now, zone) }
        cleanUp()
    }

    /**
     * Takes in what was changed on other phones, all at once. Otherwise a dose that was taken there could ring here for a moment. Nothing
     * planned before [since] comes due, when this phone signed in.
     */
    fun takeIn(changes: Changes, since: LocalDateTime) {
        val edited = changes.meds.associateBy { it.id }
        lateinit var news: List<SharedDose>
        val local = changes.doses.filter { it.dose.answeredAt != null || it.dose.id.planned < since }
        val asked = engine.state.value.unanswered.mapTo(mutableSetOf()) { it.id }
        val (recent, older) = local.partition { it.dose.id.planned >= engine.keptSince || it.dose.id in asked }
        val received = Received(edited.keys, recent.mapTo(mutableSetOf()) { it.dose.id }, older.map { it.dose })
        engine.edit(received, before = { state, now ->
            meds.forgetEarlyDetails(state, now)
            val known = state.doses.mapTo(mutableSetOf()) { it.id }
            // One that was missed elsewhere is news only if this phone never had it.
            news = recent.filter { it.dose.answeredAt != null || it.dose.id !in known }
            val here = state.doses.associateBy { it.id }
            // The name and amount belong to the answer that counts.
            (news + older).filter { (dose) -> (here[dose.id] ?: engine.recorded(dose.id))?.givesWayTo(dose) ?: true }
                .forEach { meds.setDetails(it.dose.id, it.details) }
            edited.forEach { (id, med) ->
                meds.keepDetails(state, engine.dosesOf(id, now))
                med.content?.let { meds.add(it.med) }
            }
        }) { state, now, zone ->
            edited.values.fold(takeIn(state, news.map { it.dose }, now, zone)) { combined, med ->
                val schedule = med.content?.schedule
                if (schedule != null) takeIn(combined, schedule.notBefore(since), now, zone) else takeInDeletion(combined, med.id, med.editedAt, now, zone)
            }
        }
        cleanUp()
    }

    /** Removes every med and dose, and ends any ringing, unless [mayClear] says no. Other phones don't hear of it. */
    fun clear(mayClear: () -> Boolean = { true }): Boolean {
        val isCleared = engine.cancelAll(mayClear)
        if (isCleared) meds.clear()
        return isCleared
    }

    /** Removes what no longer counts, or never did because saving was interrupted. */
    fun cleanUp() = meds.deleteOthers(engine.state.value.schedules)
}
