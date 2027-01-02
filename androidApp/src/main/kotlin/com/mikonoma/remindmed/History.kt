package com.mikonoma.remindmed

import com.mikonoma.remindmed.alarm.ReminderEngine
import com.mikonoma.remindmed.meds.DoseGroup
import com.mikonoma.remindmed.meds.Overview
import com.mikonoma.remindmed.meds.inGroups
import com.mikonoma.remindmed.store.HistoryStore
import com.mikonoma.remindmed.store.MedStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import java.time.LocalDate
import java.time.YearMonth

/** One month of the history, as it is [today]. */
data class HistoryMonth(
    val month: YearMonth,
    val today: LocalDate,
    /** The month of the first dose on record, or the present one. */
    val first: YearMonth,
    /** The days that have doses. In the present month that includes the coming ones. */
    val days: Map<LocalDate, List<DoseGroup>>,
    /** Whether there is anything to show at all, in this month or another. */
    val hasDoses: Boolean,
)

/** What became of the doses of every day. It only reads (history-calendar, design decision 1). */
class History(
    private val store: HistoryStore,
    private val engine: ReminderEngine,
    private val meds: StateFlow<MedStore?>,
    /** Also tells when to read again: there is a new one after everything that can change the record. */
    private val overview: Flow<Overview>,
    private val reading: CoroutineDispatcher = Dispatchers.IO,
) {
    /** [month], or the present one if it is null, kept up to date. */
    fun month(month: YearMonth?): Flow<HistoryMonth> = overview.mapNotNull { now -> meds.value?.let { read(month, now, it) } }.flowOn(reading)

    private fun read(wanted: YearMonth?, overview: Overview, meds: MedStore): HistoryMonth {
        val today = overview.day
        val present = YearMonth.from(today)
        val month = wanted ?: present
        val first = store.firstDay()
        // Today and what comes after it are in the overview, with what is still to come.
        val past = store.doses(month.atDay(1), minOf(month.plusMonths(1).atDay(1), maxOf(today, month.atDay(1))))
        val details = meds.detailsOf(past.map { it.id }, engine.state.value.schedules)
        val coming = if (month == present) (today.dayOfMonth..month.lengthOfMonth()).map(month::atDay) else emptyList()
        return HistoryMonth(
            month,
            today,
            first = minOf(first?.let(YearMonth::from) ?: present, present),
            days = past.groupBy { it.id.planned.toLocalDate() }
                .mapValues { (_, doses) -> doses.map { it.rings to overview.item(it, details[it.id]) }.inGroups() } +
                coming.associateWith(overview::dosesOn).filterValues { it.isNotEmpty() },
            hasDoses = first != null || overview.meds.isNotEmpty(),
        )
    }
}
