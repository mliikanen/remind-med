package com.mikonoma.remindmed.reminder

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@JvmInline
@Serializable
value class MedId(val value: String)

/** One med at one planned local time. Every phone derives the same ID, and a time zone change doesn't create a new dose. */
data class DoseId(val med: MedId, val planned: LocalDateTime)

enum class DoseStatus { UNANSWERED, TAKEN, SKIPPED, MISSED }

enum class Answer(val status: DoseStatus) {
    TAKEN(DoseStatus.TAKEN),
    SKIPPED(DoseStatus.SKIPPED),
}

/** A dose that has come due. */
data class Dose(
    val id: DoseId,
    val status: DoseStatus = DoseStatus.UNANSWERED,
    val answeredAt: Instant? = null,
    /** When its reminder rang first: for a grouped dose that can be before its own time. */
    val rings: LocalDateTime = id.planned,
    /** Set if it is taken on its own: how long other meds wait after it is taken. */
    val waitAfter: Duration? = null,
    /** When that wait counts from, if it isn't [answeredAt]: the clock was moved back after the answer. */
    val waitFrom: Instant? = null,
    /** The time zone of the phone where it was answered. Null if that isn't known: older versions of the app didn't save it. */
    val answeredZone: ZoneId? = null,
) {
    val isUnanswered get() = status == DoseStatus.UNANSWERED

    /** The answer that the user gave last counts, also if one from another phone got here before this one was recorded. */
    fun answered(answer: Answer, at: Instant, zone: ZoneId): Dose =
        if (answeredAt == null || answeredAt < at) copy(status = answer.status, answeredAt = at, waitFrom = null, answeredZone = zone) else this

    /** This dose with the answer of another phone, if that has one and it was given later. When both are as late, the other counts. */
    fun combinedWith(other: Dose?): Dose = when {
        other == null || !givesWayTo(other) -> this

        // The same answer again, which doesn't know that this phone's clock was moved back.
        other.status == status && other.answeredAt == answeredAt && other.waitAfter == waitAfter -> this

        else -> other.copy(rings = rings)
    }

    /** When the wait after it ends or ended. */
    val waitEnd: Instant? get() = if (status == DoseStatus.TAKEN && waitAfter != null) (waitFrom ?: answeredAt)?.plus(waitAfter) else null

    fun givesWayTo(other: Dose): Boolean = other.answeredAt != null && (answeredAt == null || answeredAt <= other.answeredAt)

    /** An answer given by the user is never replaced by missed. */
    fun missed(): Dose = if (isUnanswered) copy(status = DoseStatus.MISSED) else this
}
