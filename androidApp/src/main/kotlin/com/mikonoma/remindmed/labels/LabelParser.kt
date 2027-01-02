package com.mikonoma.remindmed.labels

import kotlin.math.abs
import kotlin.math.hypot

/** In the photo's pixels, from its top left. */
data class Corner(val x: Float, val y: Float)

/** A line of text on a photo, with its corners clockwise from where the text begins. */
data class TextLine(val text: String, val corners: List<Corner>)

/** What is used of a label's text. [words] is only for checking the med's name. */
internal class LabelText(val instructions: String?, val packs: List<String>, val words: Set<String>)

/**
 * Finds the instructions and the pack numbers by how Finnish pharmacies' stickers are laid out (design decision 3 of `scan-med-labels`): a
 * line with the pack number and the patient's name, the instructions below it, and then small print. Whatever is uncertain gives no
 * instructions, as the rest of a sticker is personal data, and instructions with a part missing would be dangerous.
 */
internal fun parseLabel(lines: List<TextLine>): LabelText {
    val top = lines.filter { TOP_LINE.find(it.text)?.let { top -> top.groupValues[NAME].isName() } == true }.maxByOrNull { it.height }
    val packs = listOfNotNull(top?.let { TOP_LINE.find(it.text) }) + lines.mapNotNull { PRINTED_NUMBER.find(it.text) }
    return LabelText(
        instructions = top?.let { instructionsBelow(it, lines - it) },
        packs = packs.map { it.groupValues[NUMBER].filter(Char::isDigit) }.distinct(),
        words = lines.flatMapTo(mutableSetOf()) { it.text.toWords() },
    )
}

private const val NUMBER = 1
private const val NAME = 2

/** Six digits, often in pairs, and then the patient's name. */
private val TOP_LINE = Regex("""^((?:\d ?){6})(?<= )(\D.*)$""")

/** As on packages: "Vnr 12 34 56". */
private val PRINTED_NUMBER = Regex("""\bvnr\D{0,3}((?:\d ?){6})(?!\d)""", RegexOption.IGNORE_CASE)
private val SMALL_PRINT = Regex("""\beRes\b|\bK[äa]s ?:|\bTark ?:|\bOst ?:""", RegexOption.IGNORE_CASE)

/** The small print has a line that begins with six digits too, but its words aren't all capitalized. */
private fun String.isName(): Boolean {
    val words = split(' ').filter(String::isNotEmpty).take(2)
    return !SMALL_PRINT.containsMatchIn(this) && words.any { it.length >= SHORTEST_NAME } && words.all { it.first().isUpperCase() && it.none(Char::isDigit) }
}

private const val SHORTEST_NAME = 4

/** How far apart things are, in heights of a line. */
private const val BELOW_TOP = 0.6f
private const val SAME_ROW = 0.5f
private const val MISSING_ROW = 1.9f
private const val LEFT_EDGE = 1.5f
private const val MISSING_WORD = 2f
private const val ROUGHLY = 0.6f

/** Rows are about as far from each other, so one that is missing leaves a gap of two. */
private const val UNEVEN_ROWS = 1.6f

/** Of the height of the instructions. */
private const val SMALL = 0.7f

/** The tangent of about 15 degrees. */
private const val PARALLEL = 0.27f

private val TextLine.topLeft get() = corners[0]
private val TextLine.topRight get() = corners[1]
private val TextLine.bottomRight get() = corners[2]
private val TextLine.bottomLeft get() = corners.last()
private val TextLine.height get() = hypot(bottomLeft.x - topLeft.x, bottomLeft.y - topLeft.y)

/** Where a line is, seen along the top line, so that it doesn't matter how the photo was taken. */
private class Placed(val text: String, val left: Float, val right: Float, val middle: Float, val height: Float, val isParallel: Boolean) {
    val isSmallPrint get() = SMALL_PRINT.containsMatchIn(text)

    /** Text recognition sometimes gives a part of a line twice. */
    fun isPartOf(other: Placed) = left > other.left - ROUGHLY * other.height && right < other.right + ROUGHLY * other.height
}

private fun TextLine.seenFrom(top: TextLine): Placed {
    val (start, end) = top.topLeft to top.topRight
    val length = hypot(end.x - start.x, end.y - start.y)
    val (x, y) = (end.x - start.x) / length to (end.y - start.y) / length

    fun along(corner: Corner) = (corner.x - start.x) * x + (corner.y - start.y) * y

    fun across(corner: Corner) = (corner.y - start.y) * x - (corner.x - start.x) * y
    val (wide, tilt) = along(topRight) - along(topLeft) to across(topRight) - across(topLeft)
    return Placed(
        text.trim(),
        left = (along(topLeft) + along(bottomLeft)) / 2,
        right = (along(topRight) + along(bottomRight)) / 2,
        middle = corners.map(::across).average().toFloat(),
        height = height,
        isParallel = wide > 0 && abs(tilt) < wide * PARALLEL,
    )
}

private fun instructionsBelow(topLine: TextLine, others: List<TextLine>): String? {
    val top = topLine.seenFrom(topLine)
    val rows = others.map { it.seenFrom(topLine) }
        .filter { it.isParallel && it.middle - top.middle > BELOW_TOP * top.height && it.left < top.right && it.right > 0 && it.left > -LEFT_EDGE * top.height }
        .toRows()
    val instructions = mutableListOf<List<Placed>>()
    val distances = mutableListOf<Float>()
    var previous = top
    for (row in rows) {
        val first = row.first()
        val isSmall = row.maxOf { it.height } < SMALL * (instructions.flatten().ifEmpty { listOf(top) }).map { it.height }.average()
        if (isSmall || row.any { it.isSmallPrint }) break
        distances += first.middle - previous.middle
        if (distances.last() > MISSING_ROW * maxOf(first.height, previous.height) || row.isBroken(top.height)) return null
        instructions += row
        previous = first
    }
    val text = instructions.joinToString(" ") { row -> row.joinToString(" ") { it.text } }
    val isCertain =
        text.any(Char::isLetter) && distances.max() < UNEVEN_ROWS * distances.min() && !instructions.first().isLikeName() && !text.hasWordOf(topLine.text)
    return text.takeIf { isCertain }
}

private fun List<Placed>.toRows(): List<List<Placed>> {
    val rows = mutableListOf<MutableList<Placed>>()
    for (line in sortedBy { it.middle }) {
        val row = rows.lastOrNull()?.takeIf { line.middle - it.first().middle < SAME_ROW * maxOf(line.height, it.first().height) }
        if (row == null) rows += mutableListOf(line) else row += line
    }
    return rows.map { row ->
        val whole = mutableListOf<Placed>()
        row.sortedByDescending { it.right - it.left }.forEach { part -> if (whole.none(part::isPartOf)) whole += part }
        whole.sortedBy { it.left }
    }
}

/** Something between or before its parts wasn't read, or the parts overlap, so that it isn't clear what the whole line is. */
private fun List<Placed>.isBroken(height: Float) =
    first().left > LEFT_EDGE * height || zipWithNext().any { (one, next) -> (next.left - one.right) / height !in -ROUGHLY..MISSING_WORD }

/** A name that goes on below the top line: words that all begin with a capital, and no digits. */
private fun List<Placed>.isLikeName() = flatMap { it.text.split(NOT_LETTERS_OR_DIGITS) }.filter(String::isNotEmpty).all { it.first().isUpperCase() }

private fun String.hasWordOf(topLine: String) = topLine.toWords().filter { it.length > 2 }.any { it in toWords() }

private val NOT_LETTERS_OR_DIGITS = Regex("""[^\p{L}\p{N}]+""")
