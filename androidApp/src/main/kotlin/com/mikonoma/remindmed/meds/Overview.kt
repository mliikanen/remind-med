package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Plan
import com.mikonoma.remindmed.reminder.PlannedDose
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.at
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.Med
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class DoseState { UPCOMING, DUE, WAITING, TAKEN, SKIPPED, MISSED }

data class DoseItem(
    val id: DoseId,
    val name: String,
    val amount: String,
    val state: DoseState,
    /** When the user answered it, by the clock of the phone where that was. */
    val answered: LocalDateTime? = null,
)

/** Doses that ring together at [rings]. */
data class DoseGroup(val rings: LocalDateTime, val doses: List<DoseItem>)

/** Groups doses by when they ring. */
fun List<Pair<LocalDateTime, DoseItem>>.inGroups(): List<DoseGroup> = groupBy({ it.first }, { it.second }).toSortedMap()
    .map { (rings, doses) -> DoseGroup(rings, doses.sortedWith(compareBy({ it.id.planned }, { it.name }))) }

/** With [needsUpdate] the account has a newer version of it, which this version of the app can't read. So it can't be changed here. */
data class MedItem(val med: Med, val schedule: Schedule, val next: LocalDateTime?, val needsUpdate: Boolean = false)

/** When a time in the form would ring, and together with which meds. */
data class Proposal(val rings: LocalDateTime, val with: List<String>)

/** What the Today and Meds screens show, and what the med form needs to know of the other meds. */
class Overview(
    private val state: AlarmState,
    meds: List<Med>,
    private val details: Map<DoseId, DoseDetails>,
    private val groupWindow: Duration,
    private val now: Instant,
    private val zone: ZoneId,
    newerMeds: Set<MedId> = emptySet(),
) {
    private val medsById = meds.associateBy { it.id }
    private val plan = Plan(state.schedules, groupWindow, zone, state.doses)

    /** The day it is now. */
    val day: LocalDate = now.atZone(zone).toLocalDate()

    val today: List<DoseGroup> = dosesOn(day)

    /** What is on record for [day], which is today or later, and what is still to come. */
    fun dosesOn(day: LocalDate): List<DoseGroup> {
        val recorded = state.doses.filter { it.id.planned.toLocalDate() == day }.map { it.rings to item(it, details[it.id]) }
        val upcoming = plan.of(day).map {
            it.rings to DoseItem(it.id, name(it.id.med), medsById[it.id.med]?.amounts?.get(it.id.planned.toLocalTime()).orEmpty(), DoseState.UPCOMING)
        }
        return (recorded + upcoming).inGroups()
    }

    /** A [dose] on record, which was called [details]. */
    fun item(dose: Dose, details: DoseDetails?): DoseItem {
        val itsState = when (dose.status) {
            DoseStatus.UNANSWERED -> if (dose.id in state.waiting.doses) DoseState.WAITING else DoseState.DUE
            DoseStatus.TAKEN -> DoseState.TAKEN
            DoseStatus.SKIPPED -> DoseState.SKIPPED
            DoseStatus.MISSED -> DoseState.MISSED
        }
        return DoseItem(dose.id, details?.name.orEmpty(), details?.amount.orEmpty(), itsState, dose.answeredAt?.local(dose.answeredZone ?: zone))
    }

    /** When the next reminder rings that isn't due yet. */
    val next: LocalDateTime? = nextOf(null)

    val meds: List<MedItem> = meds.mapNotNull { med ->
        state.schedules.find { it.med == med.id }?.let { MedItem(med, it, nextOf(med.id), med.id in newerMeds) }
    }

    /** For each time of [draft], by its ID, when it would ring next if it was saved now. */
    fun proposals(draft: Schedule): Map<String, Proposal> {
        val old = state.schedules.find { it.med == draft.med }
        val edited = draft.replacing(old, state.doses, now.local(zone))
        val plan = Plan(state.schedules.filter { it.med != draft.med } + edited, groupWindow, zone, state.doses)
        // The first two days it is taken on hold the next dose of every time: today's that are still to come, and a whole day.
        val firstDay = edited.nextDay(day) ?: return emptyMap()
        val days = listOfNotNull(firstDay, edited.nextDay(firstDay.plusDays(1)))
        val doses = days.flatMap { plan.of(it) }
        return buildMap {
            for (time in edited.times) {
                val next = doses.firstOrNull { it.id.med == draft.med && it.id.planned.toLocalTime() == time.time } ?: continue
                val with = doses.filter { it.ringsWith(next) }.map { it.id.med } + heldWith(next)
                put(time.id, Proposal(next.ringTime(), with.distinct().map(::name).sorted()))
            }
        }
    }

    /** The next time anything rings that isn't due yet, or [med]. Doses that are being held back ring when their wait ends. */
    private fun nextOf(med: MedId?): LocalDateTime? {
        val held = state.waiting.until?.takeIf { med == null || state.waiting.doses.any { it.med == med } }?.local(zone)
        return listOfNotNull(held, plan.next(now, med).firstOrNull()?.ringTime()).minByOrNull { it.at(zone) }
    }

    /** When it will ring, which is later than planned if a wait is still running then. */
    private fun PlannedDose.ringTime(): LocalDateTime = state.waitEnd?.takeIf { it > rings.at(zone) }?.local(zone) ?: rings

    private fun PlannedDose.ringsWith(other: PlannedDose) =
        ringTime() == other.ringTime() && id.med != other.id.med && waitAfter == null && other.waitAfter == null

    /** Meds already due that ring with [dose] when the wait ends. */
    private fun heldWith(dose: PlannedDose): List<MedId> = if (dose.waitAfter != null || dose.ringTime() == dose.rings) {
        emptyList()
    } else {
        state.unanswered.filter { it.waitAfter == null && it.id.med != dose.id.med }.map { it.id.med }
    }

    private fun name(med: MedId) = medsById[med]?.name.orEmpty()
}
