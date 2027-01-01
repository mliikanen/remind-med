package com.mikonoma.remindmed.meds

import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.reminder.Days
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import org.w3c.dom.Element
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals

/** The app's own English texts, read from the resource file. */
private object EnglishTexts : Texts {
    private val resources = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/values/strings.xml")).documentElement

    private fun elements(parent: Element, tag: String) = parent.getElementsByTagName(tag).run { (0 until length).map { item(it) as Element } }

    private fun name(type: Class<*>, id: Int) = type.fields.single { it.getInt(null) == id }.name

    override fun text(id: Int, vararg values: Any): String {
        val name = name(R.string::class.java, id)
        return elements(resources, "string").single { it.getAttribute("name") == name }.textContent.format(*values)
    }

    override fun count(id: Int, count: Int): String {
        val name = name(R.plurals::class.java, id)
        val plural = elements(resources, "plurals").single { it.getAttribute("name") == name }
        return elements(plural, "item").single { it.getAttribute("quantity") == if (count == 1) "one" else "other" }.textContent.format(count)
    }
}

class WordsTest {
    private val today = LocalDate.of(2027, 3, 24)
    private val march1 = LocalDate.of(2027, 3, 1)
    private val words = Words(
        EnglishTexts,
        DateTimeFormatter.ofPattern("HH:mm"),
        DateTimeFormatter.ofPattern("EEE d MMMM", Locale.UK),
        Locale.UK,
        today,
    )

    private fun schedule(days: Days = Days.Every, vararg times: String = arrayOf("08:00")) =
        Schedule(MedId("m"), times.map { DoseTime(it, LocalTime.parse(it)) }, march1, days = days)

    @Test
    fun `each kind of days`() {
        assertEquals("Every day at 08:00, 20:00", words.schedule(schedule(Days.Every, "20:00", "08:00")))
        assertEquals("Mon, Wed, Fri at 08:00", words.schedule(schedule(Days.OfWeek(setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)))))
        assertEquals("Every 2 days at 08:00", words.schedule(schedule(Days.Interval(2))))
        assertEquals("21 days on, 7 days off at 08:00", words.schedule(schedule(Days.Cycle(21, 7))))
        assertEquals("1 day on, 1 day off at 08:00", words.schedule(schedule(Days.Cycle(1, 1))))
    }

    @Test
    fun `dates that still matter`() {
        assertEquals("Every day at 08:00 · Until Wed 31 March", words.schedule(schedule().copy(end = LocalDate.of(2027, 3, 31))))
        assertEquals("Every day at 08:00 · From tomorrow", words.schedule(schedule().copy(start = today.plusDays(1))))
    }

    @Test
    fun `the next dose, near and far`() {
        assertEquals("Next: today at 20:00", words.status(schedule(), today.atTime(20, 0)))
        assertEquals("Next: tomorrow at 08:00", words.status(schedule(), today.plusDays(1).atTime(8, 0)))
        // A cycle from 1 March in its days off.
        assertEquals("Next: Mon 29 March at 08:00", words.status(schedule(Days.Cycle(21, 7)), LocalDate.of(2027, 3, 29).atTime(8, 0)))
    }

    @Test
    fun `paused, ended and nothing left`() {
        assertEquals("Paused", words.status(schedule().copy(pausedUntil = Schedule.UNTIL_FURTHER_NOTICE), null))
        assertEquals("Paused until Wed 31 March", words.status(schedule().copy(pausedUntil = LocalDate.of(2027, 3, 31)), today.atTime(8, 0)))
        assertEquals("Next: today at 08:00", words.status(schedule().copy(pausedUntil = today), today.atTime(8, 0)))
        assertEquals("Ended Wed 10 March", words.status(schedule().copy(end = LocalDate.of(2027, 3, 10)), null))
        assertEquals("No doses left", words.status(schedule().copy(end = today), null))
    }

    @Test
    fun `the proposed grouping`() {
        assertEquals("Next: today at 08:00, with Iron, Vitamin D", words.proposal(schedule(), Proposal(today.atTime(8, 0), listOf("Iron", "Vitamin D"))))
        assertEquals("Next: tomorrow at 08:20, alone", words.proposal(schedule(), Proposal(today.plusDays(1).atTime(8, 20), emptyList())))
        assertEquals("No doses left", words.proposal(schedule(), null))
        assertEquals("Paused", words.proposal(schedule().copy(pausedUntil = Schedule.UNTIL_FURTHER_NOTICE), null))
    }
}
