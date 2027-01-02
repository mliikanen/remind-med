package com.mikonoma.noteparser

import com.mikonoma.noteparser.DoseAt.PartOfDay.EVENING
import com.mikonoma.noteparser.DoseAt.PartOfDay.MORNING
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** An answer as an engine gives it: three times a day every day, unless [changes] say otherwise. */
internal fun answer(vararg changes: Pair<String, JsonElement>): String = JsonObject(
    mapOf(
        "kind" to JsonPrimitive("schedule"),
        "name" to JsonNull,
        "days" to JsonPrimitive("every_day"),
        "weekdays" to buildJsonArray { },
        "every_days" to JsonNull,
        "days_on" to JsonNull,
        "days_off" to JsonNull,
        "doses" to buildJsonArray { },
        "times_a_day" to JsonPrimitive(3),
        "amount_each_time" to JsonPrimitive("1 tabletti"),
        "for_days" to JsonNull,
        "apart_from_others" to JsonPrimitive(false),
        "others_wait_minutes" to JsonNull,
    ) + changes,
).toString()

/** Doses at stated times: "morning" or "08:00", with an amount. */
internal fun at(vararg doses: Pair<String, String?>): Array<Pair<String, JsonElement>> = arrayOf(
    "times_a_day" to JsonNull,
    "amount_each_time" to JsonNull,
    "doses" to buildJsonArray {
        for ((at, amount) in doses) {
            val isClock = at.any { it.isDigit() }
            add(
                buildJsonObject {
                    put("at", if (isClock) "clock" else at)
                    put("clock", if (isClock) at else null)
                    put("amount", amount)
                },
            )
        }
    },
)

class SuggestionTest {
    private fun schedule(json: String, note: String) = checkedSuggestion(json, note) as Suggestion.Schedule?

    private fun accepts(amount: String, note: String) = assertEquals(
        amount,
        (schedule(answer("amount_each_time" to JsonPrimitive(amount)), note)?.doses as SuggestedDoses.TimesADay?)?.amount,
        "$amount in: $note",
    )

    private fun refuses(json: String, note: String) = assertNull(checkedSuggestion(json, note), "$json for: $note")

    private fun refusesAmount(amount: String, note: String) = refuses(answer("amount_each_time" to JsonPrimitive(amount)), note)

    @Test
    fun `an answer becomes a suggestion`() {
        val note = "Kefalex 500 mg. 1 tabletti aamulla ja 2 tablettia illalla 10 päivän ajan."
        val json = answer(
            *at("morning" to "1 tabletti", "evening" to "2 tablettia"),
            "name" to JsonPrimitive("Kefalex 500 mg"),
            "for_days" to JsonPrimitive(10),
        )
        val doses = listOf(SuggestedDose(MORNING, "1 tabletti"), SuggestedDose(EVENING, "2 tablettia"))
        assertEquals(Suggestion.Schedule(SuggestedDoses.AtTimes(doses), SuggestedDays.Every, 10, "Kefalex 500 mg"), checkedSuggestion(json, note))
        assertEquals(Suggestion.Schedule(SuggestedDoses.TimesADay(3, "1 tabletti"), SuggestedDays.Every), checkedSuggestion(answer(), "1 tabletti 3 kertaa"))
    }

    @Test
    fun `what isn't a schedule has a reason`() {
        val reasons = mapOf(
            "when_needed" to Suggestion.None.WHEN_NEEDED,
            "changes_over_time" to Suggestion.None.CHANGES_OVER_TIME,
            "no_schedule" to Suggestion.None.NO_SCHEDULE,
        )
        for ((kind, reason) in reasons) assertEquals(reason, checkedSuggestion(answer("kind" to JsonPrimitive(kind)), ""))
    }

    @Test
    fun `every kind of days`() {
        fun days(vararg changes: Pair<String, JsonElement>) = schedule(answer(*changes), "1 tabletti")?.days
        val weekdays = buildJsonArray {
            add(JsonPrimitive("mon"))
            add(JsonPrimitive("sun"))
        }
        assertEquals(SuggestedDays.OfWeek(setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY)), days("days" to JsonPrimitive("weekdays"), "weekdays" to weekdays))
        assertEquals(SuggestedDays.Interval(2), days("days" to JsonPrimitive("every_n_days"), "every_days" to JsonPrimitive(2)))
        val cycle = arrayOf("days" to JsonPrimitive("days_on_and_off"), "days_on" to JsonPrimitive(21), "days_off" to JsonPrimitive(7))
        assertEquals(SuggestedDays.Cycle(21, 7), days(*cycle))
        assertNull(days("days" to JsonPrimitive("not_stated")))
    }

    @Test
    fun `days that make no schedule are refused`() {
        val note = "1 tabletti"
        refuses(answer("days" to JsonPrimitive("weekdays")), note)
        for (days in listOf(JsonNull, JsonPrimitive(1), JsonPrimitive(366))) {
            refuses(answer("days" to JsonPrimitive("every_n_days"), "every_days" to days), note)
        }
        for ((on, off) in listOf(0 to 7, 21 to 0, 366 to 7)) {
            refuses(answer("days" to JsonPrimitive("days_on_and_off"), "days_on" to JsonPrimitive(on), "days_off" to JsonPrimitive(off)), note)
        }
        refuses(answer("for_days" to JsonPrimitive(0)), note)
    }

    @Test
    fun `a day has 1 to 12 doses, each at a time of its own`() {
        val note = "1 tabletti klo 8 ja 8:00"
        for (count in listOf(0, 13)) refuses(answer("times_a_day" to JsonPrimitive(count)), note)
        assertNotNull(checkedSuggestion(answer("times_a_day" to JsonPrimitive(12)), note))
        refuses(answer(*at("08:00" to "1 tabletti", "08:00" to "1 tabletti")), note)
        refuses(answer(*at("morning" to "1 tabletti", "morning" to "1 tabletti")), note)
        // Neither times nor a number of them, and both.
        refuses(answer("times_a_day" to JsonNull), note)
        refuses(answer(*at("morning" to "1 tabletti"), "times_a_day" to JsonPrimitive(1)), note)
    }

    @Test
    fun `what doesn't match the schema is refused`() {
        for (json in listOf(
            "",
            "I can't help with that.",
            "{}",
            "[]",
            answer("kind" to JsonPrimitive("daily")),
            answer("extra" to JsonNull),
            answer().dropLast(5),
        )) {
            refuses(json, "1 tabletti")
        }
    }

    @Test
    fun `an amount has only numbers that the note has`() {
        accepts("1 tabletti", "1 tabletti 3 kertaa päivässä")
        accepts("2,5 ml", "2.5 ml kolmesti")
        accepts("1-2 tablettia", "1-2 tablettia aamuisin")
        accepts("1 1/2 tablettia", "1½ tablettia aamuisin")
        accepts("tabletti", "Tabletti aamuisin")
        refusesAmount("3 tablettia", "1 tabletti aamulla")
        refusesAmount("10 ml", "1 ml")
        refusesAmount("1/2 tablettia", "1 tabletti, 2 kertaa")
        refusesAmount("1 tabletti", "Aamuisin")
    }

    @Test
    fun `numbers in words count`() {
        accepts("1/2 tablettia", "Puolikas tabletti aamulla")
        accepts("puolikas", "1/2 tablettia aamulla")
        accepts("2 tablettia", "Kaksi tablettia kolmesti päivässä")
        accepts("1 tabletti", "Yksi tabletti")
        accepts("1/2 tablet", "Take half a tablet")
        accepts("1 tablet", "Take a tablet three times a day")
        accepts("two tablets", "Take 2 tablets")
        refusesAmount("2 tablets", "Take one tablet")
        refusesAmount("1 tablet", "Take tablets three times a day")
        refusesAmount("2 tablettia", "Puolikas tabletti kolmesti")
        for (half in listOf("half a tablet", "half of a tablet", "a half tablet", "a quarter of a tablet")) refusesAmount("1 tablet", "Take $half")
    }

    /** "Kahdeksan" begins like "kahden", and "yksitoista" like "yksi". */
    @Test
    fun `a number word isn't another one that begins the same`() {
        accepts("8 tablettia", "Kahdeksan tablettia aamulla")
        refusesAmount("2 tablettia", "Kahdeksan tablettia aamulla")
        accepts("11 tablettia", "Yksitoista tablettia")
        refusesAmount("1 tabletti", "Yksitoista tablettia")
        refusesAmount("yksitoista tablettia", "1 tabletti")
        accepts("20 ml", "Kaksikymmentä ml")
        refusesAmount("2 ml", "Kaksikymmentä ml")
        refusesAmount("6 tablets", "Sixteen tablets")
        accepts("2 tablettia", "Otetaan kahdesti, kaksi tablettia")
    }

    /** Otherwise a part of it, such as the 1 of 21, would pass as the amount. */
    @Test
    fun `a number of several words is one number`() {
        val expected = mapOf(
            "twenty-one tablets" to numbers("21"),
            "twenty one tablets" to numbers("21"),
            "one and a half tablets" to numbers("1.5"),
            "1 and a half tablets" to numbers("1.5"),
            "two and one half tablets" to numbers("2.5"),
            "a tablet and a half in the morning" to numbers("1.5"),
            "one and a quarter tablets" to numbers("1.25"),
            "one hundred and twenty-five mg" to numbers("125"),
            "a hundred mg" to numbers("100"),
            "two hundred mg" to numbers("200"),
            "yksi ja puoli tablettia" to numbers("1.5"),
            "1 ja 1/2 tablettia" to numbers("1.5"),
            "kaksikymmentäviisi ml" to numbers("25"),
            "sata mg" to numbers("100"),
            "kaksisataaviisikymmentä mg" to numbers("250"),
            "puolitoista tablettia" to numbers("1.5"),
            "half of a tablet" to numbers("0.5"),
            "one tablet and a half tablet" to numbers("1", "0.5"),
            "one in the morning and two in the evening" to numbers("1", "2"),
            "1 tabletti aamulla ja puolikas illalla" to numbers("1", "0.5"),
            ".5 tablets every morning" to numbers("0.5"),
            "ota ,5 tablettia" to numbers("0.5"),
            "1,000 mg" to emptySet(),
            "1,000,000 IU" to numbers("1000000"),
            "10 000 IU" to numbers("10000"),
            "0,125 mg" to numbers("0.125"),
            "yksi tabletti ja puoli tuntia myöhemmin muut" to numbers("1", "0.5"),
            "one tablet and half an hour later the others" to numbers("1", "0.5"),
            "1 tablet and half a day later" to numbers("1", "0.5"),
            "klo 8 ja puoli tablettia" to numbers("8", "0.5"),
            "one-two tablets" to numbers("1", "2"),
        )
        for ((text, numbers) in expected) assertEquals(numbers, numbersIn(text), text)
        refusesAmount("1 tablet", "Take twenty-one tablets")
        refusesAmount("1 tablet", "Take one and a half tablets")
        accepts("1.5 tablets", "Take one and a half tablets")
        refusesAmount("1 tabletti", "1 / 2 tablettia aamulla")
        refusesAmount("1 tablet", "Take one half tablet every morning")
        accepts("1/2 tablet", "Take one half tablet every morning")
        refusesAmount("2 IU", "Take two thousand IU every morning")
        refusesAmount("5 tablets", "Take .5 tablets every morning")
        accepts("0.5 tablets", "Take .5 tablets every morning")
        refusesAmount("1.5 tablettia", "Ota yksi tabletti ja puoli tuntia myöhemmin muut lääkkeet")
        accepts("1 tabletti", "Ota yksi tabletti ja puoli tuntia myöhemmin muut lääkkeet")
    }

    private fun numbers(vararg of: String) = of.map { BigDecimal(it).setScale(4) }.toSet()

    @Test
    fun `a fraction is one number, and what can't be read is none`() {
        val expected = mapOf(
            "1 / 2 tablettia" to numbers("0.5"),
            "1  1/2 tablettia" to numbers("1.5"),
            "klo 8 1/2 tablettia" to numbers("8", "0.5"),
            "klo. 18 1½ tablettia" to numbers("18", "1.5"),
            "at 8 1/2 tablet" to numbers("8", "0.5"),
            "otat 1 1/2 tablettia" to numbers("1.5"),
            "one half tablet" to numbers("0.5"),
            "1 half tablet" to numbers("0.5"),
            "one quarter tablet" to numbers("0.25"),
            "three quarters of a tablet" to numbers("0.75"),
            "two thirds of a tablet" to setOf(BigDecimal("0.6667")),
            "a third of a tablet" to setOf(BigDecimal("0.3333")),
            "two and one half tablets twice" to numbers("2.5", "2"),
            "yksi neljäsosa tablettia" to numbers("0.25"),
            "yksi kahdesti päivässä" to numbers("1", "2"),
            "one twice a day" to numbers("1", "2"),
            // Not read, rather than read as 2 or 1.
            "two thousand five hundred IU twice a day" to numbers("2"),
            "2 thousand IU" to emptySet(),
            "a couple of tablets" to emptySet(),
            "half a dozen drops" to emptySet(),
        )
        for ((text, numbers) in expected) assertEquals(numbers, numbersIn(text), text)
    }

    /** 1,000 is a thousand in the US and one in Finland, so the user sees it as the note has it. */
    @Test
    fun `a number that can be read in two ways is only copied`() {
        for (number in listOf("1,000", "1.000", "2,500")) {
            val note = "$number mg aamulla"
            accepts("$number mg", note)
            for (other in listOf("1 mg", "1000 mg", "2.5 mg", "2500 mg", "1 000 mg")) refusesAmount(other, note)
        }
        for (other in listOf("2 IU", "500 IU", "2500 IU")) refusesAmount(other, "2 500 IU aamulla")
        accepts("2 500 IU", "2 500 IU aamulla")
        accepts("2 500 IU", "2\u00A0500 IU aamulla")
        accepts("10000 IU", "10 000 IU aamulla")
        accepts("1250000 IU", "1 250 000 IU aamulla")
        accepts("100 mg", "klo 8 100 mg")
        refusesAmount("1,000 mg", "otat 1 000 mg")
        refusesAmount("1.000 mg", "1,000 mg aamulla")
        refusesAmount("1,000 mg", "1 mg aamulla")
        refusesAmount("1,000 mg", "1000 mg aamulla")
        accepts("0.125 mg", "0,125 mg aamulla")
        accepts("2.5 ml", "2,5 ml aamulla")
    }

    @Test
    fun `a number that can't be read is only copied`() {
        for (amount in listOf(
            "1/0 tabletti",
            "-1 tabletti",
            "- 1 tabletti",
            "a couple of tablets",
            "tuhat tablettia",
            "kaksituhatta tablettia",
            "two thousand tablets",
        )) {
            refusesAmount(amount, "1 tabletti aamuisin")
        }
        accepts("two thousand IU", "Take two thousand IU every morning")
        accepts("a couple of drops", "A couple of drops every morning")
        accepts("1-2 tablettia", "1-2 tablettia aamulla")
    }

    @Test
    fun `spoons are different units`() {
        refusesAmount("1 tbsp", "1 tsp kolmesti")
        refusesAmount("1 rkl", "1 tl kolmesti")
        refusesAmount("1 tablet", "Take 1 tablespoon every morning")
        accepts("1 tablespoon", "1 tbsp every morning")
        accepts("1 teelusikallinen", "1 tl kolmesti")
        refusesAmount("5 mg/ml", "Siirappi 5 mg/ml, 5 ml päivässä")
        for (strength in listOf("250 mg/5 ml", "250 mg/2.5 ml", "250 mg / 2,5 ml", "50 mg per ml")) {
            refusesAmount(strength, "Siirappi $strength, 5 ml päivässä")
            accepts("5 ml", "Siirappi $strength, 5 ml päivässä")
        }
    }

    @Test
    fun `an amount has only units that the note has`() {
        accepts("5 ml", "5 ml kolmesti")
        accepts("5", "5 ml kolmesti")
        refusesAmount("5 tablettia", "5 ml kolmesti")
        refusesAmount("5 mg", "5 ml kolmesti")
        accepts("1 tablet", "1 tabl. kolmesti")
        accepts("1 tabletti", "1 depottabletti kolmesti")
        accepts("2 capsules", "2 kaps.")
    }

    /** Otherwise a wrong half of the day would pass. */
    @Test
    fun `a time is only in the half of the day that the note says`() {
        fun hours(note: String) = (0..23).filter { NoteNumbers(note).hasTime(LocalTime.of(it, 0)) }
        val expected = mapOf(
            "at 8 pm" to listOf(20),
            "at 8 p.m." to listOf(20),
            "at 12 am" to listOf(0),
            "at 12 pm" to listOf(12),
            "at 8 am and 9 pm" to listOf(8, 21),
            "klo 8 illalla" to listOf(20),
            "illalla klo 8" to listOf(20),
            "klo 8 aamulla ja klo 9 illalla" to listOf(8, 21),
            "aamulla klo 8, illalla klo 20" to listOf(8, 20),
            "klo 8 ja nukkumaan mennessä" to listOf(8),
            "at 11 at night" to listOf(11, 23),
            "klo 24" to listOf(0),
            // Not every number is a time.
            "1 tabletti klo 8" to listOf(8),
            "2 tablettia 3 kertaa päivässä 7 päivän ajan" to emptyList(),
            "aamulla 1 ja illalla 2" to emptyList(),
            "1 in the morning and 2 in the evening" to emptyList(),
            "klo 8, 12 ja 20" to listOf(8, 12, 20),
            "at 8, 12 and 20" to listOf(8, 12, 20),
            "7 and 9 am" to listOf(7, 9),
            "1 tablet at 7 and 9 pm" to listOf(19, 21),
            "at 7, 9 and 11 pm" to listOf(19, 21, 23),
            "12 and 6 pm" to listOf(12, 18),
            "7 am and 9 pm" to listOf(7, 21),
            "8 and 2 pm" to listOf(8, 14, 20),
            "at 8 and 1 tablet at 9" to listOf(8, 9),
            "kl. 8 och kl. 20" to listOf(8, 20),
            "8 o'clock" to listOf(8),
            "aamulla 8" to listOf(8),
            "Burana 2.50 mg" to emptyList(),
            "kontrolli 12.3.2027" to emptyList(),
        )
        for ((note, hours) in expected) assertEquals(hours, hours(note), note)
    }

    /** As Gemini Nano does. */
    @Test
    fun `a clock time may be left out only when the dose has none`() {
        fun answerAt(at: String) =
            """{"kind":"schedule","name":null,"days":"every_day","weekdays":[],"every_days":null,"days_on":null,"days_off":null,""" +
                """"doses":[{"at":"$at","amount":"1 tabletti"}],"times_a_day":null,"amount_each_time":null,"for_days":null,""" +
                """"apart_from_others":false,"others_wait_minutes":null}"""
        assertNotNull(checkedSuggestion(answerAt("morning"), "1 tabletti aamulla"))
        refuses(answerAt("clock"), "1 tabletti klo 8")
    }

    @Test
    fun `a clock time is in the note`() {
        fun time(time: String, note: String) = (schedule(answer(*at(time to null)), note)?.doses as SuggestedDoses.AtTimes?)?.doses?.single()?.at
        for (note in listOf("klo 8", "klo 8.00", "08:00", "at 8 am", "1 tabletti klo 8 ja 20")) {
            assertEquals(DoseAt.Clock(LocalTime.of(8, 0)), time("08:00", note), note)
        }
        for (note in listOf(
            "klo 20",
            "klo 8 illalla",
            "at 8 pm",
            "8pm",
            "8 in the evening",
        )) {
            assertEquals(DoseAt.Clock(LocalTime.of(20, 0)), time("20:00", note), note)
        }
        assertEquals(DoseAt.Clock(LocalTime.of(7, 30)), time("07:30", "klo 7.30"))
        for (note in listOf("aamulla", "klo 9", "klo 8.30", "klo 18")) assertNull(time("08:00", note), note)
        assertNull(time("20:00", "klo 8"))
        assertNull(time("25:00", "klo 25"))
    }

    @Test
    fun `a name that isn't in the note is left out`() {
        fun name(name: String, note: String) = assertNotNull(schedule(answer("name" to JsonPrimitive(name)), note)).name
        assertEquals("Burana  400 mg", name("Burana  400 mg", "BURANA 400 mg\n1 tabletti"))
        assertNull(name("Panadol", "Burana, 1 tabletti"))
        assertNull(name(" ", "Burana, 1 tabletti"))
    }

    @Test
    fun `a wait for other medicines is in the note, or else left out`() {
        fun apart(minutes: Int?, note: String) =
            assertNotNull(schedule(answer("apart_from_others" to JsonPrimitive(true), "others_wait_minutes" to JsonPrimitive(minutes)), note)).apart
        val waits = listOf(
            30 to "1 tabletti 30 min ennen muita lääkkeitä",
            30 to "1 tabletti puoli tuntia ennen muita lääkkeitä",
            30 to "1 tabletti, muut puolen tunnin kuluttua",
            60 to "1 tabletti, muut lääkkeet tunnin kuluttua",
            60 to "1 tablet an hour before other medicines",
            90 to "1 tabletti, muut puolentoista tunnin kuluttua",
            120 to "1 tabletti, väli muihin 2 h",
            30 to "1 tablet half an hour before others",
            90 to "1 tabletti 1 1/2 h ennen muita",
            45 to "1 tabletti 45min ennen muita",
            60 to "1 tabletti 2 kertaa, tuntia ennen muita",
            120 to "1 tablet two hours before others",
            90 to "1 tablet one and a half hours before others",
            90 to "1 tablet an hour and a half before others",
            90 to "1 tabletti tunti ja puoli ennen muita",
            30 to "Ota yksi tabletti ja puoli tuntia myöhemmin muut lääkkeet",
            30 to "one tablet and half an hour later the others",
        )
        for ((minutes, note) in waits) assertEquals(Apart(minutes), apart(minutes, note), note)
        for ((minutes, note) in waits) assertEquals(Apart(null), apart(25, note), "$minutes, $note")
        assertEquals(Apart(null), apart(null, "1 tabletti ennen muita lääkkeitä"))
        assertEquals(Apart(null), apart(60, "1 tabletti 3 tuntia ennen muita"))
        // Longer than the app can hold the others back.
        assertEquals(Apart(null), apart(1440, "1 tabletti 24 tuntia ennen muita"))
        assertNull(assertNotNull(schedule(answer("others_wait_minutes" to JsonPrimitive(30)), "1 tabletti 30 min ennen aamiaista")).apart)
    }

    @Test
    fun `numbers are found as they are written`() {
        fun numbers(vararg of: String) = of.map { BigDecimal(it).setScale(4) }.toSet()
        assertEquals(numbers("1.5"), numbersIn("1 1/2"))
        assertEquals(numbers("0.5", "3"), numbersIn("½ tablettia 3 kertaa"))
        assertEquals(numbers("1", "2"), numbersIn("1-2"))
        assertEquals(emptySet(), numbersIn("1/0"))
        assertEquals(emptySet(), numbersIn("Ohjeen mukaan, once more".replace("once", "")))
    }

    /** The strictest provider refuses a schema that leaves a field optional or open. */
    @Test
    fun `the schema requires every field and allows no others`() {
        fun check(schema: JsonObject) {
            val properties = schema.getValue("properties").jsonObject
            assertEquals(properties.keys, schema.getValue("required").jsonArray.map { it.jsonPrimitive.content }.toSet())
            assertEquals(JsonPrimitive(false), schema["additionalProperties"])
        }
        check(ANSWER_SCHEMA)
        check(ANSWER_SCHEMA.getValue("properties").jsonObject.getValue("doses").jsonObject.getValue("items").jsonObject)
    }
}
