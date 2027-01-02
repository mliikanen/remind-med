package com.mikonoma.remindmed.reminder

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** On which days a med is taken, counted from its start date. */
sealed interface Days {
    /** After how many days the pattern repeats. */
    val period: Int

    /** [day] is never before [start]. */
    fun includes(day: LocalDate, start: LocalDate): Boolean

    data object Every : Days {
        override val period = 1

        override fun includes(day: LocalDate, start: LocalDate) = true
    }

    data class OfWeek(val days: Set<DayOfWeek>) : Days {
        override val period = DayOfWeek.entries.size

        override fun includes(day: LocalDate, start: LocalDate) = day.dayOfWeek in days
    }

    data class Interval(val every: Int) : Days {
        override val period = every

        override fun includes(day: LocalDate, start: LocalDate) = start.daysUntil(day) % every == 0L
    }

    data class Cycle(val on: Int, val off: Int) : Days {
        override val period = on + off

        override fun includes(day: LocalDate, start: LocalDate) = start.daysUntil(day) % period < on
    }
}

private fun LocalDate.daysUntil(day: LocalDate) = ChronoUnit.DAYS.between(this, day)

/**
 * One time of day. [id] stays when the user moves it. Nothing planned before [effectiveFrom] comes due, so that an edit never
 * asks for a dose in the past. It is a local time like the doses, so that it means the same in another time zone.
 */
data class DoseTime(val id: String, val time: LocalTime, val effectiveFrom: LocalDateTime = LocalDateTime.MIN)

/** When a med is taken. Holds no name or amount, because it is readable before the phone is first unlocked. */
data class Schedule(
    val med: MedId,
    val times: List<DoseTime>,
    val start: LocalDate,
    val end: LocalDate? = null,
    val days: Days = Days.Every,
    /** The first day after a pause, or [UNTIL_FURTHER_NOTICE]. Kept when the pause is over, so that its days don't come due later. */
    val pausedUntil: LocalDate? = null,
    /** How long other meds wait after this one, which is then taken on its own. Null for a med that is grouped with others. */
    val waitAfter: Duration? = null,
    /** Which saved name and amounts belong to this schedule. They are in another store, so this is what ties them together. */
    val revision: String = "",
    /** When the user last changed it, or the med it belongs to. Between phones, the later edit counts. */
    val editedAt: Instant = Instant.EPOCH,
) {
    fun isPaused(today: LocalDate) = pausedUntil != null && pausedUntil > today

    /** Whether it is taken on [day], unless an edit that day says otherwise. */
    fun isOn(day: LocalDate) = day >= firstDay && (end == null || day <= end) && days.includes(day, start)

    /** The first day from [from] on which it is taken. */
    fun nextDay(from: LocalDate): LocalDate? {
        if (pausedUntil == UNTIL_FURTHER_NOTICE) return null
        val first = maxOf(from, firstDay)
        return (0L until days.period).map { first.plusDays(it) }.firstOrNull(::isOn)
    }

    private val firstDay get() = if (pausedUntil != null && pausedUntil > start) pausedUntil else start

    /** This schedule in place of [old], from [now] on. [doses] are those that have come due. */
    fun replacing(old: Schedule?, doses: List<Dose>, now: LocalDateTime): Schedule {
        val today = now.toLocalDate()
        val known = doses.mapTo(mutableSetOf()) { it.id }
        val isOnSameDays = old != null && copy(times = old.times, revision = old.revision, editedAt = old.editedAt) == old
        return copy(
            times = times.map { time ->
                val before = old?.times?.find { it.id == time.id }
                val cameDueToday = before != null && before.time != time.time && DoseId(med, today.atTime(before.time)) in known
                time.copy(
                    effectiveFrom = when {
                        cameDueToday -> today.plusDays(1).atStartOfDay()
                        before == null -> now
                        before.effectiveFrom > now || (isOnSameDays && before.time == time.time) -> before.effectiveFrom
                        else -> now
                    },
                )
            },
        )
    }

    /** Edited at [now], or right after the version before if that came from a phone whose clock is ahead. */
    fun editedAt(now: Instant, before: Schedule?) = copy(editedAt = maxOf(now, before?.editedAt?.plusMillis(1) ?: now))

    fun resumed(now: LocalDateTime) = copy(pausedUntil = null, times = times.map { it.copy(effectiveFrom = maxOf(now, it.effectiveFrom)) })

    /** Without the doses planned before [moment]. */
    fun notBefore(moment: LocalDateTime) = copy(times = times.map { it.copy(effectiveFrom = maxOf(moment, it.effectiveFrom)) })

    /** Brings back to [now] what was set while the clock was ahead. */
    fun corrected(now: LocalDateTime) =
        if (times.none { it.isFromWrongClock(now) }) this else copy(times = times.map { if (it.isFromWrongClock(now)) it.copy(effectiveFrom = now) else it })

    /** Only a moved time starts later than it was edited: at the start of a day, which travel to the west can put two days ahead. */
    private fun DoseTime.isFromWrongClock(now: LocalDateTime) = effectiveFrom > now &&
        (effectiveFrom.toLocalTime() != LocalTime.MIDNIGHT || effectiveFrom > now.toLocalDate().plusDays(2).atStartOfDay())

    companion object {
        val UNTIL_FURTHER_NOTICE: LocalDate = LocalDate.of(9999, 12, 31)
    }
}

/** A dose that is due at some time, and when its reminder rings: for a grouped dose that can be earlier. */
data class PlannedDose(val id: DoseId, val rings: LocalDateTime, val waitAfter: Duration?)
