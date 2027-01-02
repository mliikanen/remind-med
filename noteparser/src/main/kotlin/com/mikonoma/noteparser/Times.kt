package com.mikonoma.noteparser

import java.time.LocalTime

private const val NOON = 12
private const val HOURS = 24
private const val MINUTES = 60

/** From this on, "8 aamulla" is more likely a time than an amount. */
private const val EARLIEST_BARE_HOUR = 5

private val CLOCK = Regex("""(?<![\d/]|\d[.,:])(\d{1,2})(?:[:.](\d{2}))?(?!\d|[.,:/]\d)""")

/** Right after a time it settles which half of the day is meant. */
private val HALF_OF_DAY = Regex("""\s*(?:(a\.?m|ap)|p\.?m|ip)(?!\p{L})""")
private val MORNING = Regex("""aamu|morning""")
private val EVENING = Regex("""ilta|illa|illoin|evening|afternoon""")
private val NIGHT = Regex("""night|bedtime|nukkumaan|(?<!\p{L})yö""")
private val BETWEEN_TIMES = Regex("""[,;+&\n]|\.(?!\d)|(?<!\p{L})(?:ja|sekä|and)(?!\p{L})""")

private val BEFORE_TIME = Regex("""(?<!\p{L})(?:klo|kello|kl|at|@)[.:]?\s*$""")
private val AFTER_TIME = Regex("""\s*o['’]?clock""")
private const val PARTS = """aamu\p{L}*|ilta\p{L}*|illa\p{L}*|illoin|morning|evening|afternoon"""
private val PART_BEFORE = Regex("""(?<!\p{L})(?:$PARTS)\s+$""")
private val PART_AFTER = Regex("""\s+(?:in the )?(?:$PARTS)""")

/** What follows a number that counts something else. Units are tested apart. */
private val COUNTED =
    Regex("""\s*-?\s*(?:x|kert\p{L}*|times|päiv\p{L}*|pv|vrk|vuorok\p{L}*|days?|vk|viik\p{L}*|weeks?|min\p{L}*|h|hrs?|hours?|tun[tn]\p{L}*|%|°)(?!\p{L})""")
private val NEXT_WORD = Regex("""\s*-?\s*(\p{L}+)""")

/** Between times that share their "at", as in "klo 8, 12 ja 20". */
private val LINK = Regex("""\s*(?:,|/|&|\+|-|–|,?\s*(?:ja|sekä|tai|and|or)(?!\p{L}))\s*""")

/** The clock times of a [note]. A number is one only if the note uses it so: the 1 of "1 tabletti klo 8" isn't 01:00. */
internal fun timesIn(note: String): Set<LocalTime> {
    val text = note.lowercase()
    val numbers = CLOCK.findAll(text).toList()
    val breaks = BETWEEN_TIMES.findAll(text).toList()
    val canBeTime = numbers.map { !text.countsSomething(it) }
    val isTime = numbers.mapIndexed { index, number -> canBeTime[index] && text.saysTime(number) }.toBooleanArray()
    val pairs = numbers.indices.drop(1).filter { index ->
        canBeTime[index - 1] && canBeTime[index] && LINK.matches(text.substring(numbers[index - 1].range.last + 1, numbers[index].range.first))
    }
    for (index in pairs) if (isTime[index - 1]) isTime[index] = true
    for (index in pairs.reversed()) if (isTime[index]) isTime[index - 1] = true
    val halves = numbers.map { text.halfAfter(it) }.toTypedArray()
    val isShared = BooleanArray(numbers.size)
    for (index in pairs.reversed()) {
        if (halves[index - 1] == null && halves[index] != null && numbers[index - 1].hour in 1..NOON) {
            halves[index - 1] = halves[index]
            // In "8 and 2 pm" the 8 may be either.
            isShared[index - 1] = isShared[index] || numbers[index - 1].hour % NOON >= numbers[index].hour % NOON
        }
    }
    return numbers.indices.filter { isTime[it] }.flatMapTo(mutableSetOf()) { index ->
        text.timesOf(numbers[index], breaks, halves[index], isEither = isShared[index])
    }
}

private fun String.countsSomething(number: MatchResult): Boolean {
    val after = number.range.last + 1
    return COUNTED.matchAt(this, after) != null || NEXT_WORD.matchAt(this, after)?.let { unitsIn(it.groupValues[1]).isNotEmpty() } == true
}

private fun String.saysTime(number: MatchResult): Boolean {
    val after = number.range.last + 1
    val before = substring(0, number.range.first)
    val (hour, minutes) = number.destructured
    return minutes.isNotEmpty() ||
        BEFORE_TIME.containsMatchIn(before) ||
        listOf(HALF_OF_DAY, AFTER_TIME).any { it.matchAt(this, after) != null } ||
        (hour.toInt() >= EARLIEST_BARE_HOUR && (PART_BEFORE.containsMatchIn(before) || PART_AFTER.matchAt(this, after) != null))
}

private enum class Half { AM, PM }

private val MatchResult.hour get() = groupValues[1].toInt()

private fun String.halfAfter(time: MatchResult): Half? =
    HALF_OF_DAY.matchAt(this, time.range.last + 1)?.let { if (it.groupValues[1].isEmpty()) Half.PM else Half.AM }

private fun String.timesOf(number: MatchResult, breaks: List<MatchResult>, half: Half?, isEither: Boolean): List<LocalTime> {
    val hour = number.hour
    val minute = number.groupValues[2].ifEmpty { "0" }.toInt()
    if (hour > HOURS || minute >= MINUTES) return emptyList()
    // What is said between this time and its neighbours, such as "illalla klo 8".
    val from = breaks.lastOrNull { it.range.last < number.range.first }?.range?.last?.plus(1) ?: 0
    val until = breaks.firstOrNull { it.range.first > number.range.last }?.range?.first ?: length
    val hours = if (isEither) Half.entries.map { hour.on(it) } else hoursMeant(hour, half, substring(from, until))
    return hours.map { LocalTime.of(it % HOURS, minute) }
}

private fun Int.on(half: Half) = this % NOON + if (half == Half.PM) NOON else 0

/** "8 pm" and "8 in the evening" are only 20:00. Where the note leaves it open, both are. */
private fun hoursMeant(hour: Int, half: Half?, around: String): List<Int> = when {
    hour > NOON || hour == 0 -> listOf(hour)
    half != null -> listOf(hour.on(half))
    EVENING in around && MORNING !in around && hour < NOON -> listOf(hour + NOON)
    EVENING in around || NIGHT in around -> listOf(hour, hour + NOON)
    else -> listOf(hour)
}

private operator fun String.contains(word: Regex) = word.containsMatchIn(this)
