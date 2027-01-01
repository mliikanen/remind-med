package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.reminder.Days
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.Med
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

enum class DaysKind { EVERY_DAY, WEEKDAYS, INTERVAL, CYCLE }

@Serializable
data class DraftTime(
    @Serializable(LocalTimeSerializer::class) val time: LocalTime,
    val amount: String,
    val id: String = newId(),
    /** The note said how many times a day, but not when. Until the user changes the time, they are asked to check it. */
    val isChosenByApp: Boolean = false,
) {
    fun at(time: LocalTime) = copy(time = time, isChosenByApp = false)
}

/** What keeps a draft from being saved. */
enum class DraftProblem { NO_NAME, SAME_TIME_TWICE, NO_WEEKDAY, BAD_INTERVAL, BAD_CYCLE, ENDS_BEFORE_START }

/** What is wrong when days of this kind don't make sense. */
private val DaysKind.problem
    get() = when (this) {
        DaysKind.EVERY_DAY -> null
        DaysKind.WEEKDAYS -> DraftProblem.NO_WEEKDAY
        DaysKind.INTERVAL -> DraftProblem.BAD_INTERVAL
        DaysKind.CYCLE -> DraftProblem.BAD_CYCLE
    }

/** What the user has entered in the med form, valid or not. It can be saved, so that it is kept when Android ends the process. */
@Serializable
data class MedDraft(
    val id: String = newId(),
    val name: String = "",
    /** Kept exactly as entered. */
    val note: String = "",
    val times: List<DraftTime> = listOf(DraftTime(MORNING, "")),
    val kind: DaysKind = DaysKind.EVERY_DAY,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val interval: String = "2",
    val daysOn: String = "21",
    val daysOff: String = "7",
    @Serializable(LocalDateSerializer::class) val start: LocalDate,
    @Serializable(LocalDateSerializer::class) val end: LocalDate? = null,
    val isAlone: Boolean = false,
    val waitMinutes: Long = DEFAULT_WAIT,
    @Serializable(LocalDateSerializer::class) val pausedUntil: LocalDate? = null,
) {

    val problems: Set<DraftProblem>
        get() = buildSet {
            if (name.isBlank()) add(DraftProblem.NO_NAME)
            if (times.distinctBy { it.time }.size < times.size) add(DraftProblem.SAME_TIME_TWICE)
            if (days == null) kind.problem?.let(::add)
            if (end != null && end < start) add(DraftProblem.ENDS_BEFORE_START)
        }

    /** Null if they don't make sense yet. */
    val days: Days?
        get() = when (kind) {
            DaysKind.EVERY_DAY -> Days.Every

            DaysKind.WEEKDAYS -> weekdays.takeIf { it.isNotEmpty() }?.let { Days.OfWeek(it) }

            DaysKind.INTERVAL -> interval.toIntOrNull()?.takeIf { it in 2..LONGEST_INTERVAL }?.let { Days.Interval(it) }

            DaysKind.CYCLE -> (daysOn.toCycleLength() to daysOff.toCycleLength()).let { (on, off) ->
                if (on == null ||
                    off == null
                ) {
                    null
                } else {
                    Days.Cycle(on, off)
                }
            }
        }

    private fun String.toCycleLength() = toIntOrNull()?.takeIf { it in 1..LONGEST_INTERVAL }

    /** Adds a time a few hours after the last one, with its amount. */
    fun withAnotherTime(): MedDraft {
        val last = times.last()
        val taken = times.mapTo(mutableSetOf()) { it.time }
        // Every hour of the day, and if all are taken, every minute.
        val hours = (0L until HOURS_A_DAY).map { last.time.plusHours(HOURS_BETWEEN + it) }
        val minutes = (1L until MINUTES_A_DAY).map { last.time.plusMinutes(it) }
        val next = (hours + minutes).firstOrNull { it !in taken } ?: return this
        return copy(times = times + DraftTime(next, last.amount))
    }

    fun with(time: DraftTime) = copy(times = times.map { if (it.id == time.id) time else it })

    fun without(time: DraftTime) = copy(times = times.filter { it.id != time.id })

    fun toMed() = Med(MedId(id), name.trim(), times.associate { it.time to it.amount.trim() }, note = note)

    /** Only for a draft without [problems] in its days. */
    fun toSchedule() = Schedule(
        med = MedId(id),
        times = times.sortedBy { it.time }.map { DoseTime(it.id, it.time) },
        start = start,
        end = end,
        days = checkNotNull(days),
        pausedUntil = pausedUntil,
        waitAfter = if (isAlone) Duration.ofMinutes(waitMinutes) else null,
    )

    companion object {
        val WAITS = listOf(0L, 15L, 30L, 45L, 60L, 90L, 120L)
        private val MORNING = LocalTime.of(8, 0)
        private const val DEFAULT_WAIT = 30L
        private const val LONGEST_INTERVAL = 365
        private const val HOURS_BETWEEN = 4L
        private const val HOURS_A_DAY = 24L
        private const val MINUTES_A_DAY = 1440L

        fun of(med: Med, schedule: Schedule): MedDraft {
            val draft = MedDraft(
                id = med.id.value,
                name = med.name,
                note = med.note,
                times = schedule.times.map { DraftTime(it.time, med.amounts[it.time].orEmpty(), it.id) },
                start = schedule.start,
                end = schedule.end,
                isAlone = schedule.waitAfter != null,
                waitMinutes = schedule.waitAfter?.toMinutes() ?: DEFAULT_WAIT,
                pausedUntil = schedule.pausedUntil,
            )
            return when (val days = schedule.days) {
                Days.Every -> draft
                is Days.OfWeek -> draft.copy(kind = DaysKind.WEEKDAYS, weekdays = days.days)
                is Days.Interval -> draft.copy(kind = DaysKind.INTERVAL, interval = "${days.every}")
                is Days.Cycle -> draft.copy(kind = DaysKind.CYCLE, daysOn = "${days.on}", daysOff = "${days.off}")
            }
        }
    }
}

private fun newId() = UUID.randomUUID().toString()
