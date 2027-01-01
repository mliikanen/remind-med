package com.mikonoma.remindmed.reminder

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** How far back doses that came due while the app couldn't run are still found. */
private const val DAYS_BACK = 31L

/**
 * Works out which doses the [schedules] bring, and when they ring. Nothing is planned ahead or stored (design decision 2). Doses already
 * [recorded] don't come again, but keep their groups together, also when their med was changed or deleted since.
 */
class Plan(private val schedules: List<Schedule>, private val groupWindow: Duration, private val zone: ZoneId, recorded: List<Dose> = emptyList()) {
    private val known = recorded.mapTo(mutableSetOf()) { it.id }
    private val groupedBefore = recorded.filter { it.waitAfter == null }.groupBy { it.id.planned.toLocalDate() }

    /** The doses still to come on [day] in the order they ring. Groups don't cross midnight, so a day's groups depend on nothing else. */
    fun of(day: LocalDate): List<PlannedDose> {
        val (alone, grouped) = schedules.filter { it.isOn(day) }.flatMap { it.dosesOn(day) }.partition { it.waitAfter != null }
        return (alone.map { PlannedDose(it.id, it.id.planned, it.waitAfter) } + group(grouped, groupedBefore[day].orEmpty()))
            .sortedWith(compareBy({ it.rings.at(zone) }, { it.id.planned.at(zone) }))
    }

    /** Doses that have come due by [now]. */
    fun due(now: Instant): List<PlannedDose> {
        val today = now.atZone(zone).toLocalDate()
        return (DAYS_BACK downTo 0).flatMap { of(today.minusDays(it)) }.filter { it.rings.at(zone) <= now }
    }

    /** The first doses to ring after [now], of all meds or [only] one. They all ring at the same time. */
    fun next(now: Instant, only: MedId? = null): List<PlannedDose> {
        val wanted = schedules.filter { only == null || it.med == only }
        var day = now.atZone(zone).toLocalDate()
        while (true) {
            day = wanted.mapNotNull { it.nextDay(day) }.minOrNull() ?: return emptyList()
            val upcoming = of(day).filter { (only == null || it.id.med == only) && it.rings.at(zone) > now }
            if (upcoming.isNotEmpty()) return upcoming.filter { it.rings == upcoming.first().rings }
            day = day.plusDays(1)
        }
    }

    private fun Schedule.dosesOn(day: LocalDate) = times
        .filter { day.atTime(it.time) >= it.effectiveFrom }
        .map { Candidate(DoseId(med, day.atTime(it.time)), it.effectiveFrom, waitAfter) }
        .filter { it.id !in known }

    /** Gives each of [doses] its group, in real time: daylight saving can change the order of local times, and how far they are apart. Those of [before] have rung, which settles when their groups started. */
    private fun group(doses: List<Candidate>, before: List<Dose>): List<PlannedDose> {
        var start: LocalDateTime? = null
        val meds = mutableSetOf<MedId>()
        fun ringAt(rings: LocalDateTime, med: MedId) {
            if (rings != start) meds.clear()
            start = rings
            meds += med
        }

        val all = before.map { it.id.planned to it } + doses.map { it.id.planned to it }
        return all.sortedBy { it.first.at(zone) }.mapNotNull { (planned, dose) ->
            if (dose is Candidate) {
                val rings = start?.takeIf { dose.joins(it, meds) } ?: planned
                ringAt(rings, dose.id.med)
                PlannedDose(dose.id, rings, null)
            } else {
                // One that rang with an earlier group doesn't end the group that a dose added since has started.
                (dose as Dose).takeUnless { rang -> start?.let { it.at(zone) > rang.rings.at(zone) } == true }?.run { ringAt(rings, id.med) }
                null
            }
        }
    }

    /** A dose added after the group rang rings at its own time. Two doses of one med never ring as one: the second would replace the first. */
    private fun Candidate.joins(start: LocalDateTime, meds: Set<MedId>) =
        Duration.between(start.at(zone), id.planned.at(zone)) <= groupWindow && effectiveFrom <= start && id.med !in meds

    private class Candidate(val id: DoseId, val effectiveFrom: LocalDateTime, val waitAfter: Duration?)
}

/** In [zone]. A time that daylight saving skips moves forward, and one it repeats counts once. */
fun LocalDateTime.at(zone: ZoneId): Instant = atZone(zone).toInstant()

fun Instant.local(zone: ZoneId): LocalDateTime = LocalDateTime.ofInstant(this, zone)
