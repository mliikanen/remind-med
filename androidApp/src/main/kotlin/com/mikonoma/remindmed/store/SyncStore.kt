package com.mikonoma.remindmed.store

import app.cash.sqldelight.db.SqlDriver
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import com.mikonoma.remindmed.store.alarm.SyncQueries
import com.mikonoma.remindmed.sync.Seen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDateTime

/** This phone's part in the account of [user]. */
data class Membership(
    val user: String,
    /** When it signed in, in local time like the doses. */
    val since: LocalDateTime,
    /** Whether the user still has to choose which meds to keep. Nothing is sent or taken in before that. */
    val isChoosing: Boolean = false,
    val seen: Seen = Seen(),
    val upToDateAt: Instant? = null,
)

/** A med, or one of its doses, that the account doesn't have yet. */
data class Unsent(val entry: Long, val med: MedId, val planned: LocalDateTime?, val at: Instant)

/** What the sync has to remember. It is in the same database as the [AlarmStore], which lists each change as it saves it. */
class SyncStore(driver: SqlDriver) {
    private val queries = AlarmDatabase(driver).syncQueries
    private val newer = MutableStateFlow(queries.newerMeds())

    /** The meds that a newer version of the app has saved. Here they can't be changed: this phone doesn't know all there is to them. */
    val newerMeds: StateFlow<Set<MedId>> = newer.asStateFlow()

    var membership: Membership?
        get() = queries.selectMembership { _, user, since, isChoosing, seenMeds, seenDoses, upToDateAt ->
            Membership(
                user,
                LocalDateTime.parse(since),
                isChoosing != 0L,
                Seen(seenMeds?.let(Instant::ofEpochMilli), seenDoses?.let(Instant::ofEpochMilli)),
                upToDateAt?.let(Instant::ofEpochMilli),
            )
        }.executeAsOneOrNull()
        set(value) = if (value == null) {
            queries.transaction {
                queries.deleteMembership()
                queries.deleteAllUnsent()
                queries.forgetDeleted()
                queries.forgetAllNewer()
            }
            newer.value = emptySet()
        } else {
            value.save()
        }

    /** Starts the sync with everything that is on the phone still to be sent. */
    fun join(membership: Membership) = queries.transaction {
        membership.save()
        queries.listMeds()
        queries.listDoses()
    }

    /** Forgets what was sent and seen, but not who is signed in. */
    fun startOver() {
        queries.transaction {
            membership?.copy(seen = Seen())?.save()
            queries.deleteAllUnsent()
            queries.forgetDeleted()
            queries.forgetAllNewer()
        }
        newer.value = emptySet()
    }

    val hasUnsent: Boolean get() = queries.countUnsent().executeAsOne() > 0

    fun unsent(): List<Unsent> = queries.selectUnsent(::toUnsent).executeAsList()

    /** The first one listed after [entry]. */
    fun unsentAfter(entry: Long): Unsent? = queries.selectNextUnsent(entry, ::toUnsent).executeAsOneOrNull()

    private fun toUnsent(entry: Long, med: String, planned: String, at: Long) =
        Unsent(entry, MedId(med), planned.ifEmpty { null }?.let(LocalDateTime::parse), Instant.ofEpochMilli(at))

    /** When [med] was deleted last, on any phone. */
    fun deletedAt(med: MedId): Instant? = queries.selectDeletedAt(med.value).executeAsOneOrNull()?.let(Instant::ofEpochMilli)

    fun rememberDeleted(med: MedId, at: Instant) {
        queries.rememberDeleted(med.value, at.toEpochMilli())
    }

    /**
     * The account has [newer] meds that can't be read, and [readable] ones, each with when it was edited. One that was readable before it
     * became newer can still arrive, and changes nothing.
     */
    fun changeNewer(newer: Map<MedId, Instant>, readable: Map<MedId, Instant> = emptyMap()) {
        queries.transaction {
            readable.forEach { (med, at) -> queries.forgetNewer(med.value, at.toEpochMilli()) }
            newer.forEach { (med, at) -> queries.rememberNewer(med.value, at.toEpochMilli()) }
        }
        this.newer.value = queries.newerMeds()
    }

    /** Only this entry: if it has changed again meanwhile, there is a newer one. */
    fun remove(unsent: Unsent) {
        queries.deleteUnsent(unsent.entry)
    }

    fun dose(id: DoseId): Dose? = queries.selectDose(id.med.value, id.planned.toString(), ::toDose).executeAsOneOrNull()

    private fun Membership.save() {
        queries.replaceMembership(
            user,
            since.toString(),
            if (isChoosing) 1 else 0,
            seen.meds?.toEpochMilli(),
            seen.doses?.toEpochMilli(),
            upToDateAt?.toEpochMilli(),
        )
    }
}

private fun SyncQueries.newerMeds() = selectNewer().executeAsList().mapTo(mutableSetOf(), ::MedId).toSet()
