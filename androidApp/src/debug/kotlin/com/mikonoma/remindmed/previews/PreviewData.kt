package com.mikonoma.remindmed.previews

import com.mikonoma.remindmed.DueMed
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Waiting
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// Made up, and with fixed dates, so that the pictures stay the same.

internal val monday: LocalDate = LocalDate.of(2027, 1, 11)
internal val morning: LocalTime = LocalTime.of(8, 0)
internal val evening: LocalTime = LocalTime.of(20, 0)

private val due = listOf("Vitamin D", "Magnesium").map { DueMed(DoseId(MedId(it), monday.atTime(evening)), it, "1 tablet") }

internal val ringing = ReminderView(
    doses = due.mapTo(mutableSetOf()) { it.id },
    meds = due,
    dueAt = monday.atTime(evening),
    phase = Phase.Ringing(Instant.EPOCH),
    missedReminders = 0,
    waiting = Waiting(),
    snoozeStep = Duration.ofMinutes(10),
    today = monday,
)

internal val quiet = ringing.copy(doses = emptySet(), meds = emptyList(), dueAt = null, phase = Phase.Idle)
