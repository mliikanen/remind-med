package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

    internal fun nextTime(): Instant = time.value.plusSeconds(1)

    fun clear() {
        meds.clear()
        doses.clear()
        time.value = Instant.EPOCH
    }
}

/** One phone's connection to [accounts]. It follows the same rules as the real service. */
class FakeCloud(private val accounts: FakeAccounts) : Cloud {
    /** What is wrong with the connection. */
    var problem: CloudException.Problem? = null

    /** Whether the account has something from a newer version of the app. */
    var hasUnreadable = false

    /** Runs before each send, such as a wait for a slow connection. */
    var onSend: suspend () -> Unit = {}

    override suspend fun changes(user: String, since: Seen): Changes {
        check()
        return read(user, since)
    }

    override fun follow(user: String, since: Seen): Flow<Changes> = accounts.time
        // As Firestore does, it waits for a connection.
        .filter { problem != CloudException.Problem.UNREACHABLE }.map { changes(user, since) }

    override suspend fun send(user: String, med: SharedMed) {
        onSend()
        check()
        val saved = accounts.meds[user to med.id]?.value
        if (saved != null && saved.editedAt >= med.editedAt) return
        val time = accounts.nextTime()
        accounts.meds[user to med.id] = FakeAccounts.Saved(med, time)
        accounts.time.value = time
    }

    override suspend fun send(user: String, dose: SharedDose) {
        onSend()
        check()
        val saved = accounts.doses[user to dose.dose.id]?.value?.dose
        if (saved != null && !isLater(dose.dose.answeredAt, saved.answeredAt)) return
        val time = accounts.nextTime()
        accounts.doses[user to dose.dose.id] = FakeAccounts.Saved(dose, time)
        accounts.time.value = time
    }

    private fun isLater(answer: Instant?, saved: Instant?) = answer != null && (saved == null || answer > saved)

    private fun read(user: String, since: Seen) = Changes(
        accounts.meds.filter { (key, saved) -> key.first == user && saved.isAfter(since.meds) }.values.map { it.value },
        accounts.doses.filter { (key, saved) -> key.first == user && saved.isAfter(since.doses) }.values.map { it.value },
        Seen(accounts.time.value, accounts.time.value),
        hasUnreadable,
    )

    private fun FakeAccounts.Saved<*>.isAfter(since: Instant?) = since == null || changedAt > since

    private fun check() {
        problem?.let { throw CloudException(it) }
    }
}
