package com.mikonoma.remindmed.meds

import kotlinx.serialization.Serializable

/** The values in the form that were filled in from the note, and that the user hasn't turned to since. Times are known by their IDs. */
@Serializable
data class Highlights(val fields: Set<Field> = emptySet(), val clockTimes: Set<String> = emptySet(), val amounts: Set<String> = emptySet()) {
    /** The days are one value with their numbers, and so is being taken alone with its wait. */
    enum class Field { NAME, DAYS, LAST_DAY, ALONE }

    /** Filling in changed the draft [before] to [after]. Without own times, the time it had was only the form's default. */
    fun filledIn(before: MedDraft, after: MedDraft, hadOwnTimes: Boolean): Highlights {
        val new = after.differencesFrom(before, ownAmount = if (hadOwnTimes) null else before.times.singleOrNull()?.amount)
        return Highlights(fields + new.fields, clockTimes + new.clockTimes, amounts + new.amounts).of(after)
    }

    /** The user changed the draft [before] to [after]. */
    fun changed(before: MedDraft, after: MedDraft): Highlights = (this - after.differencesFrom(before)).of(after)

    operator fun minus(values: Highlights) = Highlights(fields - values.fields, clockTimes - values.clockTimes, amounts - values.amounts)

    /** Without times that are gone, and amounts that are blank: nothing was filled in there. */
    private fun of(draft: MedDraft) = copy(
        clockTimes = draft.times.map { it.id }.filterTo(mutableSetOf()) { it in clockTimes },
        amounts = draft.times.filter { it.amount.isNotBlank() }.map { it.id }.filterTo(mutableSetOf()) { it in amounts },
    )
}

/** Which values are others than in the draft [before]. An amount at a new time isn't if it is the user's [ownAmount]. */
private fun MedDraft.differencesFrom(before: MedDraft, ownAmount: String? = null): Highlights {
    val old = before.times.associateBy { it.id }
    val onDays = { draft: MedDraft -> listOf(draft.kind, draft.weekdays, draft.interval, draft.daysOn, draft.daysOff) }
    return Highlights(
        fields = buildSet {
            if (name != before.name) add(Highlights.Field.NAME)
            if (onDays(this@differencesFrom) != onDays(before)) add(Highlights.Field.DAYS)
            if (end != before.end) add(Highlights.Field.LAST_DAY)
            if (isAlone != before.isAlone || waitMinutes != before.waitMinutes) add(Highlights.Field.ALONE)
        },
        clockTimes = times.filter { old[it.id]?.time != it.time }.mapTo(mutableSetOf()) { it.id },
        amounts = times.filter { (old[it.id]?.amount ?: ownAmount) != it.amount }.mapTo(mutableSetOf()) { it.id },
    )
}
