package com.mikonoma.remindmed.reminder

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** How far back doses that came due while the app couldn't run are still found. */
private const val DAYS_BACK = 31L

/** Works out which doses the [schedules] bring, and when they ring. Nothing is planned ahead or stored (design decision 2). */
class Plan(private val schedules: List<Schedule>, private val groupWindow: Duration, private val zone: ZoneId) {

    /** All doses of [day] in the order they ring. Groups don't cross midnight, so a day's groups depend on nothing else. */
    fun of(day: LocalDate): List<PlannedDose> {
        val (alone, grouped) = schedules.filter { it.isOn(day) }.flatMap { it.dosesOn(day) }.partition { it.waitAfter != null }
        return (alone.map { PlannedDose(it.id, it.id.planned, it.waitAfter) } + group(grouped.sortedBy { it.id.planned }))
            .sortedWith(compareBy({ it.rings }, { it.id.planned }))
    }

    /** Doses that have come due by [now]. */
    fun due(now: Instant): List<PlannedDose> {
        val today = now.atZone(zone).toLocalDate()
        return (DAYS_BACK downTo 0).flatMap { of(today.minusDays(it)) }.filter { it.rings.at(zone) <= now }
    }

    /** The first doses to ring after [now], leaving out [known] ones, of all meds or [only] one. They all ring at the same time. */
    fun next(now: Instant, known: Set<DoseId>, only: MedId? = null): List<PlannedDose> {
        val wanted = schedules.filter { only == null || it.med == only }
        var day = now.atZone(zone).toLocalDate()
        while (true) {
            day = wanted.mapNotNull { it.nextDay(day) }.minOrNull() ?: return emptyList()
            val upcoming = of(day).filter { (only == null || it.id.med == only) && it.id !in known && it.rings.at(zone) > now }
            if (upcoming.isNotEmpty()) return upcoming.filter { it.rings == upcoming.first().rings }
            day = day.plusDays(1)
        }
    }

    private fun Schedule.dosesOn(day: LocalDate) = times
        .filter { day.atTime(it.time).at(zone) >= it.effectiveFrom }
        .map { Candidate(DoseId(med, day.atTime(it.time)), it.effectiveFrom, waitAfter) }

    private fun group(doses: List<Candidate>): List<PlannedDose> {
        var start: LocalDateTime? = null
        val meds = mutableSetOf<MedId>()
        return doses.map { dose ->
            val opened = start
            val joins = opened != null &&
                Duration.between(opened, dose.id.planned) <= groupWindow &&
                // A dose added after the group rang rings at its own time.
                dose.effectiveFrom <= opened.at(zone) &&
                // Two doses of one med never ring as one: the second would replace the first.
                dose.id.med !in meds
            val rings = if (joins) opened else dose.id.planned
            if (!joins) meds.clear()
            meds += dose.id.med
            start = rings
            PlannedDose(dose.id, rings, null)
        }
    }

    private class Candidate(val id: DoseId, val effectiveFrom: Instant, val waitAfter: Duration?)
}

/** In [zone]. A time that daylight saving skips moves forward, and one it repeats counts once. */
fun LocalDateTime.at(zone: ZoneId): Instant = atZone(zone).toInstant()
