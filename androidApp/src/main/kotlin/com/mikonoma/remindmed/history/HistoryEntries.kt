package com.mikonoma.remindmed.history

import com.mikonoma.remindmed.HistoryMonth
import com.mikonoma.remindmed.meds.DoseItem
import com.mikonoma.remindmed.meds.DoseState
import java.time.LocalDate
import java.time.LocalTime

/** What the list of days shows, one after another. */
sealed interface HistoryEntry {
    data class Day(val date: LocalDate, val taken: Taken, val outcomes: List<Outcome>) : HistoryEntry

    /** Days that have no doses on record, from [first] to [last]. */
    data class Gap(val first: LocalDate, val last: LocalDate) : HistoryEntry
}

/** The meds of a day that all came to the same. */
data class Outcome(val state: DoseState, val meds: List<MedTimes>)

/** A med, and when its doses were planned. */
data class MedTimes(val name: String, val times: List<LocalTime>)

/** The latest day first, without the coming ones and those before the first dose on record. */
fun HistoryMonth.entries(): List<HistoryEntry> {
    val start = if (month == first) days.keys.minOrNull() ?: return emptyList() else month.atDay(1)
    val end = minOf(today, month.atEndOfMonth())
    return generateSequence(end) { it.minusDays(1) }.takeWhile { it >= start }.fold(emptyList()) { entries, date ->
        val doses = days[date]
        val last = entries.lastOrNull()
        when {
            doses != null -> entries + HistoryEntry.Day(date, doses.taken(), doses.flatMap { it.doses }.outcomes())
            last is HistoryEntry.Gap -> entries.dropLast(1) + last.copy(first = date)
            else -> entries + HistoryEntry.Gap(date, date)
        }
    }
}

/** What needs a look comes first, so that it isn't lost among what was taken. */
private val ORDER = listOf(DoseState.MISSED, DoseState.SKIPPED, DoseState.DUE, DoseState.WAITING, DoseState.UPCOMING, DoseState.TAKEN)

private fun List<DoseItem>.outcomes(): List<Outcome> {
    val byState = groupBy { it.state }
    return ORDER.mapNotNull { state ->
        byState[state]?.sortedBy { it.id.planned }?.groupBy { it.id.med to it.name }?.let { meds ->
            Outcome(state, meds.map { (med, doses) -> MedTimes(med.second, doses.map { it.id.planned.toLocalTime() }) })
        }
    }
}
