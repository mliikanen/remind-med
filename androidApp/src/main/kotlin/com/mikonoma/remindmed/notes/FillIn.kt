package com.mikonoma.remindmed.notes

import com.mikonoma.noteparser.DoseAt
import com.mikonoma.noteparser.SuggestedDays
import com.mikonoma.noteparser.SuggestedDose
import com.mikonoma.noteparser.SuggestedDoses
import com.mikonoma.noteparser.Suggestion
import com.mikonoma.remindmed.meds.DaysKind
import com.mikonoma.remindmed.meds.DraftTime
import com.mikonoma.remindmed.meds.MedDraft
import com.mikonoma.remindmed.reminder.Days
import java.time.LocalDate
import java.time.LocalTime

/** When the app reminds if a note only says how many times a day. */
private val TIMES_A_DAY = listOf("08:00", "08:00 20:00", "08:00 14:00 20:00", "08:00 12:00 16:00 20:00").map { it.split(" ").map(LocalTime::parse) }
private const val MINUTES_AWAKE = 14 * 60
private const val QUARTER = 15

/** When the app reminds about a part of the day, and between which times a med already taken then is left as it is. */
private enum class Part(time: String, from: String, until: String) {
    MORNING("08:00", "04:00", "11:00"),
    NOON("12:00", "11:00", "14:00"),
    AFTERNOON("16:00", "13:00", "18:00"),
    EVENING("20:00", "17:00", "23:59"),
    BEDTIME("22:00", "20:00", "23:59"),
    ;

    val time: LocalTime = LocalTime.parse(time)
    val range = LocalTime.parse(from)..LocalTime.parse(until)
}

private val DoseAt.PartOfDay.part
    get() = when (this) {
        DoseAt.PartOfDay.MORNING -> Part.MORNING
        DoseAt.PartOfDay.NOON -> Part.NOON
        DoseAt.PartOfDay.AFTERNOON -> Part.AFTERNOON
        DoseAt.PartOfDay.EVENING -> Part.EVENING
        DoseAt.PartOfDay.BEDTIME -> Part.BEDTIME
    }

/**
 * The draft with what its note says, and the rest as it was. [hasOwnTimes] is false for a new med whose time is still the form's default,
 * which the user hasn't chosen. Null if it would be taken twice at the same time, as in "8:00 and in the morning".
 */
fun MedDraft.filledIn(suggestion: Suggestion.Schedule, today: LocalDate, hasOwnTimes: Boolean): MedDraft? {
    val own = if (hasOwnTimes) times else emptyList()
    val filled = when (val doses = suggestion.doses) {
        is SuggestedDoses.AtTimes -> own.at(doses.doses)
        is SuggestedDoses.TimesADay -> own.timesADay(doses.count, doses.amount)
    }
    if (filled.distinctBy { it.time }.size < filled.size) return null
    val onlyAmount = times.map { it.amount }.distinct().singleOrNull().orEmpty()
    return copy(
        name = name.ifBlank { suggestion.name.orEmpty() },
        times = filled.map { if (it.amount.isBlank()) it.copy(amount = onlyAmount) else it },
        end = suggestion.forDays?.let { endAfter(it, today) } ?: end,
        isAlone = isAlone || suggestion.apart != null,
        waitMinutes = suggestion.apart?.waitMinutes?.toLong() ?: waitMinutes,
    ).on(suggestion.days)
}

/** Times that were filled in have other IDs, so they aren't the form's default any more, even if the clock time is the same. */
fun MedDraft.hasOtherTimesThan(original: MedDraft?): Boolean = times.map { it.id to it.time } != original?.times?.map { it.id to it.time }

private fun List<DraftTime>.at(doses: List<SuggestedDose>): List<DraftTime> {
    val free = toMutableList()
    val clocks = doses.mapNotNull { (it.at as? DoseAt.Clock)?.time }
    val parts = doses.mapNotNull { (it.at as? DoseAt.PartOfDay)?.part }

    // The parts overlap, so a time that suits two of them goes to the one that the others leave it to.
    fun suits(time: LocalTime, part: Part) =
        time in part.range && time !in clocks && parts.all { it == part || (it < part && it.time < time) || (it > part && it.time > time) }
    val times = doses.map { dose ->
        val kept = when (val at = dose.at) {
            is DoseAt.Clock -> free.find { it.time == at.time }
            is DoseAt.PartOfDay -> free.find { suits(it.time, at.part) }
        }
        if (kept != null) free -= kept
        kept?.with(dose.amount) ?: DraftTime(dose.time, dose.amount.orEmpty())
    }
    return moving(times)
}

private val SuggestedDose.time
    get() = when (val at = at) {
        is DoseAt.Clock -> at.time
        is DoseAt.PartOfDay -> at.part.time
    }

private fun List<DraftTime>.timesADay(count: Int, amount: String?): List<DraftTime> {
    if (size == count) return map { it.with(amount) }
    return moving(spread(count).map { time -> find { it.time == time }?.with(amount) ?: DraftTime(time, amount.orEmpty(), isChosenByApp = true) })
}

/** With as many times as before, a new time is an old one that moved. So it keeps its ID, and today's dose isn't asked for twice. */
private fun List<DraftTime>.moving(times: List<DraftTime>): List<DraftTime> {
    if (times.size != size) return times
    val moved = filter { old -> times.none { it.id == old.id } }.sortedBy { it.time }
    val new = times.filter { time -> none { it.id == time.id } }.sortedBy { it.time }
    val ids = new.zip(moved).associate { (time, old) -> time.id to old }
    return times.map { time -> ids[time.id]?.let { time.copy(id = it.id, amount = time.amount.ifBlank { it.amount }) } ?: time }
}

private fun DraftTime.with(amount: String?) = if (amount == null) this else copy(amount = amount)

/** More often than the table says, evenly from the first time to 22:00, on quarters of an hour. */
private fun spread(count: Int): List<LocalTime> = TIMES_A_DAY.getOrNull(count - 1)
    ?: List(count) { Part.MORNING.time.plusMinutes((it * MINUTES_AWAKE / QUARTER / (count - 1) * QUARTER).toLong()) }

/** An end that already is that many days into the course stays. */
private fun MedDraft.endAfter(days: Int, today: LocalDate): LocalDate {
    val fromStart = start.plusDays(days - 1L)
    return if (end == fromStart) fromStart else maxOf(start, today).plusDays(days - 1L)
}

private fun MedDraft.on(days: SuggestedDays?): MedDraft = when (days) {
    null -> this
    SuggestedDays.Every -> copy(kind = DaysKind.EVERY_DAY)
    is SuggestedDays.OfWeek -> copy(kind = DaysKind.WEEKDAYS, weekdays = days.days)
    is SuggestedDays.Interval -> copy(kind = DaysKind.INTERVAL, interval = "${days.days}")
    is SuggestedDays.Cycle -> copy(kind = DaysKind.CYCLE, daysOn = "${days.on}", daysOff = "${days.off}")
}

/** Something that filling in changed, for the user to check. */
sealed interface DraftChange {
    data class Name(val after: String) : DraftChange

    data class TimeAdded(val after: DraftTime) : DraftChange

    data class TimeChanged(val before: DraftTime, val after: DraftTime) : DraftChange

    data class TimeRemoved(val before: DraftTime) : DraftChange

    /** [before] is null if the days made no sense yet. */
    data class OnDays(val before: Days?, val after: Days) : DraftChange

    data class End(val before: LocalDate?, val after: LocalDate?) : DraftChange

    /** Taken on its own now, or with another wait. */
    data class Alone(val waitMinutes: Long) : DraftChange
}

/** What is different in this draft than in the one [before]. Without own times, the time it had was only the form's default. */
fun MedDraft.changesFrom(before: MedDraft, hadOwnTimes: Boolean): List<DraftChange> = buildList {
    if (name != before.name) add(DraftChange.Name(name))
    for (time in times.sortedBy { it.time }) {
        val old = before.times.find { it.id == time.id }
        when {
            old == null -> add(DraftChange.TimeAdded(time))
            old.time != time.time || old.amount != time.amount -> add(DraftChange.TimeChanged(old, time))
        }
    }
    if (hadOwnTimes) before.times.filter { old -> times.none { it.id == old.id } }.forEach { add(DraftChange.TimeRemoved(it)) }
    val after = days
    if (after != null && after != before.days) add(DraftChange.OnDays(before.days, after))
    if (end != before.end) add(DraftChange.End(before.end, end))
    if (isAlone && (!before.isAlone || waitMinutes != before.waitMinutes)) add(DraftChange.Alone(waitMinutes))
}
