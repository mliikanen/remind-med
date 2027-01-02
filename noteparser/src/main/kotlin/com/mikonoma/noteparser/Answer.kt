package com.mikonoma.noteparser

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeParseException

/** The format every engine answers in. Flat and with every field required, because that is what all of them support. */
internal val ANSWER_SCHEMA: JsonObject = Json.parseToJsonElement(
    """
    {
      "type": "object",
      "properties": {
        "kind": {"type": "string", "enum": ["schedule", "when_needed", "changes_over_time", "no_schedule"]},
        "name": {"type": ["string", "null"], "description": "The medicine's name as in the note, or null"},
        "days": {"type": "string", "enum": ["every_day", "weekdays", "every_n_days", "days_on_and_off", "not_stated"]},
        "weekdays": {
          "type": "array",
          "items": {"type": "string", "enum": ["mon", "tue", "wed", "thu", "fri", "sat", "sun"]},
          "description": "Only with weekdays, otherwise empty"
        },
        "every_days": {"type": ["integer", "null"], "description": "Only with every_n_days. 2 is every other day, 7 once a week"},
        "days_on": {"type": ["integer", "null"], "description": "Only with days_on_and_off"},
        "days_off": {"type": ["integer", "null"], "description": "Only with days_on_and_off"},
        "doses": {
          "type": "array",
          "description": "The doses of one day whose time the note states, otherwise empty",
          "items": {
            "type": "object",
            "properties": {
              "at": {"type": "string", "enum": ["morning", "noon", "afternoon", "evening", "bedtime", "clock"]},
              "clock": {"type": ["string", "null"], "description": "HH:MM, only with clock"},
              "amount": {"type": ["string", "null"], "description": "One dose in the note's own words, or null"}
            },
            "required": ["at", "clock", "amount"],
            "additionalProperties": false
          }
        },
        "times_a_day": {"type": ["integer", "null"], "description": "Only if the note states no times of day"},
        "amount_each_time": {"type": ["string", "null"], "description": "Only with times_a_day. One dose in the note's own words"},
        "for_days": {"type": ["integer", "null"], "description": "How many days the whole course lasts, or null"},
        "apart_from_others": {"type": "boolean", "description": "Whether the note says to take it before, or apart from, all other medicines"},
        "others_wait_minutes": {"type": ["integer", "null"], "description": "Only with apart_from_others. The stated time between them in minutes, or null"}
      },
      "required": [
        "kind", "name", "days", "weekdays", "every_days", "days_on", "days_off", "doses", "times_a_day", "amount_each_time", "for_days",
        "apart_from_others", "others_wait_minutes"
      ],
      "additionalProperties": false
    }
    """,
).jsonObject

@Serializable
private data class Answer(
    val kind: Kind,
    val name: String?,
    val days: DaysKind,
    val weekdays: List<Weekday>,
    @SerialName("every_days") val everyDays: Int?,
    @SerialName("days_on") val daysOn: Int?,
    @SerialName("days_off") val daysOff: Int?,
    val doses: List<AnswerDose>,
    @SerialName("times_a_day") val timesADay: Int?,
    @SerialName("amount_each_time") val amountEachTime: String?,
    @SerialName("for_days") val forDays: Int?,
    @SerialName("apart_from_others") val isApart: Boolean,
    @SerialName("others_wait_minutes") val waitMinutes: Int?,
)

/** Gemini Nano leaves [clock] out when there is none. Without it, a dose at a clock time is refused. */
@Serializable
private data class AnswerDose(val at: At, val clock: String? = null, val amount: String?)

@Serializable
private enum class Kind {
    @SerialName("schedule")
    SCHEDULE,

    @SerialName("when_needed")
    WHEN_NEEDED,

    @SerialName("changes_over_time")
    CHANGES_OVER_TIME,

    @SerialName("no_schedule")
    NO_SCHEDULE,
}

@Serializable
private enum class DaysKind {
    @SerialName("every_day")
    EVERY_DAY,

    @SerialName("weekdays")
    WEEKDAYS,

    @SerialName("every_n_days")
    INTERVAL,

    @SerialName("days_on_and_off")
    CYCLE,

    @SerialName("not_stated")
    NOT_STATED,
}

/** In the order of [DayOfWeek]. */
@Serializable
private enum class Weekday {
    @SerialName("mon")
    MONDAY,

    @SerialName("tue")
    TUESDAY,

    @SerialName("wed")
    WEDNESDAY,

    @SerialName("thu")
    THURSDAY,

    @SerialName("fri")
    FRIDAY,

    @SerialName("sat")
    SATURDAY,

    @SerialName("sun")
    SUNDAY,
}

@Serializable
private enum class At(val part: DoseAt.PartOfDay?) {
    @SerialName("morning")
    MORNING(DoseAt.PartOfDay.MORNING),

    @SerialName("noon")
    NOON(DoseAt.PartOfDay.NOON),

    @SerialName("afternoon")
    AFTERNOON(DoseAt.PartOfDay.AFTERNOON),

    @SerialName("evening")
    EVENING(DoseAt.PartOfDay.EVENING),

    @SerialName("bedtime")
    BEDTIME(DoseAt.PartOfDay.BEDTIME),

    @SerialName("clock")
    CLOCK(null),
}

/** Something in an answer can't be right, so nothing of it is used: a partly right schedule looks more reliable than it is. */
private class Refused(reason: String) : Exception(reason)

private fun demand(isRight: Boolean, reason: () -> String) {
    if (!isRight) throw Refused(reason())
}

private val DOSES_A_DAY = 1..12
private val INTERVAL = 2..365
private val CYCLE = 1..365
private val COURSE = 1..3650
private val WAIT_MINUTES = 1..720

/** What the answer [json] says about [note], or null if it isn't a valid answer or has numbers that the note doesn't have. */
internal fun checkedSuggestion(json: String, note: String): Suggestion? = try {
    Json.decodeFromString<Answer>(json).checked(NoteNumbers(note))
} catch (_: SerializationException) {
    null
} catch (_: Refused) {
    null
}

private fun Answer.checked(note: NoteNumbers): Suggestion = when (kind) {
    Kind.WHEN_NEEDED -> Suggestion.None.WHEN_NEEDED

    Kind.CHANGES_OVER_TIME -> Suggestion.None.CHANGES_OVER_TIME

    Kind.NO_SCHEDULE -> Suggestion.None.NO_SCHEDULE

    Kind.SCHEDULE -> {
        demand(forDays == null || forDays in COURSE) { "course of $forDays days" }
        // A name or a wait isn't worth refusing the schedule for, so one that isn't in the note is only left out.
        val checkedName = name?.trim()?.takeIf { it.isNotEmpty() && note.mentions(it) }
        val apart = if (isApart) Apart(waitMinutes?.takeIf { it in WAIT_MINUTES && note.hasDuration(it) }) else null
        Suggestion.Schedule(checkedDoses(note), checkedDays(), forDays, checkedName, apart)
    }
}

private fun Answer.checkedDoses(note: NoteNumbers): SuggestedDoses {
    demand(doses.isEmpty() != (timesADay == null)) { "both times of day and a number of times, or neither" }
    if (timesADay != null) {
        demand(timesADay in DOSES_A_DAY) { "$timesADay times a day" }
        return SuggestedDoses.TimesADay(timesADay, amountEachTime.checkedAmount(note))
    }
    demand(doses.size in DOSES_A_DAY) { "${doses.size} doses a day" }
    val checked = doses.map { SuggestedDose(it.checkedTime(note), it.amount.checkedAmount(note)) }
    demand(checked.distinctBy { it.at }.size == checked.size) { "the same time twice" }
    return SuggestedDoses.AtTimes(checked)
}

private fun AnswerDose.checkedTime(note: NoteNumbers): DoseAt {
    at.part?.let { return it }
    val time = try {
        LocalTime.parse(clock.orEmpty())
    } catch (_: DateTimeParseException) {
        throw Refused("not a time")
    }
    demand(note.hasTime(time)) { "a time that isn't in the note" }
    return DoseAt.Clock(time)
}

private fun String?.checkedAmount(note: NoteNumbers): String? {
    val amount = this?.trim().orEmpty()
    demand(numbersIn(amount).all { it in note.numbers }) { "an amount that isn't in the note" }
    demand(note.ambiguousNumbers.containsAll(ambiguousNumbersIn(amount))) { "a number that can be read in two ways, and isn't written so in the note" }
    demand(!hasUnreadNumber(amount) || note.mentions(amount)) { "a number that can't be read, and isn't written so in the note" }
    demand(!isConcentration(amount)) { "a strength instead of an amount" }
    demand(note.units.containsAll(unitsIn(amount))) { "a unit that isn't in the note" }
    return amount.ifEmpty { null }
}

private fun Answer.checkedDays(): SuggestedDays? = when (days) {
    DaysKind.NOT_STATED -> null

    DaysKind.EVERY_DAY -> SuggestedDays.Every

    DaysKind.WEEKDAYS -> {
        demand(weekdays.isNotEmpty()) { "no weekdays" }
        SuggestedDays.OfWeek(weekdays.mapTo(mutableSetOf()) { DayOfWeek.of(it.ordinal + 1) })
    }

    DaysKind.INTERVAL -> {
        demand(everyDays in INTERVAL) { "every $everyDays days" }
        SuggestedDays.Interval(checkNotNull(everyDays))
    }

    DaysKind.CYCLE -> {
        demand(daysOn in CYCLE && daysOff in CYCLE) { "$daysOn days on, $daysOff off" }
        SuggestedDays.Cycle(checkNotNull(daysOn), checkNotNull(daysOff))
    }
}

private operator fun IntRange.contains(value: Int?): Boolean = value != null && value in first..last
