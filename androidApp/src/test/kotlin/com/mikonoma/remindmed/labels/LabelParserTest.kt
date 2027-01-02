package com.mikonoma.remindmed.labels

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LabelParserTest {
    private val lines = arrayOf("1 tabletti aamulla", "ja 2 tablettia illalla", "10 päivän ajan,", "ruoan kanssa.")
    private val whole = lines.joinToString(" ")

    private fun instructions(lines: List<TextLine>) = parseLabel(lines).instructions

    @Test
    fun `the instructions are all lines between the name and the small print`() {
        assertEquals(whole, instructions(sticker(*lines)))
        assertEquals(whole, instructions(sticker(*lines).reversed()))
        assertEquals(listOf("123456"), parseLabel(sticker(*lines)).packs)
        assertEquals("1 tabletti", instructions(sticker("1 tabletti", number = "123456")))
    }

    @Test
    fun `it doesn't matter how the photo was turned`() {
        for (degrees in listOf(-90.0, -20.0, 7.0, 45.0, 180.0)) assertEquals(whole, instructions(sticker(*lines).turned(degrees)), "$degrees")
    }

    @Test
    fun `what the package says around the sticker is left out`() {
        val around = listOf(line("Testamed 20 mg", 100, -200, height = 200), line("Säilytä alle 25", 2000, 220), line("100 tablettia", 400, 1100))
        assertEquals(whole, instructions(sticker(*lines) + around))
    }

    @Test
    fun `a line that was read in parts, or a part of it twice, is one line`() {
        val parts = listOf(line("aamulla", 980, 222), line("1", 405, 225, height = 110))
        assertEquals("1 tabletti aamulla ja illalla", instructions(sticker("1 tabletti", "ja illalla") + parts))
    }

    @Test
    fun `parts that overlap could lose an amount, so they aren't used`() {
        assertNull(instructions(sticker("1 tabletti") + line("tabletti aamulla", 510, 222)))
    }

    @Test
    fun `without the line of the name, nothing tells where the instructions are`() {
        assertNull(instructions(sticker(*lines).drop(1)))
        // A digit was misread, or is missing.
        assertNull(instructions(sticker(*lines, number = "1s 34 56")))
        assertNull(instructions(sticker(*lines, number = "12 34 5")))
        assertNull(instructions(emptyList()))
    }

    @Test
    fun `small print that begins with six digits isn't the line of the name`() {
        val belowSticker = line("Säilytä lasten ulottumattomissa", 400, 900)
        assertNull(instructions(sticker(*lines).drop(1) + belowSticker))
        assertNull(instructions(listOf(line("010127 AB eRes:00000000", 400, 100), line("1 tabletti", 400, 220))))
    }

    @Test
    fun `instructions with something missing aren't used`() {
        val whole = sticker(*lines)
        for (missing in 1..3) assertNull(instructions(whole - whole[missing]), "line $missing")
        // Also when the lines are close to each other.
        val close = (0..3).map { line(lines[it], 400, 190 + 105 * it) }
        assertEquals(this.whole, instructions(whole.take(1) + close))
        for (missing in close) assertNull(instructions(whole.take(1) + close - missing).takeIf { missing != close.last() }, missing.text)
        assertNull(instructions(whole - whole[2] + line("illalla", 1100, whole[2].corners[0].y.toInt())))
    }

    @Test
    fun `a name never gets into the instructions`() {
        assertNull(instructions(sticker("KARIN JOHANNA", "1 tabletti aamulla")))
        assertNull(instructions(sticker("Karin Johanna", "1 tabletti aamulla")))
        assertNull(instructions(sticker("1 tabletti aamulla", "MAIJA")))
        assertNull(instructions(sticker("1 tabletti aamulla", "Maija")))
        for (text in listOf("Esimerkkikatu", "ESIMERKKI", "MALLI", "Hinta")) assertEquals(false, text in instructions(sticker(*lines)).orEmpty())
    }

    @Test
    fun `a package has its number after Vnr, and no instructions`() {
        for (number in listOf("Vnr 12 34 56", "VNR: 123456", "Vnr 12 3456", "vnr123456")) {
            val text = parseLabel(listOf(line("Testamed 20 mg", 0, 0), line(number, 0, 500)))
            assertEquals(listOf("123456"), text.packs, number)
            assertNull(text.instructions)
        }
        assertEquals(emptyList(), parseLabel(listOf(line("Vnr 1234567", 0, 0), line("6 432100 000000", 0, 100))).packs)
    }
}
