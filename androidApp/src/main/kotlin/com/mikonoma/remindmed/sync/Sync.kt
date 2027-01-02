package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.MedEditor
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.SyncStore
import com.mikonoma.remindmed.store.Unsent
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

/**
 * Keeps this phone and the account the same. The phone's own stores are what reminders ring from, so nothing waits for this
 * (sync-between-phones, design decision 1).
 */
class Sync(
    private val cloud: Cloud,
    private val store: SyncStore,
    private val engine: ReminderEngine,
    private val meds: MedStore,
    private val now: () -> Instant,
) {
    private val editor = MedEditor(engine, meds)
    private val oneAtATime = Mutex()

    /** Takes in what has changed elsewhere, and sends what has changed here. */
    suspend fun run() {
        val member = store.membership?.takeIf { !it.isChoosing } ?: return
        takeIn(cloud.changes(member.user, member.seen))
        send()
    }

    /** Takes in each change as it comes, until it is cancelled. */
    suspend fun follow() {
        run()
        val member = store.membership?.takeIf { !it.isChoosing } ?: return
        cloud.follow(member.user, member.seen).collect { takeIn(it) }
    }

    private suspend fun takeIn(changes: Changes) = oneAtATime.withLock {
        // The user may have signed out meanwhile.
        val member = store.membership ?: return@withLock
        editor.takeIn(changes, member.since)
        store.membership = member.copy(seen = listOfNotNull(member.seen, changes.until).maxOrNull(), upToDateAt = now())
    }

    private suspend fun send() = oneAtATime.withLock {
        val user = store.membership?.user ?: return@withLock
        for (unsent in store.unsent()) {
            val planned = unsent.planned
            if (planned == null) cloud.send(user, med(unsent) ?: continue) else dose(unsent)?.let { cloud.send(user, it) }
            store.remove(unsent)
        }
    }

    /** Null if it is being edited right now. The edit lists it again. */
    private fun med(unsent: Unsent): SharedMed? {
        val schedule = engine.state.value.schedules.find { it.med == unsent.med } ?: return SharedMed(unsent.med, unsent.at, null)
        val med = meds.meds(listOf(schedule)).singleOrNull() ?: return null
        return SharedMed(med.id, schedule.editedAt, SharedMed.Content(med, schedule))
    }

    /** Null if it isn't on record any more, which happens when it came due only because the clock was wrong. */
    private fun dose(unsent: Unsent): SharedDose? {
        val dose = store.dose(DoseId(unsent.med, checkNotNull(unsent.planned)))?.takeIf { !it.isUnanswered } ?: return null
        val details = meds.detailsOf(AlarmState(engine.state.value.schedules, listOf(dose)))[dose.id] ?: return null
        return SharedDose(dose, details)
    }
}
