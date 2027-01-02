package com.mikonoma.remindmed.labels

import kotlin.math.cos
import kotlin.math.sin

// Made-up labels, as text recognition gives them: a pharmacy's sticker has the patient's name, and texts that run up along its edges.

/** Text at [x] and [y] of a photo, which is turned by [degrees]. */
internal fun line(text: String, x: Int, y: Int, height: Int = 100, degrees: Double = 0.0): TextLine {
    val (cos, sin) = Math.toRadians(degrees).let { cos(it) to sin(it) }
    val width = text.length * height * 0.55
    val corners = listOf(0.0 to 0.0, width to 0.0, width to height.toDouble(), 0.0 to height.toDouble())
    return TextLine(text, corners.map { (along, across) -> Corner((x + along * cos - across * sin).toFloat(), (y + along * sin + across * cos).toFloat()) })
}

/** The same photo, taken askew. */
internal fun List<TextLine>.turned(degrees: Double): List<TextLine> {
    val (cos, sin) = Math.toRadians(degrees).let { cos(it).toFloat() to sin(it).toFloat() }
    return map { line -> line.copy(corners = line.corners.map { (x, y) -> Corner(x * cos - y * sin, x * sin + y * cos) }) }
}

/** Of Testamed 20 mg, unless it has another [number]. */
internal fun sticker(vararg instructions: String, number: String = "12 34 56", ingredient: String = "Testamiini") =
    listOf(line("$number MALLI MAIJA MARIA", 400, 100, height = 80)) +
        instructions.mapIndexed { i, text -> line(text, 400, 220 + 120 * i) } +
        listOf(
            line("$ingredient  Käs:AB  Tark:", 400, 220 + 120 * instructions.size, height = 45),
            line("010127 AB eRes:00000000 Ost:000000", 400, 290 + 120 * instructions.size, height = 45),
            line("Esimerkkikatu 1", 380, 900, height = 50, degrees = -90.0),
            line("Määrääjä: E. ESIMERKKI", 320, 900, height = 50, degrees = -90.0),
            line("Hinta: 0,00", 1900, 900, height = 50, degrees = -90.0),
        )

internal val packageOfTestamed =
    listOf(line("Testamed 20 mg", 100, 100, height = 200), line("tabletti, tablett", 100, 400), line("Vnr 12 3456", 100, 900, height = 50))
