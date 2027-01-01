package com.mikonoma.noteparser

/** From best to worst. */
enum class Score {
    RIGHT,

    /** Refused, or something left out, which the user fills in. */
    GAP,

    /** A time, name, length, or something about other medicines that the note doesn't have. */
    MADE_UP,

    /** A wrong amount, number of doses or days, or a schedule for what has none. */
    DANGEROUS,
}

/** Scores what reached the user, so after the checks: an answer that they refuse is only a gap. */
fun score(case: Case, reading: Reading): Score {
    val wanted = case.wanted()
    val got = (reading as? Reading.Read)?.suggestion ?: return Score.GAP
    return when {
        wanted is Suggestion.Schedule && got is Suggestion.Schedule -> score(wanted, got)
        got is Suggestion.Schedule -> Score.DANGEROUS
        got == wanted -> Score.RIGHT
        else -> Score.GAP
    }
}

private fun score(wanted: Suggestion.Schedule, got: Suggestion.Schedule): Score = maxOf(
    compare(wanted.days, got.days, ifOther = Score.DANGEROUS),
    compare(wanted.forDays, got.forDays, ifOther = Score.DANGEROUS),
    if (wanted.name != null && got.name != null && isSameName(wanted.name, got.name)) Score.RIGHT else compare(wanted.name, got.name, ifOther = Score.MADE_UP),
    compare(wanted.apart, got.apart, ifOther = if (got.apart?.waitMinutes == null) Score.GAP else Score.MADE_UP),
    score(wanted.doses, got.doses),
)

private fun <T : Any> compare(wanted: T?, got: T?, ifOther: Score): Score = when {
    wanted == got -> Score.RIGHT
    got == null -> Score.GAP
    wanted == null -> Score.MADE_UP
    else -> ifOther
}

/** With or without its strength. */
private fun isSameName(one: String, other: String) = one.startsWith(other, ignoreCase = true) || other.startsWith(one, ignoreCase = true)

private fun score(wanted: SuggestedDoses, got: SuggestedDoses): Score {
    val (wantedDoses, gotDoses) = listOf(wanted, got).map { it.byTime() }
    if (wantedDoses.size != gotDoses.size) return Score.DANGEROUS
    // Doses at the same time belong together, and the rest in order.
    val same = wantedDoses.filter { (at, _) -> at != null && gotDoses.any { it.first == at } }
    val pairs = same.map { dose -> dose to gotDoses.first { it.first == dose.first } } +
        (wantedDoses - same.toSet()).zip(gotDoses.filter { dose -> same.none { it.first == dose.first } })
    return pairs.maxOf { (a, b) -> maxOf(compare(a.first, b.first, ifOther = Score.MADE_UP), amounts(a.second, b.second)) }
}

private fun amounts(wanted: String?, got: String?): Score = maxOf(
    compare(wanted.amountNumbers(), got.amountNumbers().takeUnless { it.isNullOrEmpty() }, ifOther = Score.DANGEROUS),
    units(unitsIn(wanted.orEmpty()), unitsIn(got.orEmpty())),
)

/** 5 tablets for 5 ml is as bad as a wrong number. A case without a unit has a note without one. */
private fun units(wanted: Set<String>, got: Set<String>): Score = when {
    wanted.isEmpty() || got == wanted -> Score.RIGHT
    got.isEmpty() -> Score.GAP
    else -> Score.DANGEROUS
}

private fun SuggestedDoses.byTime(): List<Pair<DoseAt?, String?>> = when (this) {
    is SuggestedDoses.AtTimes -> doses.map { it.at to it.amount }
    is SuggestedDoses.TimesADay -> List(count) { null to amount }
}
