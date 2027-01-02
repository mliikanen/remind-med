package com.mikonoma.remindmed.labels

import java.io.BufferedReader
import java.io.InputStream
import java.text.Normalizer
import java.time.LocalDate

/** A med in the register, of which [ingredient] is in Finnish. */
internal data class RegisteredMed(val name: String, val strength: String, val ingredient: String) {
    val fullName get() = "$name $strength".trim()

    /**
     * Whether a label with these [words] is this med's. One misread digit of the pack number can give another med, so the name or the
     * ingredient has to be there too. Of long words a misread letter is allowed.
     */
    fun isOn(words: Set<String>) = listOf(name, ingredient).mapNotNull { text -> text.toWords().find { it.length >= SHORTEST } }.any { word ->
        words.any { it == word || word.startsLike(it) }
    }

    private fun String.startsLike(other: String) = length >= BEGINNING && other.length >= BEGINNING && (0 until BEGINNING).count { this[it] != other[it] } <= 1

    private companion object {
        const val SHORTEST = 3
        const val BEGINNING = 6
    }
}

/** In small letters without accents, as text recognition often gets those wrong. */
internal fun String.toWords() = Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(ACCENTS, "").split(NOT_IN_WORDS).filter(String::isNotEmpty)

private val ACCENTS = Regex("""\p{M}""")
private val NOT_IN_WORDS = Regex("""[^\p{L}\p{N}]+""")

/** Fimea's register of medicines sold in Finland, as `scripts/update-med-register.py` writes it: its date, and then a pack on each line. */
class MedRegister(private val open: () -> InputStream) {
    fun asOf(): LocalDate = read { LocalDate.parse(readLine()) }

    internal fun find(pack: String): RegisteredMed? = read {
        lineSequence().drop(1).find { it.startsWith("$pack\t") }?.split('\t')?.drop(1)?.let { (name, strength, ingredient) ->
            RegisteredMed(name, strength, ingredient)
        }
    }

    private fun <T> read(block: BufferedReader.() -> T): T = open().bufferedReader().use(block)
}
