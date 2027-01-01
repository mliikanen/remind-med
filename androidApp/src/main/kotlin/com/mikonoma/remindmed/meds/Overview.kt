package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.reminder.AlarmState
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Plan
import com.mikonoma.remindmed.reminder.PlannedDose
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.Med
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

enum class DoseState { UPCOMING, DUE, WAITING, TAKEN, SKIPPED, MISSED }

data class DoseItem(val id: DoseId, val name: String, val amount: String, val state: DoseState)

/** Doses that ring together at [rings]. */
data class DoseGroup(val rings: LocalDateTime, val doses: List<DoseItem>)

data class MedItem(val med: Med, val schedule: Schedule, val next: LocalDateTime?)

/** When a time in the form would ring, and together with which meds. */
data class Proposal(val rings: LocalDateTime, val with: List<String>)

/** What the Today and Meds screens show, and what the med form needs to know of the other meds. */
class Overview(
    private val state: AlarmState,
    meds: List<Med>,
    details: Map<DoseId, DoseDetails>,
    private val groupWindow: Duration,
    private val now: Instant,
    private val zone: ZoneId,
) {
    private val medsById = meds.associateBy { it.id }
    private val known = state.doses.mapTo(mutableSetOf()) { it.id }
    private val plan = Plan(state.schedules, groupWindow, zone)
    private val day = now.atZone(zone).toLocalDate()

    val today: List<DoseGroup> = run {
        val recorded = state.doses.filter { it.id.planned.toLocalDate() == day }.map { dose ->
            val itsState = when (dose.status) {
                DoseStatus.UNANSWERED -> if (dose.id in state.waiting.doses) DoseState.WAITING else DoseState.DUE
                DoseStatus.TAKEN -> DoseState.TAKEN
                DoseStatus.SKIPPED -> DoseState.SKIPPED
                DoseStatus.MISSED -> DoseState.MISSED
            }
            dose.rings to DoseItem(dose.id, details[dose.id]?.name.orEmpty(), details[dose.id]?.amount.orEmpty(), itsState)
        }
        val upcoming = plan.of(day).filter { it.id !in known }.map {
            it.rings to DoseItem(it.id, name(it.id.med), medsById[it.id.med]?.amounts?.get(it.id.planned.toLocalTime()).orEmpty(), DoseState.UPCOMING)
        }
        (recorded + upcoming).groupBy({ it.first }, { it.second }).toSortedMap()
            .map { (rings, doses) -> DoseGroup(rings, doses.sortedWith(compareBy({ it.id.planned }, { it.name }))) }
    }

    /** When the next reminder rings that isn't due yet. */
    val next: LocalDateTime? = plan.next(now, known).firstOrNull()?.rings

    val meds: List<MedItem> = meds.mapNotNull { med ->
        state.schedules.find { it.med == med.id }?.let { MedItem(med, it, plan.next(now, known, med.id).firstOrNull()?.rings) }
    }

    /** For each time of [draft], by its ID, when it would ring next if it was saved now. */
    fun proposals(draft: Schedule): Map<String, Proposal> {
        val old = state.schedules.find { it.med == draft.med }
        val edited = draft.replacing(old, state.doses, now, zone)
        val plan = Plan(state.schedules.filter { it.med != draft.med } + edited, groupWindow, zone)
        // The first two days it is taken on hold the next dose of every time: today's that are still to come, and a whole day.
        val firstDay = edited.nextDay(day) ?: return emptyMap()
        val days = listOfNotNull(firstDay, edited.nextDay(firstDay.plusDays(1)))
        val doses = days.flatMap { plan.of(it) }
        return buildMap {
            for (time in edited.times) {
                val next = doses.firstOrNull { it.id.med == draft.med && it.id.planned.toLocalTime() == time.time && it.id !in known } ?: continue
                put(time.id, Proposal(next.rings, doses.filter { it.ringsWith(next) }.map { name(it.id.med) }.sorted()))
            }
        }
    }

    private fun PlannedDose.ringsWith(other: PlannedDose) = rings == other.rings && id.med != other.id.med && waitAfter == null && other.waitAfter == null

    private fun name(med: MedId) = medsById[med]?.name.orEmpty()
}
