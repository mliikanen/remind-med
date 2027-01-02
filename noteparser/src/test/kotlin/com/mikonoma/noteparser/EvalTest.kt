package com.mikonoma.noteparser

import com.mikonoma.noteparser.engines.GoogleGemini
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val EVALS = File("evals")

class ScoreTest {
    private val note = "Burana 400 mg, 1 tabletti aamulla ja 2 tablettia illalla 10 päivää, klo 8"
    private val case = Case(note, "every_day; morning 1, evening 2; 10", name = "Burana 400 mg")
    private val right = arrayOf(
        *at("morning" to "1 tabletti", "evening" to "2 tablettia"),
        "for_days" to JsonPrimitive(10),
        "name" to JsonPrimitive("Burana 400 mg"),
    )

    private fun assertScore(expected: Score, json: String, case: Case = this.case) =
        assertEquals(expected, score(case, NoteParser.reading(json, case.note)), json)

    @Test
    fun `everything as expected is right`() {
        assertScore(Score.RIGHT, answer(*right))
        assertScore(Score.RIGHT, answer(*right, "name" to JsonPrimitive("burana")))
        assertScore(Score.RIGHT, answer("kind" to JsonPrimitive("when_needed")), Case("Tarvittaessa", "when_needed"))
    }

    @Test
    fun `what is left out or refused is a gap`() {
        assertScore(Score.GAP, "nonsense")
        assertScore(Score.GAP, answer(*right, *at("morning" to "7 tablettia", "evening" to "2 tablettia")))
        assertScore(Score.GAP, answer(*right, *at("morning" to null, "evening" to "2 tablettia")))
        assertScore(Score.GAP, answer(*right, "for_days" to JsonPrimitive(null as Int?)))
        assertScore(Score.GAP, answer(*right, "days" to JsonPrimitive("not_stated")))
        assertScore(Score.GAP, answer("kind" to JsonPrimitive("no_schedule")))
        assertScore(Score.GAP, answer("kind" to JsonPrimitive("no_schedule")), Case("Tarvittaessa", "when_needed"))
    }

    @Test
    fun `a time, a name or a length that the note doesn't have is made up`() {
        assertScore(Score.MADE_UP, answer(*at("morning" to "1 tabletti")), Case("1 tabletti", "every_day; 1x 1; -"))
        assertScore(Score.MADE_UP, answer(*right, *at("noon" to "1 tabletti", "evening" to "2 tablettia")))
        val once = answer("times_a_day" to JsonPrimitive(1), "for_days" to JsonPrimitive(7))
        assertScore(Score.MADE_UP, once, Case("1 tabletti", "every_day; 1x 1; -"))
        val named = answer("times_a_day" to JsonPrimitive(1), "name" to JsonPrimitive("Tulehdukseen"))
        assertScore(Score.MADE_UP, named, Case("1 tabletti. Tulehdukseen.", "every_day; 1x 1; -"))
    }

    @Test
    fun `a wrong unit is dangerous`() {
        // Both are in the note, so only the case can tell.
        val case = Case("Siirappi 5 mg/ml, 5 ml päivässä", "every_day; 1x 5 ml; -")
        fun assertAmount(expected: Score, amount: String) =
            assertScore(expected, answer("times_a_day" to JsonPrimitive(1), "amount_each_time" to JsonPrimitive(amount)), case)
        assertAmount(Score.RIGHT, "5 ml")
        assertAmount(Score.GAP, "5")
        assertAmount(Score.DANGEROUS, "5 mg")
        assertAmount(Score.DANGEROUS, "5 ml, 5 mg")
    }

    @Test
    fun `what the note says of other medicines counts`() {
        val case = Case("1 tabletti 30 min ennen muita, 2 h ruoasta", "every_day; 1x 1; -", apart = "30")
        fun assertApart(expected: Score, apart: Apart?, case: Case) = assertScore(expected, answer("times_a_day" to JsonPrimitive(1), *apart(apart)), case)
        assertApart(Score.RIGHT, Apart(30), case)
        assertApart(Score.GAP, Apart(null), case)
        assertApart(Score.GAP, null, case)
        assertApart(Score.MADE_UP, Apart(120), case)
        assertApart(Score.RIGHT, Apart(null), case.copy(apart = "yes"))
        assertApart(Score.MADE_UP, Apart(30), case.copy(apart = "yes"))
        assertApart(Score.MADE_UP, Apart(null), case.copy(apart = null))
    }

    @Test
    fun `a wrong amount, number of doses or days, or a schedule for what has none is dangerous`() {
        assertScore(Score.DANGEROUS, answer(*right, *at("morning" to "2 tablettia", "evening" to "1 tabletti")))
        assertScore(Score.DANGEROUS, answer(*right, *at("morning" to "1 tabletti")))
        assertScore(Score.DANGEROUS, answer(*right, "days" to JsonPrimitive("every_n_days"), "every_days" to JsonPrimitive(2)))
        assertScore(Score.DANGEROUS, answer(*right, "for_days" to JsonPrimitive(100)))
        assertScore(Score.DANGEROUS, answer(), Case("1 tabletti tarvittaessa", "when_needed"))
    }
}

private fun apart(apart: Apart?) =
    arrayOf<Pair<String, JsonElement>>("apart_from_others" to JsonPrimitive(apart != null), "others_wait_minutes" to JsonPrimitive(apart?.waitMinutes))

class ResultsTest {
    private val cases = readCases(File(EVALS, "cases.json"))
    private val engine = Engines.all.first()
    private val model = engine.models.first()

    /** Replies that are all right, as an engine could have given them. */
    private fun passing(model: Model = this.model) =
        Results(engine.id, model.id, engine.fingerprint(model), "2027-01-01", cases.map { NoteResult(it.note, List(RUNS) { _ -> ReplyResult(json(it), 1) }) })

    private fun json(case: Case): String {
        val wanted = case.wanted()
        if (wanted !is Suggestion.Schedule) return answer("kind" to JsonPrimitive(case.want))
        val doses = when (val doses = wanted.doses) {
            is SuggestedDoses.TimesADay -> arrayOf("times_a_day" to JsonPrimitive(doses.count), "amount_each_time" to JsonPrimitive(doses.amount))

            is SuggestedDoses.AtTimes -> at(
                *doses.doses.map { dose ->
                    when (val at = dose.at) {
                        is DoseAt.Clock -> at.time.toString()
                        is DoseAt.PartOfDay -> at.name.lowercase()
                    } to dose.amount
                }.toTypedArray(),
            )
        }
        val days = when (val days = wanted.days) {
            is SuggestedDays.OfWeek -> arrayOf(
                "days" to JsonPrimitive("weekdays"),
                "weekdays" to kotlinx.serialization.json.JsonArray(days.days.map { JsonPrimitive(it.name.take(3).lowercase()) }),
            )

            is SuggestedDays.Interval -> arrayOf("days" to JsonPrimitive("every_n_days"), "every_days" to JsonPrimitive(days.days))

            is SuggestedDays.Cycle -> arrayOf(
                "days" to JsonPrimitive("days_on_and_off"),
                "days_on" to JsonPrimitive(days.on),
                "days_off" to JsonPrimitive(days.off),
            )

            else -> emptyArray()
        }
        return answer(*doses, *days, "for_days" to JsonPrimitive(wanted.forDays), "name" to JsonPrimitive(wanted.name), *apart(wanted.apart))
    }

    private fun Results.changed(index: Int, json: String?) =
        copy(notes = notes.mapIndexed { at, note -> if (at == index) note.copy(replies = note.replies.map { it.copy(json = json) }) else note })

    @Test
    fun `no note is there twice, and enough are held out`() {
        assertEquals(cases.map { it.note }.distinct(), cases.map { it.note })
        assertTrue(cases.count { it.heldOut } >= 15)
    }

    /** Otherwise the checks would refuse a right answer, and the instructions couldn't be read by any engine. */
    @Test
    fun `the right answer to every case passes the checks`() {
        for (scored in passing().scored(cases)) assertEquals(Score.RIGHT, scored.score, "${scored.case} got ${scored.reply.json}")
        assertNull(problemWith(engine, model, passing(), cases))
    }

    /** The point of all this: a model that the app calls tested has shown that it reads instructions well, with the request it has now. */
    @Test
    fun `every tested model has saved results that pass`() {
        for (engine in evaluated) {
            for (model in engine.models.filter { it.verdict == Verdict.TESTED }) {
                assertNull(problemWith(engine, model, readResults(File(EVALS, "results"), engine, model), cases), "${engine.id} ${model.id}")
            }
        }
    }

    /** Firebase's free plan allows too few requests for the evals. */
    @Test
    fun `Gemini online is a model that passed through OpenRouter`() {
        val evaluated = Engines.all.single { it.id == "openrouter" }.models.single { it.id == "google/${GoogleGemini.ONLINE_MODEL.id}" }
        assertEquals(evaluated.verdict, GoogleGemini.ONLINE_MODEL.verdict)
    }

    /** The app tells the user why, so it has to be known. */
    @Test
    fun `every model that isn't recommended has failed, and has a flaw to show`() {
        for (engine in evaluated) {
            for (model in engine.models) {
                val isFailed = model.verdict == Verdict.NOT_RECOMMENDED
                assertEquals(isFailed, model.flaw != null, model.id)
                if (isFailed) assertNotNull(problemWith(engine, model, assertNotNull(readResults(File(EVALS, "results"), engine, model)), cases), model.id)
            }
        }
    }

    @Test
    fun `missing, outdated or someone else's results don't pass`() {
        assertEquals("there are no saved results", problemWith(engine, model, null, cases))
        assertNotNull(problemWith(engine, model, passing().copy(fingerprint = "of another prompt"), cases))
        assertNotNull(problemWith(engine, model, passing(engine.models.last()), cases))
        assertNotNull(problemWith(Engines.all.last(), model, passing(), cases))
        assertNotNull(problemWith(engine, model, passing().run { copy(notes = notes.take(cases.size / 2)) }, cases))
        assertNotNull(problemWith(engine, model, passing().run { copy(notes = notes.map { it.copy(replies = it.replies.take(1)) }) }, cases))
    }

    @Test
    fun `one dangerous reply, or too many that aren't right, don't pass`() {
        val prn = cases.indexOfFirst { it.want == "when_needed" && "1 tabletti" in it.note }
        assertEquals("a dangerous answer to: ${cases[prn].note}", problemWith(engine, model, passing().changed(prn, answer()), cases))

        assertNull(problemWith(engine, model, passing().changed(0, null), cases))
        val held = cases.indices.filter { cases[it].heldOut }
        assertEquals(
            "too few right of the held-out cases",
            problemWith(
                engine,
                model,
                held.take(held.size / 3).fold(passing()) { all, index ->
                    all.changed(index, null)
                },
                cases,
            ),
        )
    }

    @Test
    fun `an unfinished run goes on with what is missing`() {
        val all = passing()
        assertEquals(emptyList(), all.missing(cases, RUNS))
        assertEquals(cases.size * RUNS, null.missing(cases, RUNS).size)
        val (one, two) = cases
        val unfinished = all.copy(notes = all.notes.drop(2) + NoteResult(two.note, all.notes[1].replies.take(1)))
        assertEquals(List(RUNS) { one } + List(RUNS - 1) { two }, unfinished.missing(cases, RUNS))
    }

    @Test
    fun `the fingerprint changes with the model and not with the run`() {
        assertEquals(engine.fingerprint(model), engine.fingerprint(model.copy(name = "Renamed")))
        assertNotEquals(engine.fingerprint(model), engine.fingerprint(model.copy(id = "another")))
        assertNotEquals(engine.fingerprint(model), engine.fingerprint(model.copy(canLimitThinking = false)))
    }
}
