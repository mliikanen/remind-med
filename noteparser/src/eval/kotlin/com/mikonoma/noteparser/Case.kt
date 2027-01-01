package com.mikonoma.noteparser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * A made-up note and what it says. [want] is `when_needed`, `changes_over_time`, `no_schedule`, or "days; doses; length":
 * - days: `every_day`, weekdays as in `mon wed`, `every 2`, or `on 21 off 7`
 * - doses: times with the numbers of their amounts as in `morning 1 tablet, 20:00 1/2 tablet`, or `3x 5 ml` if the note doesn't state times
 * - length: the number of days, or `-`
 *
 * [apart] is set if it is taken before or apart from other medicines: the minutes that they wait, or `yes` if the note doesn't say.
 *
 * Cases that are [heldOut] aren't looked at while working on the instructions, so they show how an engine does with new notes.
 */
@Serializable
data class Case(
    val note: String,
    val want: String,
    val name: String? = null,
    val apart: String? = null,
    val text: String = "label",
    val heldOut: Boolean = false,
)

fun readCases(file: File): List<Case> = Json.decodeFromString<List<Case>>(file.readText()).onEach { it.wanted() }

fun Case.wanted(): Suggestion {
    Suggestion.None.entries.find { it.name.lowercase() == want }?.let { return it }
    val parts = want.split(";").map { it.trim() }
    require(parts.size == PARTS) { "Not understood: $want" }
    val (days, doses, length) = parts
    return Suggestion.Schedule(wantedDoses(doses), wantedDays(days), length.takeIf { it != "-" }?.toInt(), name, wantedApart())
}

private const val PARTS = 3

private fun Case.wantedApart() = apart?.let { Apart(if (it == "yes") null else it.toInt()) }

private fun wantedDays(text: String): SuggestedDays {
    val numbers = Regex("\\d+").findAll(text).map { it.value.toInt() }.toList()
    return when {
        text == "every_day" -> SuggestedDays.Every
        text.startsWith("every ") -> SuggestedDays.Interval(numbers.single())
        text.startsWith("on ") -> numbers.let { (on, off) -> SuggestedDays.Cycle(on, off) }
        else -> SuggestedDays.OfWeek(text.split(" ").map { day -> DayOfWeek.entries.single { it.name.take(day.length).lowercase() == day } }.toSet())
    }
}

private fun wantedDoses(text: String): SuggestedDoses {
    Regex("(\\d+)x (.+)").matchEntire(text)?.destructured?.let { (count, amount) -> return SuggestedDoses.TimesADay(count.toInt(), amount) }
    return SuggestedDoses.AtTimes(
        text.split(",").map { it.trim() }.map { dose ->
            val (at, amount) = dose.split(" ", limit = 2)
            val part = DoseAt.PartOfDay.entries.find { it.name.lowercase() == at }
            SuggestedDose(part ?: DoseAt.Clock(LocalTime.parse(at)), amount)
        },
    )
}

internal fun String?.amountNumbers(): Set<BigDecimal>? = this?.let { numbersIn(it) }
