package com.mikonoma.noteparser

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalTime

private const val SCALE = 4
private const val HALF_A_DAY = 12
private const val LAST_HOUR = 23

private val FRACTIONS = mapOf("½" to "1/2", "¼" to "1/4", "¾" to "3/4", "⅓" to "1/3", "⅔" to "2/3")

/** The beginnings of number words, as both languages inflect or join them, such as "puolikkaan" and "kahdesti". */
private val WORDS = listOf(
    "1/2" to listOf("puolik", "puoli ", "puolen ", "puolet", "puolta", "half", "halv"),
    "1.5" to listOf("puolitoista", "puolentoista"),
    "1/4" to listOf("neljännes", "neljänneks", "quarter"),
    "1" to listOf("yks", "yhden", "yhtä", "one ", "single", "kerran", "once"),
    "2" to listOf("kaks", "kahden", "kahta", "kahde", "two ", "twice"),
    "3" to listOf("kolme", "kolmas", "three"),
    "4" to listOf("neljä ", "neljän ", "neljää", "four "),
    "5" to listOf("viisi", "viiden", "viittä", "five "),
    "6" to listOf("kuusi", "kuuden", "kuutta", "six "),
    "7" to listOf("seitsemän", "seitsemää", "seven "),
    "8" to listOf("kahdeksan", "kahdeksaa", "eight "),
    "9" to listOf("yhdeksän", "yhdeksää", "nine "),
    "10" to listOf("kymmenen", "kymmentä", "ten "),
)

/** "a tablet" is one, but "twice a day" says nothing of an amount, and in "half a tablet" and "a half tablet" it isn't one. */
private val ARTICLE = Regex("""(?<!\p{L})(?<!half )(?<!half of )(?<!quarter )(?<!quarter of )an? (?!day|week|month|night|time|meal|half|quarter)\p{L}""")
private val NUMBER = Regex("""(?:(\d+) )?(\d+)/(\d+)|\d+(?:[.,]\d+)?""")
private val CLOCK = Regex("""(?<!\d)(\d{1,2})(?:[:.](\d{2}))?(?!\d)""")
private val AFTER_NOON = Regex("""(?<!\p{L})(ilta|illa|illoin|ip(?!\p{L})|pm(?!\p{L})|p\.m|evening|afternoon|night|bedtime)|(?<=\d)pm""")

/** With the word before its unit: "30 min", "1 1/2 h", "half an hour", "puoli tuntia". */
private val DURATION = Regex("""(?:\d+ (?=\d)|half )?[^\s]*\s*(min|tun(?=[tn])|hour|hr|timm|h(?!\p{L}))\p{L}*""")

private fun String.normalized() = FRACTIONS.entries.fold(lowercase()) { text, (sign, fraction) ->
    text.replace(Regex("(?<=\\d)$sign"), " $fraction").replace(sign, fraction)
}

/** The numbers in [text], in digits and in words. "1 1/2" is one number, and "1-2" is two. */
internal fun numbersIn(text: String): Set<BigDecimal> {
    val normal = text.normalized()
    val digits = NUMBER.findAll(normal).mapNotNull { match ->
        val (whole, over, under) = match.destructured
        if (under.isEmpty()) match.value.replace(',', '.').toBigDecimal().comparable() else fraction(whole, over, under)
    }
    // With a space after it, a word at the end of the text or before a comma looks like any other.
    val words = " " + normal.replace(Regex("""[^\p{L}]+"""), " ") + " "
    val spelled = WORDS.filter { (_, starts) -> starts.any { " $it" in words } }.mapNotNull { (number, _) -> numbersIn(number).single() }
    val one = if (ARTICLE.containsMatchIn(normal)) setOf(BigDecimal.ONE.comparable()) else emptySet()
    return digits.toSet() + spelled + one
}

private fun fraction(whole: String, over: String, under: String): BigDecimal? {
    val divisor = under.toBigDecimal()
    if (divisor.signum() == 0) return null
    return (whole.ifEmpty { "0" }.toBigDecimal() + over.toBigDecimal().divide(divisor, SCALE, RoundingMode.HALF_UP)).comparable()
}

private fun BigDecimal.comparable() = setScale(SCALE, RoundingMode.HALF_UP)

/** The numbers of a note, which an answer's numbers have to be among. */
internal class NoteNumbers(private val note: String) {
    val numbers: Set<BigDecimal> = numbersIn(note)

    private val times: Set<LocalTime> = buildSet {
        val normal = note.lowercase()
        val isAfterNoon = AFTER_NOON.containsMatchIn(normal)
        for (match in CLOCK.findAll(normal)) {
            val hour = match.groupValues[1].toInt()
            val minute = match.groupValues[2].ifEmpty { "0" }.toInt()
            if (hour == LAST_HOUR + 1 && minute == 0) add(LocalTime.MIDNIGHT)
            if (hour > LAST_HOUR || minute >= MINUTES) continue
            add(LocalTime.of(hour, minute))
            // "8 in the evening" and "8 pm" are 20:00.
            if (isAfterNoon && hour < HALF_A_DAY) add(LocalTime.of(hour + HALF_A_DAY, minute))
        }
    }

    fun hasTime(time: LocalTime) = time in times

    private val durations: Set<BigDecimal> = DURATION.findAll(note.normalized()).flatMapTo(mutableSetOf()) { match ->
        val unit = match.groupValues[1]
        val minutes = (if (unit == "min") 1 else MINUTES).toBigDecimal()
        // "An hour" is often only "tunti" in Finnish.
        val counts = numbersIn(match.value).ifEmpty { if (unit == "tun") setOf(BigDecimal.ONE) else emptySet() }
        counts.map { (it * minutes).comparable() }
    }

    /** With its unit, so that the 1 of "1 tablet" isn't an hour. */
    fun hasDuration(minutes: Int) = minutes.toBigDecimal().comparable() in durations

    fun mentions(name: String) = note.simplified().contains(name.simplified())

    private fun String.simplified() = lowercase().replace(Regex("""\s+"""), " ").trim()

    private companion object {
        const val MINUTES = 60
    }
}
