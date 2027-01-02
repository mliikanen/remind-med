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
    /** Changes meds in turn with what the user changes. */
    private val edit: suspend (MedEditor.() -> Unit) -> Unit,
) {
    private val oneAtATime = Mutex()

    /** Whether something in the account needs a newer version of the app. */
    var needsUpdate = false
        private set

    /** Takes in what has changed elsewhere, and sends what has changed here. */
    suspend fun run() {
        val member = store.membership?.takeIf { !it.isChoosing } ?: return
        val changes = cloud.changes(member.user, member.seen)
        needsUpdate = changes.hasUnreadable
        takeIn(member.user, changes)
        send()
    }

    /**
     * Takes in each change as it comes, until it is cancelled, and tells [onTaken]. Meds and doses come separately, so only [run] remembers
     * how far this phone is: one of them may still be missing something older.
     */
    suspend fun follow(onTaken: () -> Unit = {}) {
        run()
        val member = store.membership?.takeIf { !it.isChoosing } ?: return
        cloud.follow(member.user, member.seen).collect {
            needsUpdate = needsUpdate || it.hasUnreadable
            takeIn(member.user, it.copy(until = null))
            onTaken()
        }
    }

    private suspend fun takeIn(user: String, changes: Changes) = oneAtATime.withLock {
        // The user may have signed out meanwhile.
        val member = store.membership?.takeIf { it.user == user && !it.isChoosing } ?: return@withLock
        edit { takeIn(changes, member.since) }
        // What can't be read is asked for again each time, until the app is updated.
        val until = changes.until.takeIf { !changes.hasUnreadable }
        store.membership = member.copy(seen = listOfNotNull(member.seen, until).maxOrNull(), upToDateAt = now())
    }

    /**
     * Removes all meds and doses from this phone, and not from the account. If the app ends before the user is signed out, the next sync
     * brings them back. When the phone also [leaves] the account, nothing that arrives meanwhile may come between.
     */
    suspend fun clearPhone(leaves: Boolean) = oneAtATime.withLock {
        store.startOver()
        edit { clear() }
        if (leaves) store.membership = null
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
