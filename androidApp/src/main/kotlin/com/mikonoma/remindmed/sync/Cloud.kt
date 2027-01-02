package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.Med
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** A med as the account has it. Without [content] it was deleted. */
data class SharedMed(val id: MedId, val editedAt: Instant, val content: Content?) {
    data class Content(val med: Med, val schedule: Schedule)
}

/** A dose that was answered or missed on some phone. */
data class SharedDose(val dose: Dose, val details: DoseDetails)

/** The newest change that a phone has, by the account's time. Meds and doses are read separately, so one can be behind the other. */
data class Seen(val meds: Instant? = null, val doses: Instant? = null)

/** What has changed in the account, [until] then. */
data class Changes(
    val meds: List<SharedMed> = emptyList(),
    val doses: List<SharedDose> = emptyList(),
    val until: Seen = Seen(),
    /** Whether there is more that only a newer version of the app can read. */
    val hasUnreadable: Boolean = false,
    /** The meds among that, with when each was edited. */
    val newerMeds: Map<MedId, Instant> = emptyMap(),
)

class CloudException(val problem: Problem, cause: Throwable? = null) : Exception(cause) {
    enum class Problem {
        /** No connection, or the service can't answer now. */
        UNREACHABLE,

        /** The user has to sign in again. */
        REFUSED,
    }
}

/** Where the phones of an account meet. Everything here can throw a [CloudException]. */
interface Cloud {
    /** Everything that has changed after [since], or all there is. Something that was seen before can come again. */
    suspend fun changes(user: String, since: Seen = Seen()): Changes

    /** The same, and then each change as it comes. */
    fun follow(user: String, since: Seen = Seen()): Flow<Changes>

    /**
     * Saves [med], unless the account has an edit that is as late or later. False if what is there can be read only by a newer version of
     * the app, which is never replaced.
     */
    suspend fun send(user: String, med: SharedMed): Boolean

    /** Saves [dose], unless the account has an answer that is as late or later. One that was missed never replaces anything. False as for a med. */
    suspend fun send(user: String, dose: SharedDose): Boolean
}
