package com.mikonoma.noteparser

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalTime

private const val SCALE = 4

private val SIGNS = mapOf("½" to "1/2", "¼" to "1/4", "¾" to "3/4", "⅓" to "1/3", "⅔" to "2/3")

private const val CASES = "ssa|ssä|sta|stä|lla|llä|lta|ltä|lle|ksi|sti"

/** Whole words with their inflections, such as "puolikkaan" and "kahdesti". Only the beginning isn't enough: "kahdeksan" isn't "kahden". */
private val WORDS: List<Pair<BigDecimal, Regex>> = listOf(
    "0.5" to "puoli|puolen|puolta|puolet|puolik\\p{L}*|half|halves|halv|halva",
    "0.25" to "neljännes|neljännestä|neljännek\\p{L}*|neljäsosa\\p{L}*|quarters?",
    "1.5" to "puolitoista|puoltatoista|puolentoista",
    "1" to "yks|yhtä|yhteen|yhde(n|$CASES)|kerran|one|single|once",
    "2" to "kaks|kahta|kahteen|kahde(n|$CASES)|two|twice",
    "3" to "kolmea|kolmeen|kolme(n|$CASES)|kolmasti|three",
    "4" to "neljää|neljään|neljä(n|$CASES)|four",
    "5" to "viis|viittä|viiteen|viide(n|$CASES)|five",
    "6" to "kuus|kuutta|kuuteen|kuude(n|$CASES)|six",
    "7" to "seitsemää|seitsemä($CASES)|seven",
    "8" to "kahdeksaa|kahdeksa($CASES)|eight",
    "9" to "yhdeksää|yhdeksä($CASES)|nine",
    "10" to "kymmenen|kymmentä|kymmene($CASES)|ten",
    "100" to "hundred",
).map { (number, words) -> number.toBigDecimal().comparable() to Regex(words) }

private const val TEN = 10
private const val HUNDRED = 100
private val TEENS = listOf("eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
private val TENS = listOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

/** Finnish writes a number as one word, such as "kaksikymmentäviisi". */
private val BASIC = listOf("yksi", "kaksi", "kolme", "neljä", "viisi", "kuusi", "seitsemän", "kahdeksan", "yhdeksän")
private val FINNISH = BASIC.joinToString("|").let {
    Regex("(?:(?<hundreds>$it)?(?<hundred>sataa?))?(?:(?<tens>$it)kymmentä)?(?:(?<ones>$it)(?<teen>toista)?|(?<ten>kymmenen))?")
}

private val AND = setOf("and", "ja", "och")
private val ARTICLES = setOf("a", "an")

/** "Twice a day" says nothing of an amount, and "a half tablet" isn't one. */
private val NOT_ONE = Regex("day|week|month|night|time|meal|half|quarter")
private val FRACTION = Regex("""(?:(\d+) )?(\d+)/(\d+)""")

/** "10 000" and "1,000,000" can only be thousands. */
private val THOUSANDS = Regex("""[1-9]\d{0,2}(?:(?:,\d{3}){2,}|(?:\.\d{3}){2,}|(?:[ \u00A0]000)+)(?![\d.,]\d|\d)""")

/** "1,000" is a thousand in the US and one in Finland, and "1.000" is the other way around. "0,125" is clear. */
private val AMBIGUOUS = Regex("""(?<![\d.,])[1-9]\d{0,2}[.,]\d{3}(?![\d.,]\d|\d)""")
private val TOKEN = Regex("""(?:\d+ )?\d+/\d+|${THOUSANDS.pattern}|\d+(?:[.,]\d+)?|(?<![^\s(])[.,]\d+|\p{L}+|\S|\n""")

private val MINUTES = Regex("min|mins|minu\\p{L}*")
private val FINNISH_HOUR = Regex("tun[tn]\\p{L}*")
private val HOURS = Regex("h|hrs?|hours?|timm\\p{L}*")

/** What makes the half of "1 tablet and half an hour later" a time of its own. */
private val OF_TIME = Regex("$MINUTES|$FINNISH_HOUR|$HOURS|days?|päiv\\p{L}*|past|to|yli|vaille")
private val BEFORE_CLOCK = setOf("at", "klo", "kello", "kl")

private fun BigDecimal.comparable() = setScale(SCALE, RoundingMode.HALF_UP)

private fun Int.comparable() = toBigDecimal().comparable()

/** A number in a text, and which of its words and signs it is. [noun] is the one inside it, as in "an hour and a half". */
private class Quantity(val value: BigDecimal, val from: Int, val until: Int, val noun: Int? = null)

/** Reads the numbers of a text, in digits and in words. Each is read as a whole: "twenty-one" has no 1, and "one and a half" neither. */
private class Quantities(text: String) {
    val tokens = TOKEN.findAll(
        SIGNS.entries.fold(text.lowercase()) { result, (sign, fraction) ->
            result.replace(Regex("(?<=\\d)$sign"), " $fraction").replace(sign, fraction)
        },
    ).map { it.value }.toList()

    val all: List<Quantity> = buildList {
        var index = 0
        while (index < tokens.size) {
            val quantity = quantityAt(index)
            if (quantity != null) add(quantity)
            index = quantity?.until ?: (index + 1)
        }
    }

    private fun quantityAt(index: Int): Quantity? {
        val (value, next) = simpleAt(index) ?: return null
        if (value < BigDecimal.ONE) return Quantity(value, index, afterFraction(next))
        val isClockTime = tokens.getOrNull(if (tokens.getOrNull(index - 1) == ".") index - 2 else index - 1) in BEFORE_CLOCK
        if (!isClockTime) fractionAfter(next)?.let { (fraction, until) -> return Quantity(value + fraction, index, until) }
        val isFollowedByNoun = tokens.getOrNull(next).let { it != null && it !in AND && it.first().isLetter() }
        val (fraction, until) = (if (isFollowedByNoun) fractionAfterNoun(next) else null) ?: return Quantity(value, index, next)
        return Quantity(value + fraction, index, until, noun = next)
    }

    /** The "and a half" of "a tablet and a half", but not of "a tablet and half an hour later" or "a tablet and half a capsule". */
    fun fractionAfterNoun(noun: Int): Pair<BigDecimal, Int>? = fractionAfter(noun + 1)?.takeIf { (_, until) ->
        val next = tokens.getOrNull(afterFraction(until)).orEmpty()
        unitsIn(next).isEmpty() && !OF_TIME.matches(next)
    }

    /** "Half an hour" and "half of a tablet". */
    private fun afterFraction(index: Int): Int {
        val next = if (tokens.getOrNull(index) == "of") index + 1 else index
        return if (tokens.getOrNull(next) in ARTICLES) next + 1 else index
    }

    /** The "and a half" of "one and a half tablets". */
    private fun fractionAfter(index: Int): Pair<BigDecimal, Int>? {
        if (tokens.getOrNull(index) !in AND) return null
        val next = if (tokens.getOrNull(index + 1).let { it in ARTICLES || it == "one" }) index + 2 else index + 1
        return simpleAt(next)?.takeIf { it.first < BigDecimal.ONE }
    }

    private fun simpleAt(index: Int): Pair<BigDecimal, Int>? {
        val token = tokens.getOrNull(index) ?: return null
        return when {
            token.last().isDigit() -> digits(token)?.let { it to index + 1 }
            token in ARTICLES && tokens.getOrNull(index + 1) == "hundred" -> wordsAt(index + 1)
            token in ARTICLES -> BigDecimal.ONE.comparable().takeIf { isOne(index) }?.let { it to index + 1 }
            else -> wordsAt(index)
        }
    }

    private fun isOne(index: Int): Boolean {
        val next = tokens.getOrNull(index + 1) ?: return false
        return next.first().isLetter() && NOT_ONE.matchAt(next, 0) == null
    }

    /** Also over several words, as English does: "one hundred and twenty-five". */
    private fun wordsAt(index: Int): Pair<BigDecimal, Int>? {
        val (value, next) = belowHundredAt(index) ?: return null
        val isHundreds = tokens.getOrNull(next) == "hundred"
        if (!isHundreds && value != HUNDRED.comparable()) return value to next
        val hundreds = if (isHundreds) (value * HUNDRED.toBigDecimal()).comparable() else value
        val end = if (isHundreds) next + 1 else next
        val rest = belowHundredAt(if (tokens.getOrNull(end) == "and") end + 1 else end)?.takeIf { it.first >= BigDecimal.ONE }
        return if (rest == null) hundreds to end else hundreds + rest.first to rest.second
    }

    private fun belowHundredAt(index: Int): Pair<BigDecimal, Int>? {
        val value = word(tokens.getOrNull(index) ?: return null) ?: return null
        if (tokens[index] !in TENS) return value to index + 1
        val next = if (tokens.getOrNull(index + 1) == "-") index + 2 else index + 1
        val ones = tokens.getOrNull(next)?.let(::word)?.takeIf { it >= BigDecimal.ONE && it < BigDecimal.TEN }
        return if (ones == null) value to index + 1 else value + ones to next + 1
    }

    private fun word(token: String): BigDecimal? = WORDS.find { (_, words) -> words.matches(token) }?.first
        ?: TEENS.indexOf(token).takeIf { it >= 0 }?.let { (it + TEN + 1).comparable() }
        ?: TENS.indexOf(token).takeIf { it >= 0 }?.let { ((it + 2) * TEN).comparable() }
        ?: FINNISH.matchEntire(token)?.let(::finnish)

    private fun finnish(number: MatchResult): BigDecimal {
        fun has(part: String) = number.groups[part] != null
        fun basic(part: String) = BASIC.indexOf(number.groups[part]?.value) + 1
        val hundreds = if (has("hundred")) maxOf(1, basic("hundreds")) else 0
        val ten = if (has("teen") || has("ten")) TEN else 0
        return (hundreds * HUNDRED + basic("tens") * TEN + basic("ones") + ten).comparable()
    }

    private fun digits(token: String): BigDecimal? {
        if (AMBIGUOUS.matches(token)) return null
        if (THOUSANDS.matches(token)) return token.filter { it.isDigit() }.toBigDecimal().comparable()
        val (whole, over, under) = FRACTION.matchEntire(token)?.destructured ?: return token.replace(',', '.').toBigDecimal().comparable()
        val divisor = under.toBigDecimal()
        if (divisor.signum() == 0) return null
        return (whole.ifEmpty { "0" }.toBigDecimal() + over.toBigDecimal().divide(divisor, SCALE, RoundingMode.HALF_UP)).comparable()
    }
}

/** The numbers in [text], in digits and in words. "1 1/2" is one number, and "1-2" is two. Those in [ambiguousNumbersIn] are left out. */
internal fun numbersIn(text: String): Set<BigDecimal> = Quantities(text).all.mapTo(mutableSetOf()) { it.value }

/** The numbers in [text] that mean different things in different countries, as written. Nothing tells which is meant, so they can only be copied. */
internal fun ambiguousNumbersIn(text: String): Set<String> = AMBIGUOUS.findAll(text).mapTo(mutableSetOf()) { it.value }

private const val HOUR = 60

/** The lengths of time in [text] in minutes, each with its unit, so that the 1 of "1 tablet" isn't an hour. */
private fun durationsIn(text: String): Set<BigDecimal> {
    val quantities = Quantities(text)
    val tokens = quantities.tokens
    return tokens.indices.flatMapTo(mutableSetOf()) { index ->
        val token = tokens[index]
        val isFinnish = FINNISH_HOUR.matches(token)
        val minutes = if (MINUTES.matches(token)) {
            1
        } else if (isFinnish || HOURS.matches(token)) {
            HOUR
        } else {
            return@flatMapTo emptyList()
        }
        val last = quantities.all.find { it.until == index || it.noun == index }
        // The 1 of "1-2 h".
        val first = last?.let { to -> quantities.all.find { it.until == to.from - 1 && tokens[it.until] in setOf("-", "–") } }
        val counts = listOfNotNull(first, last).map { it.value }
        // "An hour" is often only "tunti" in Finnish.
        counts.ifEmpty { if (isFinnish) listOf(BigDecimal.ONE + (quantities.fractionAfterNoun(index)?.first ?: BigDecimal.ZERO)) else emptyList() }.map {
            (
                it *
                    minutes.toBigDecimal()
                ).comparable()
        }
    }
}

/** The numbers of a note, which an answer's numbers have to be among. */
internal class NoteNumbers(private val note: String) {
    val numbers: Set<BigDecimal> = numbersIn(note)
    val ambiguousNumbers: Set<String> = ambiguousNumbersIn(note)
    val units: Set<String> = unitsIn(note)
    private val times: Set<LocalTime> = timesIn(note)
    private val durations: Set<BigDecimal> = durationsIn(note)

    fun hasDuration(minutes: Int) = minutes.comparable() in durations

    fun hasTime(time: LocalTime) = time in times

    fun mentions(name: String) = note.simplified().contains(name.simplified())

    private fun String.simplified() = lowercase().replace(Regex("""\s+"""), " ").trim()
}
