package com.mikonoma.noteparser

import java.time.DayOfWeek
import java.time.LocalTime

/** What a note says, and nothing more. Choosing what it leaves open is up to the app. */
sealed interface Suggestion {
    /** [apart] is null if the note says nothing of other medicines. */
    data class Schedule(
        val doses: SuggestedDoses,
        val days: SuggestedDays? = null,
        val forDays: Int? = null,
        val name: String? = null,
        val apart: Apart? = null,
    ) : Suggestion

    /** The note describes something that isn't a schedule, for this reason. */
    enum class None : Suggestion { WHEN_NEEDED, CHANGES_OVER_TIME, NO_SCHEDULE }
}

/** Taken before or apart from all other medicines. [waitMinutes] is how long those wait, or null if the note doesn't say. */
data class Apart(val waitMinutes: Int?)

sealed interface SuggestedDays {
    data object Every : SuggestedDays

    data class OfWeek(val days: Set<DayOfWeek>) : SuggestedDays

    /** From one day to the next. 2 is every other day. */
    data class Interval(val days: Int) : SuggestedDays

    data class Cycle(val on: Int, val off: Int) : SuggestedDays
}

sealed interface SuggestedDoses {
    data class AtTimes(val doses: List<SuggestedDose>) : SuggestedDoses

    /** The note doesn't say at what times. */
    data class TimesADay(val count: Int, val amount: String?) : SuggestedDoses
}

/** [amount] is null if the note doesn't say it. */
data class SuggestedDose(val at: DoseAt, val amount: String?)

sealed interface DoseAt {
    data class Clock(val time: LocalTime) : DoseAt

    enum class PartOfDay : DoseAt { MORNING, NOON, AFTERNOON, EVENING, BEDTIME }
}
