package com.mikonoma.remindmed.reminder

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// What the user changes about schedules. Reconcile before each of these, so that nothing due by now is lost, and afterwards.

/** Adds [schedule], or replaces the one of the same med. */
fun ReminderRules.save(state: AlarmState, schedule: Schedule, now: Instant, zone: ZoneId, deletedAt: Instant? = null): AlarmState {
    val old = state.schedules.find { it.med == schedule.med }
    return state.copy(
        schedules = state.schedules.filter { it.med != schedule.med } +
            schedule.replacing(old, state.doses, now.local(zone)).editedAt(now, listOfNotNull(old?.editedAt, deletedAt).maxOrNull()),
    )
}

/** Pauses [med] until the start of [until]. Like [delete], this ends its ringing dose as skipped. */
fun ReminderRules.pause(state: AlarmState, med: MedId, until: LocalDate, now: Instant, zone: ZoneId): AlarmState =
    skipDue(state, med, now, zone).change(med, now) { it.copy(pausedUntil = until) }

fun ReminderRules.resume(state: AlarmState, med: MedId, now: Instant, zone: ZoneId): AlarmState = state.change(med, now) { it.resumed(now.local(zone)) }

fun ReminderRules.delete(state: AlarmState, med: MedId, now: Instant, zone: ZoneId): AlarmState =
    skipDue(state, med, now, zone).let { it.copy(schedules = it.schedules.filter { schedule -> schedule.med != med }) }

private fun ReminderRules.skipDue(state: AlarmState, med: MedId, now: Instant, zone: ZoneId) =
    answer(state, state.unanswered.map { it.id }.filterTo(mutableSetOf()) { it.med == med }, Answer.SKIPPED, now, zone)

private fun AlarmState.change(med: MedId, now: Instant, change: (Schedule) -> Schedule) =
    copy(schedules = schedules.map { if (it.med == med) change(it).editedAt(now, it.editedAt) else it })

/** Takes in a [schedule] as it was edited on another phone, unless this phone has a later edit. Its ringing dose ends if it is paused. */
fun ReminderRules.takeIn(state: AlarmState, schedule: Schedule, now: Instant, zone: ZoneId): AlarmState {
    val old = state.schedules.find { it.med == schedule.med }
    if (old != null && old.editedAt > schedule.editedAt) return state
    val settled = if (schedule.isPaused(now.local(zone).toLocalDate())) stopAsking(state, schedule.med, now, zone) else state
    return settled.copy(schedules = settled.schedules.filter { it.med != schedule.med } + schedule)
}

/** Deletes [med], which was deleted on another phone at [deletedAt], unless this phone has a later edit. */
fun ReminderRules.takeInDeletion(state: AlarmState, med: MedId, deletedAt: Instant, now: Instant, zone: ZoneId): AlarmState =
    if (state.schedules.any { it.med == med && it.editedAt > deletedAt }) {
        state
    } else {
        stopAsking(state, med, now, zone).let { it.copy(schedules = it.schedules.filter { schedule -> schedule.med != med }) }
    }
