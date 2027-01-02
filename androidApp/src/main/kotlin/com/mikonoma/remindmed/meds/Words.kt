package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.notes.DraftChange
import com.mikonoma.remindmed.reminder.Days
import com.mikonoma.remindmed.reminder.Schedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Where the texts come from: Android's resources, or the same file in tests. */
interface Texts {
    fun text(id: Int, vararg values: Any): String
    fun count(id: Int, count: Int): String
}

/** Says schedules and moments in plain words, in the user's date and time formats. */
class Words(
    private val texts: Texts,
    private val timeFormat: DateTimeFormatter,
    private val dayFormat: DateTimeFormatter,
    private val locale: Locale,
    private val today: LocalDate,
) {
    fun time(time: LocalTime): String = timeFormat.format(time).onOneLine()

    fun day(day: LocalDate): String = when (day) {
        today -> texts.text(R.string.day_today)
        today.minusDays(1) -> texts.text(R.string.day_yesterday)
        today.plusDays(1) -> texts.text(R.string.day_tomorrow)
        else -> dayFormat.format(day)
    }

    /** Such as "tomorrow at 08:00". */
    fun moment(moment: LocalDateTime) = texts.text(R.string.day_at_time, day(moment.toLocalDate()), time(moment.toLocalTime()))

    fun weekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, locale)

    /** Such as "21 days on, 7 days off at 08:00, 20:00". */
    fun schedule(schedule: Schedule): String {
        val times = schedule.times.map { it.time }.sorted().joinToString { time(it) }
        return listOfNotNull(
            texts.text(R.string.day_at_time, days(schedule.days), times),
            if (schedule.start > today) texts.text(R.string.from_day, day(schedule.start)) else null,
            schedule.end?.takeIf { it >= today }?.let { texts.text(R.string.until_day, day(it)) },
        ).joinToString(" · ")
    }

    /** Whether the med is paused or has ended, or otherwise when it rings [next]. */
    fun status(schedule: Schedule, next: LocalDateTime?): String {
        val end = schedule.end
        return when {
            end != null && end < today -> texts.text(R.string.ended, day(end))
            schedule.pausedUntil == Schedule.UNTIL_FURTHER_NOTICE -> texts.text(R.string.paused)
            schedule.isPaused(today) -> texts.text(R.string.paused_until, day(checkNotNull(schedule.pausedUntil)))
            next == null -> texts.text(R.string.no_doses_left)
            else -> texts.text(R.string.next_dose, moment(next))
        }
    }

    /** When a time of [schedule] rings next, and with which meds. */
    fun proposal(schedule: Schedule, proposal: Proposal?): String = when {
        proposal == null && schedule.pausedUntil == Schedule.UNTIL_FURTHER_NOTICE -> texts.text(R.string.paused)
        proposal == null -> texts.text(R.string.no_doses_left)
        proposal.with.isEmpty() -> texts.text(R.string.next_dose_alone, moment(proposal.rings))
        else -> texts.text(R.string.next_dose_with, moment(proposal.rings), proposal.with.joinToString())
    }

    /** Such as "08:00, 1 tablet → 08:00, 2 tablets". */
    fun change(change: DraftChange): String = when (change) {
        is DraftChange.Name -> texts.text(R.string.change_name, change.after)
        is DraftChange.TimeAdded -> texts.text(R.string.change_added, dose(change.after))
        is DraftChange.TimeChanged -> texts.text(R.string.change, dose(change.before), dose(change.after))
        is DraftChange.TimeRemoved -> texts.text(R.string.change_removed, dose(change.before))
        is DraftChange.OnDays -> change.before?.let { texts.text(R.string.change, days(it), days(change.after)) } ?: days(change.after)
        is DraftChange.End -> texts.text(R.string.change_end, end(change.before), end(change.after))
        is DraftChange.Alone -> texts.text(R.string.change_alone, "${change.waitMinutes}")
    }

    private fun dose(time: DraftTime) = listOf(time(time.time), time.amount.trim()).filter { it.isNotEmpty() }.joinToString()

    private fun end(day: LocalDate?) = day?.let { day(it) } ?: texts.text(R.string.no_last_day)

    private fun days(days: Days): String = when (days) {
        Days.Every -> texts.text(R.string.every_day)
        is Days.OfWeek -> days.days.sorted().joinToString { weekday(it) }
        is Days.Interval -> texts.text(R.string.every_n_days, "${days.every}")
        is Days.Cycle -> listOf(texts.count(R.plurals.days_on, days.on), texts.count(R.plurals.days_off, days.off)).joinToString()
    }
}

/** For a time: "8:00 PM" isn't broken before "PM". */
fun String.onOneLine() = replace(' ', '\u00A0')
