package com.mikonoma.remindmed.labels

import java.io.BufferedReader
import java.io.InputStream
import java.text.Normalizer
import java.time.LocalDate
import kotlin.math.abs

/** A med in the register, of which [ingredient] is in Finnish. */
internal data class RegisteredMed(val name: String, val strength: String, val ingredient: String) {
    val fullName get() = "$name $strength".trim()

    /** Whether a label with these [words] has the first word of this name or ingredient. In long words a few misread letters are allowed. */
    fun isOn(words: Set<String>) = listOf(name, ingredient).mapNotNull { text -> text.toWords().find { it.length >= SHORTEST } }.any { word ->
        words.any { it.isAlmost(word) }
    }

    private companion object {
        const val SHORTEST = 3
    }
}

private fun String.isAlmost(other: String): Boolean {
    val allowed = when (minOf(length, other.length)) {
        in 0..5 -> 0
        in 6..9 -> 1
        else -> 2
    }
    return this == other || (abs(length - other.length) <= allowed && differencesFrom(other) <= allowed)
}

/** How many letters have to be changed, added or removed (Levenshtein distance). */
private fun String.differencesFrom(other: String): Int {
    var previous = IntArray(other.length + 1) { it }
    forEachIndexed { i, letter ->
        val current = IntArray(other.length + 1)
        current[0] = i + 1
        other.forEachIndexed { j, another ->
            current[j + 1] = minOf(previous[j] + (if (letter == another) 0 else 1), previous[j + 1] + 1, current[j] + 1)
        }
        previous = current
    }
    return previous.last()
}

/** In small letters without accents, as text recognition often gets those wrong. */
internal fun String.toWords() = Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(ACCENTS, "").split(NOT_IN_WORDS).filter(String::isNotEmpty)

private val ACCENTS = Regex("""\p{M}""")
private val NOT_IN_WORDS = Regex("""[^\p{L}\p{N}]+""")

/** Fimea's register of medicines sold in Finland, as `scripts/update-med-register.py` writes it: its date, and then a pack on each line. */
class MedRegister(private val open: () -> InputStream) {
    fun asOf(): LocalDate = read { LocalDate.parse(readLine()) }

    /**
     * The med that has this [pack] number, on a label with these [words]. The number may have a misread digit, which can make it another
     * med's. So the med has to be on the label too, and no other med whose number is one digit away may fit as well.
     */
    internal fun find(pack: String, words: Set<String>): RegisteredMed? {
        val near = read {
            lineSequence().drop(1).filter { it.isNear(pack) }.associate { line ->
                line.substringBefore('\t') to line.split('\t').drop(1).let { (name, strength, ingredient) -> RegisteredMed(name, strength, ingredient) }
            }
        }
        return near[pack]?.takeIf { med -> med.isOn(words) && near.values.none { it.fullName != med.fullName && it.isOn(words) } }
    }

    /** Whether this pack's number is [pack], or differs from it by a digit. */
    private fun String.isNear(pack: String) = pack.length == indexOf('\t') && pack.indices.count { this[it] != pack[it] } <= 1

    private fun <T> read(block: BufferedReader.() -> T): T = open().bufferedReader().use(block)
}
