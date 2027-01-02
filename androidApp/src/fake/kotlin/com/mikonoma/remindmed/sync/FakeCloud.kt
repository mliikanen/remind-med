package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/** What the account's service keeps, in memory. Its time goes on by a second with each change. */
class FakeAccounts {
    internal class Saved<T>(val value: T, val changedAt: Instant)

    internal val meds = ConcurrentHashMap<Pair<String, MedId>, Saved<SharedMed>>()
    internal val doses = ConcurrentHashMap<Pair<String, DoseId>, Saved<SharedDose>>()
    internal val time = MutableStateFlow(Instant.EPOCH)

    /** Saves [value] unless what is there is as late. One at a time, so that no reader sees a time without its change. */
    @Synchronized
    internal fun <K, T> save(saved: MutableMap<K, Saved<T>>, key: K, value: T, isLater: (T) -> Boolean) {
        if (saved[key]?.let { !isLater(it.value) } == true) return
        val changedAt = time.value.plusSeconds(1)
        saved[key] = Saved(value, changedAt)
        time.value = changedAt
    }

    @Synchronized
    fun clear() {
        meds.clear()
        doses.clear()
        time.value = Instant.EPOCH
    }
}

/** One phone's connection to [accounts]. It follows the same rules as the real service. */
class FakeCloud(private val accounts: FakeAccounts) : Cloud {
    /** What is wrong with the connection. */
    var problem: CloudException.Problem?
        get() = connection.value
        set(value) {
            connection.value = value
        }
    private val connection = MutableStateFlow<CloudException.Problem?>(null)

    /** Whether the account has something from a newer version of the app. */
    var hasUnreadable = false

    /** The IDs of those meds and doses that a newer version has saved. */
    val newer = mutableSetOf<Any>()

    /** Runs after each read, before the phone gets what was read. */
    var onRead: () -> Unit = {}

    /** Runs before each send, such as a wait for a slow connection. */
    var onSend: suspend () -> Unit = {}

    override suspend fun changes(user: String, since: Seen): Changes {
        check()
        return read(user, since).also { onRead() }
    }

    /** As Firestore does, it waits for a connection, and then catches up. */
    override fun follow(user: String, since: Seen): Flow<Changes> = combine(accounts.time, connection) { _, problem -> problem }
        .filter { it != CloudException.Problem.UNREACHABLE }.map { changes(user, since) }

    override suspend fun send(user: String, med: SharedMed): Boolean {
        onSend()
        check()
        if (med.id in newer) return false
        accounts.save(accounts.meds, user to med.id, med) { saved -> med.editedAt > saved.editedAt }
        return true
    }

    override suspend fun send(user: String, dose: SharedDose): Boolean {
        onSend()
        check()
        if (dose.dose.id in newer) return false
        accounts.save(accounts.doses, user to dose.dose.id, dose) { saved -> isLater(dose.dose.answeredAt, saved.dose.answeredAt) }
        return true
    }

    private fun isLater(answer: Instant?, saved: Instant?) = answer != null && (saved == null || answer > saved)

    private fun read(user: String, since: Seen) = synchronized(accounts) {
        Changes(
            accounts.meds.filter { (key, saved) -> key.first == user && key.second !in newer && saved.isAfter(since.meds) }.values.map { it.value },
            accounts.doses.filter { (key, saved) -> key.first == user && saved.isAfter(since.doses) }.values.map { it.value },
            Seen(accounts.time.value, accounts.time.value),
            hasUnreadable || newer.isNotEmpty(),
            newer.filterIsInstance<MedId>().associateWith { accounts.meds[user to it]?.value?.editedAt ?: Instant.EPOCH },
        )
    }

    private fun FakeAccounts.Saved<*>.isAfter(since: Instant?) = since == null || changedAt > since

    private fun check() {
        problem?.let { throw CloudException(it) }
    }
}
