package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.MedEditor
import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.store.MedStore
import com.mikonoma.remindmed.store.SyncStore
import com.mikonoma.remindmed.store.Unsent
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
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
    /** One round at a time. It is held while the network is waited for, so nothing that an alarm needs may wait for it. */
    private val round = Mutex()

    /** Held only while this phone's own stores are used. */
    private val storing = Mutex()

    /** Whether something in the account needs a newer version of the app. */
    @Volatile
    var needsUpdate = false
        private set

    /** Takes in what has changed elsewhere, and sends what has changed here. */
    suspend fun run() = round.withLock {
        val member = member() ?: return@withLock
        val changes = cloud.changes(member.user, member.seen)
        needsUpdate = changes.hasUnreadable
        takeIn(member.user, changes)
        val isAllSent = send(member.user)
        if (!isAllSent) needsUpdate = true
        if (isAllSent && !changes.hasUnreadable) onUpToDate(member.user)
    }

    /**
     * Takes in each change as it comes, until it is cancelled, and tells [onTaken]. It listens from the start and also while the account
     * can't be reached, so that a ringing phone hears of an answer as soon as it can. Meds and doses come separately, so only [run]
     * remembers how far this phone is.
     */
    suspend fun follow(onTaken: () -> Unit = {}) = coroutineScope {
        val member = member() ?: return@coroutineScope
        launch {
            try {
                run()
            } catch (e: CloudException) {
                if (e.problem == CloudException.Problem.REFUSED) throw e
            }
            onTaken()
        }
        cloud.follow(member.user, member.seen).collect {
            needsUpdate = needsUpdate || it.hasUnreadable
            takeIn(member.user, it.copy(until = Seen()))
            onTaken()
        }
    }

    private fun member() = store.membership?.takeIf { !it.isChoosing }

    /** Does nothing if [user] has signed out meanwhile, or still has to choose which meds to keep. */
    suspend fun takeIn(user: String, changes: Changes) = storing.withLock {
        val member = member()?.takeIf { it.user == user } ?: return@withLock
        store.changeNewer(changes.newerMeds, readable = changes.meds.associate { it.id to it.editedAt })
        changes.meds.filter { it.content == null }.forEach { store.rememberDeleted(it.id, it.editedAt) }
        edit { takeIn(changes.copy(meds = changes.meds.filterNot(::isDeletedLater)), member.since) }
        // What can't be read is asked for again each time, until the app is updated.
        val until = if (changes.hasUnreadable) Seen() else changes.until
        store.membership = member.copy(seen = Seen(later(member.seen.meds, until.meds), later(member.seen.doses, until.doses)))
    }

    /** Everything was taken in and sent. */
    private suspend fun onUpToDate(user: String) = storing.withLock {
        member()?.takeIf { it.user == user }?.let { store.membership = it.copy(upToDateAt = now()) }
    }

    private fun later(one: Instant?, other: Instant?) = listOfNotNull(one, other).maxOrNull()

    /** Whether it was deleted since. Older versions can come from a read that began before that. */
    private fun isDeletedLater(med: SharedMed) = store.deletedAt(med.id)?.let { it > med.editedAt } ?: false

    /**
     * Removes all meds and doses from this phone, and not from the account. If the app ends before the user is signed out, the next sync
     * brings them back. When the phone also [leaves] the account, nothing that arrives meanwhile may come between. False if there is
     * something that the account doesn't have yet, unless it [losesChanges]: then nothing is removed.
     */
    suspend fun clearPhone(leaves: Boolean, losesChanges: Boolean): Boolean = storing.withLock {
        var isCleared = false
        edit {
            isCleared = clear {
                val mayClear = losesChanges || !store.hasUnsent
                if (mayClear) store.startOver()
                mayClear
            }
        }
        if (isCleared && leaves) store.membership = null
        isCleared
    }

    /** False if something has to wait here until the app is updated, as it would replace what this version can't read. */
    private suspend fun send(user: String): Boolean {
        var last = 0L
        var isAllSent = true
        while (true) {
            // Looked up one by one: signing out meanwhile ends this, and never looks like deleted meds.
            val next = storing.withLock {
                if (member()?.user != user) return isAllSent
                store.unsentAfter(last)?.let { Triple(it, med(it), dose(it)) }
            } ?: return isAllSent
            val (unsent, med, dose) = next
            last = unsent.entry
            val isSent = (med == null || cloud.send(user, med)) && (dose == null || cloud.send(user, dose))
            isAllSent = isAllSent && isSent
            // A med that is being edited right now is listed again by the edit.
            if (!isSent) {
                if (med != null) storing.withLock { store.changeNewer(mapOf(med.id to Instant.EPOCH)) }
                continue
            }
            if (med != null || unsent.planned != null) store.remove(unsent)
        }
    }

    /** Null if it is being edited right now. The edit lists it again. */
    private fun med(unsent: Unsent): SharedMed? {
        if (unsent.planned != null) return null
        val schedule = engine.state.value.schedules.find { it.med == unsent.med } ?: return SharedMed(unsent.med, unsent.at, null)
        val med = meds.meds(listOf(schedule)).singleOrNull() ?: return null
        return SharedMed(med.id, schedule.editedAt, SharedMed.Content(med, schedule))
    }

    /** Null if it isn't on record any more, which happens when it came due only because the clock was wrong. */
    private fun dose(unsent: Unsent): SharedDose? {
        val dose = store.dose(DoseId(unsent.med, unsent.planned ?: return null))?.takeIf { !it.isUnanswered } ?: return null
        val details = meds.detailsOf(dose.id, engine.state.value.schedules) ?: return null
        return SharedDose(dose, details)
    }
}
