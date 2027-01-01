package com.mikonoma.noteparser

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalTime

private const val SCALE = 4
private const val HALF_A_DAY = 12
private const val LAST_HOUR = 23
private const val HOURS = 24

private val FRACTIONS = mapOf("½" to "1/2", "¼" to "1/4", "¾" to "3/4", "⅓" to "1/3", "⅔" to "2/3")

private const val CASES = "ssa|ssä|sta|stä|lla|llä|lta|ltä|lle|ksi|sti"
private val BASIC = listOf("yksi", "kaksi", "kolme", "neljä", "viisi", "kuusi", "seitsemän", "kahdeksan", "yhdeksän")
private val TEENS = listOf("eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
private val TENS = listOf("ten", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

/** Whole words with their inflections, such as "puolikkaan" and "kahdesti". Only the beginning isn't enough: "kahdeksan" isn't "kahden". */
private val WORDS: List<Pair<BigDecimal, Regex>> = (
    listOf(
        "0.5" to "puoli|puolen|puolta|puolet|puolik\\p{L}*|half|halves|halv|halva",
        "1.5" to "puolitoista|puoltatoista|puolentoista",
        "0.25" to "neljännes|neljännestä|neljännek\\p{L}*|neljäsosa\\p{L}*|quarters?",
        "1" to "yks|yksi|yhtä|yhteen|yhde(n|$CASES)|kerran|one|single|once",
        "2" to "kaks|kaksi|kahta|kahteen|kahde(n|$CASES)|two|twice",
        "3" to "kolme|kolmea|kolmeen|kolme(n|$CASES)|kolmasti|three",
        "4" to "neljä|neljää|neljään|neljä(n|$CASES)|four",
        "5" to "viis|viisi|viittä|viiteen|viide(n|$CASES)|five",
        "6" to "kuus|kuusi|kuutta|kuuteen|kuude(n|$CASES)|six",
        "7" to "seitsemän|seitsemää|seitsemä($CASES)|seven",
        "8" to "kahdeksan|kahdeksaa|kahdeksa($CASES)|eight",
        "9" to "yhdeksän|yhdeksää|yhdeksä($CASES)|nine",
        "10" to "kymmenen|kymmentä|kymmene($CASES)|ten",
    ) + BASIC.mapIndexed { index, word -> "${index + 11}" to "${word}toista|${TEENS[index]}" } +
        BASIC.drop(1).mapIndexed { index, word -> "${index + 2}0" to "${word}kymmentä|${TENS[index + 1]}" }
    ).map { (number, words) -> number.toBigDecimal().comparable() to Regex(words) }

/** "a tablet" is one, but "twice a day" says nothing of an amount, and in "half a tablet" and "a half tablet" it isn't one. */
private val ARTICLE = Regex("""(?<!\p{L})(?<!half )(?<!half of )(?<!quarter )(?<!quarter of )an? (?!day|week|month|night|time|meal|half|quarter)\p{L}""")
private val NUMBER = Regex("""(?:(\d+) )?(\d+)/(\d+)|\d+(?:[.,]\d+)?""")
private val CLOCK = Regex("""(?<!\d)(\d{1,2})(?:[:.](\d{2}))?(?!\d)""")

/** Right after a time it settles which half of the day is meant. */
private val HALF_OF_DAY = Regex("""\s*(?:(a\.?m|ap)|p\.?m|ip)(?!\p{L})""")
private val MORNING = Regex("""aamu|morning""")
private val EVENING = Regex("""ilta|illa|illoin|evening|afternoon""")
private val NIGHT = Regex("""night|bedtime|nukkumaan|(?<!\p{L})yö""")
private val BETWEEN_TIMES = Regex("""[,;+&\n]|\.(?!\d)|(?<!\p{L})(?:ja|sekä|and)(?!\p{L})""")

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
    val words = normal.split(Regex("""[^\p{L}]+"""))
    val spelled = WORDS.filter { (_, word) -> words.any(word::matches) }.map { (number, _) -> number }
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
    val units: Set<String> = unitsIn(note)

    private val times: Set<LocalTime> = buildSet {
        val normal = note.lowercase()
        val breaks = BETWEEN_TIMES.findAll(normal).toList()
        for (match in CLOCK.findAll(normal)) {
            val hour = match.groupValues[1].toInt()
            val minute = match.groupValues[2].ifEmpty { "0" }.toInt()
            if (hour > LAST_HOUR + 1 || minute >= MINUTES) continue
            val half = HALF_OF_DAY.matchAt(normal, match.range.last + 1)
            // What is said between this time and its neighbours, such as "illalla klo 8".
            val from = breaks.lastOrNull { it.range.last < match.range.first }?.range?.last?.plus(1) ?: 0
            val until = breaks.firstOrNull { it.range.first > match.range.last }?.range?.first ?: normal.length
            hoursMeant(hour, half, normal.substring(from, until)).forEach { add(LocalTime.of(it % HOURS, minute)) }
        }
    }

    /** "8 pm" and "8 in the evening" are only 20:00. Where the note leaves it open, both are. */
    private fun hoursMeant(hour: Int, half: MatchResult?, around: String): List<Int> = when {
        hour > HALF_A_DAY || hour == 0 -> listOf(hour)
        half != null -> listOf(hour % HALF_A_DAY + if (half.groupValues[1].isEmpty()) HALF_A_DAY else 0)
        EVENING in around && MORNING !in around && hour < HALF_A_DAY -> listOf(hour + HALF_A_DAY)
        EVENING in around || NIGHT in around -> listOf(hour, hour + HALF_A_DAY)
        else -> listOf(hour)
    }

    private operator fun String.contains(word: Regex) = word.containsMatchIn(this)

    private val durations: Set<BigDecimal> = DURATION.findAll(note.normalized()).flatMapTo(mutableSetOf()) { match ->
        val unit = match.groupValues[1]
        val minutes = (if (unit == "min") 1 else MINUTES).toBigDecimal()
        // "An hour" is often only "tunti" in Finnish.
        val counts = numbersIn(match.value).ifEmpty { if (unit == "tun") setOf(BigDecimal.ONE) else emptySet() }
        counts.map { (it * minutes).comparable() }
    }

    /** With its unit, so that the 1 of "1 tablet" isn't an hour. */
    fun hasDuration(minutes: Int) = minutes.toBigDecimal().comparable() in durations

    fun hasTime(time: LocalTime) = time in times

    fun mentions(name: String) = note.simplified().contains(name.simplified())

    private fun String.simplified() = lowercase().replace(Regex("""\s+"""), " ").trim()

    private companion object {
        const val MINUTES = 60
    }
}
