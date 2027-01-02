package com.mikonoma.remindmed.store

import app.cash.sqldelight.db.SqlDriver
import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Days
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.alarm.AlarmDatabase
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** What came from the account, and so isn't to be sent there. [older] are doses too old to be in the state. */
data class Received(val meds: Set<MedId> = emptySet(), val doses: Set<DoseId> = emptySet(), val older: List<Dose> = emptyList())

/** Keeps the [AlarmState], in storage that is readable before the phone is first unlocked. */
class AlarmStore(driver: SqlDriver) {
    private val database = AlarmDatabase(driver)
    private val queries = database.alarmQueries
    private var saved = AlarmState()

    /** The state with the doses planned from [since] on, and any older unanswered one. */
    fun load(since: LocalDateTime): AlarmState = queries.transactionWithResult {
        val phase = queries.selectPhase().executeAsOneOrNull()
        val times = queries.selectTimes { id, med, time, effectiveFrom ->
            med to DoseTime(id, LocalTime.parse(time), LocalDateTime.parse(effectiveFrom))
        }.executeAsList().groupBy({ it.first }, { it.second })
        val doses = queries.selectRecentDoses(since.toString(), ::toDose).executeAsList()
        AlarmState(
            schedules = queries.selectSchedules { med, revision, days, start, end, pausedUntil, waitAfter, editedAt ->
                Schedule(
                    MedId(med),
                    times[med].orEmpty(),
                    LocalDate.parse(start),
                    end?.let(LocalDate::parse),
                    days.toDays(),
                    pausedUntil?.let(LocalDate::parse),
                    waitAfter?.let(Duration::ofMillis),
                    revision,
                    Instant.ofEpochMilli(editedAt),
                )
            }.executeAsList(),
            doses = doses,
            phase = phase?.run { toPhase(kind, moment, length, lastPress, snoozed?.toDoseIds() ?: doses.unanswered()) } ?: Phase.Idle,
            missedReminders = phase?.missedReminders?.toInt() ?: 0,
            heldSince = phase?.heldSince?.let(Instant::ofEpochMilli),
        )
    }.also { saved = it }

    /** Every dose of [med] on record that was planned until [until], however old. */
    fun dosesOf(med: MedId, until: LocalDateTime): List<DoseId> =
        queries.selectPlannedUntil(med.value, until.toString()).executeAsList().map { doseId(med.value, it) }

    /**
     * Writes what differs from the state last loaded or saved. Doses older than that state stay as they are. While signed in, it also lists
     * what the account has to get, except what was [received] from there.
     */
    fun save(state: AlarmState, at: Instant = Instant.EPOCH, received: Received = Received()) {
        queries.transaction {
            listUnsent(state, at, received)
            saveSchedules(state.schedules)
            val doses = state.doses.mapTo(mutableSetOf()) { it.id }
            saved.doses.filter { it.id !in doses }.forEach { queries.deleteDose(it.id.med.value, it.id.planned.toString()) }
            (state.doses - saved.doses.toSet() + received.older.map { recorded(it.id)?.combinedWith(it) ?: it }).forEach {
                queries.replaceDose(
                    it.id.med.value,
                    it.id.planned.toString(),
                    it.status.name,
                    it.answeredAt?.toEpochMilli(),
                    it.rings.toString(),
                    it.waitAfter?.toMillis(),
                    it.waitFrom?.toEpochMilli(),
                    it.answeredZone?.id,
                )
            }
            savePhase(state.phase, state.missedReminders.toLong(), state.heldSince?.toEpochMilli())
        }
        saved = state
    }

    fun clear() {
        save(AlarmState())
        queries.deleteAllDoses()
    }

    /** However old it is. */
    fun recorded(dose: DoseId) = database.syncQueries.selectDose(dose.med.value, dose.planned.toString(), ::toDose).executeAsOneOrNull()

    fun deletedAt(med: MedId): Instant? = database.syncQueries.selectDeletedAt(med.value).executeAsOneOrNull()?.let(Instant::ofEpochMilli)

    private fun listUnsent(state: AlarmState, at: Instant, received: Received) {
        val before = saved.schedules.associateBy { it.med }
        val after = state.schedules.associateBy { it.med }
        for (med in before.keys + after.keys - received.meds) {
            val deletedAt = maxOf(at, before[med]?.editedAt?.plusMillis(1) ?: at)
            val editedAt = after[med]?.editedAt ?: deletedAt
            if (med !in after) database.syncQueries.rememberDeleted(med.value, deletedAt.toEpochMilli())
            if (editedAt != before[med]?.editedAt) database.syncQueries.list(med.value, "", editedAt.toEpochMilli())
        }
        val answers = saved.doses.associate { it.id to (it.status to it.answeredAt) }
        state.doses.filter { !it.isUnanswered && it.id !in received.doses && answers[it.id] != it.status to it.answeredAt }
            .forEach { database.syncQueries.list(it.id.med.value, it.id.planned.toString(), at.toEpochMilli()) }
    }

    private fun saveSchedules(schedules: List<Schedule>) {
        (saved.schedules - schedules.toSet()).forEach {
            queries.deleteSchedule(it.med.value)
            queries.deleteTimes(it.med.value)
        }
        (schedules - saved.schedules.toSet()).forEach { schedule ->
            val med = schedule.med.value
            queries.replaceSchedule(
                med,
                schedule.revision,
                schedule.days.toText(),
                schedule.start.toString(),
                schedule.end?.toString(),
                schedule.pausedUntil?.toString(),
                schedule.waitAfter?.toMillis(),
                schedule.editedAt.toEpochMilli(),
            )
            schedule.times.forEach { queries.insertTime(it.id, med, it.time.toString(), it.effectiveFrom.toString()) }
        }
    }

    private fun savePhase(phase: Phase, missed: Long, heldSince: Long?) {
        when (phase) {
            Phase.Idle -> queries.replacePhase(IDLE, null, null, null, missed, heldSince, null)

            Phase.Held -> queries.replacePhase(HELD, null, null, null, missed, heldSince, null)

            is Phase.Ringing -> queries.replacePhase(RINGING, phase.since.toEpochMilli(), null, null, missed, heldSince, null)

            is Phase.Paused -> queries.replacePhase(PAUSED, phase.until.toEpochMilli(), null, null, missed, heldSince, null)

            is Phase.Snoozed ->
                queries.replacePhase(
                    SNOOZED,
                    phase.until.toEpochMilli(),
                    phase.length.toMillis(),
                    phase.lastPress.toEpochMilli(),
                    missed,
                    heldSince,
                    phase.doses.joinToString("\n") { "${it.med.value} ${it.planned}" },
                )
        }
    }

    private fun toPhase(kind: String, moment: Long?, length: Long?, lastPress: Long?, snoozed: Set<DoseId>): Phase {
        if (kind == HELD) return Phase.Held
        val at = Instant.ofEpochMilli(moment ?: return Phase.Idle)
        return when (kind) {
            RINGING -> Phase.Ringing(at)
            PAUSED -> Phase.Paused(at)
            SNOOZED -> Phase.Snoozed(at, Duration.ofMillis(length ?: 0), lastPress?.let(Instant::ofEpochMilli) ?: at, snoozed)
            else -> Phase.Idle
        }
    }

    private companion object {
        const val IDLE = "idle"
        const val RINGING = "ringing"
        const val PAUSED = "paused"
        const val SNOOZED = "snoozed"
        const val HELD = "held"
    }
}

private fun String.toDoseIds() = lines().filter { it.isNotEmpty() }.mapTo(mutableSetOf()) { doseId(it.substringBeforeLast(' '), it.substringAfterLast(' ')) }

/** What a snooze from before it was saved is for. */
private fun List<Dose>.unanswered() = filter { it.isUnanswered }.mapTo(mutableSetOf()) { it.id }

internal fun toDose(
    med: String,
    planned: String,
    status: String,
    answeredAt: Long?,
    rings: String?,
    waitAfter: Long?,
    waitFrom: Long?,
    answeredZone: String?,
): Dose {
    val id = doseId(med, planned)
    return Dose(
        id,
        DoseStatus.valueOf(status),
        answeredAt?.let(Instant::ofEpochMilli),
        rings?.let(LocalDateTime::parse) ?: id.planned,
        waitAfter?.let(Duration::ofMillis),
        waitFrom?.let(Instant::ofEpochMilli),
        answeredZone?.toZone(),
    )
}

/** Null if this phone doesn't know a time zone of that name. */
internal fun String.toZone(): ZoneId? = try {
    ZoneId.of(this)
} catch (_: DateTimeException) {
    null
}

internal fun doseId(med: String, planned: String) = DoseId(MedId(med), LocalDateTime.parse(planned))

// Days as one short text: "every", "week 1 3 5" (from Monday), "interval 2" or "cycle 21 7".
internal fun Days.toText() = when (this) {
    Days.Every -> "every"
    is Days.OfWeek -> "week " + days.sorted().joinToString(" ") { "${it.value}" }
    is Days.Interval -> "interval $every"
    is Days.Cycle -> "cycle $on $off"
}

internal fun String.toDays(): Days {
    val words = split(" ")
    val numbers = words.drop(1).map(String::toInt)
    return when (words.first()) {
        "every" -> Days.Every
        "week" -> Days.OfWeek(numbers.mapTo(mutableSetOf(), DayOfWeek::of))
        "interval" -> Days.Interval(numbers.single())
        "cycle" -> Days.Cycle(numbers.first(), numbers.last())
        else -> error("unknown days: $this")
    }
}
