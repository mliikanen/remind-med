package com.mikonoma.remindmed

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.Catalogue
import com.mikonoma.noteparser.Connection
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Flaw
import com.mikonoma.noteparser.Http
import com.mikonoma.noteparser.HttpEngine
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.ListedModel
import com.mikonoma.noteparser.Listing
import com.mikonoma.noteparser.Model
import com.mikonoma.noteparser.Price
import com.mikonoma.noteparser.Question
import com.mikonoma.noteparser.Verdict
import kotlinx.coroutines.delay
import java.io.IOException

val noteEngines: List<Engine> = listOf(ScriptedEngine)

val noteHttp: Http = Http(ScriptedEngine::reply)

fun scriptedAnswer(note: String): String = ScriptedEngine.answerTo(note)

/**
 * Answers a few notes without a network, for Maestro. [ScriptedApproval] stands in for the browser. Of other notes, `offline` has
 * no connection, `busy` is one too many, `slow` never gets an answer, and the rest have no schedule. The model "Withdrawn" is gone, and "Paid" has no credit.
 */
private object ScriptedEngine : HttpEngine {
    private const val URL = "scripted"
    private const val KEY_URL = "scripted-key"
    private const val LIST_URL = "scripted-list"
    private const val OK = 200
    private const val SLOW_MS = 60_000L

    override val id = "scripted"
    override val name = "Scripted"
    override val models = listOf(
        Model("free", "Scripted Free", Verdict.TESTED, Price(0.0, 0.0)),
        Model("paid", "Scripted Paid", Verdict.TESTED, Price(0.1, 0.5)),
        Model("withdrawn", "Scripted Withdrawn", Verdict.TESTED, Price(1.0, 40.0)),
        Model("careless", "Scripted Careless", Verdict.NOT_RECOMMENDED, Price(0.0, 0.0), flaw = Flaw.WRONG_DAYS),
    )
    override val connection = object : Connection.SignIn {
        override val keysPage = "https://localhost/keys"
        override val creditPage = "https://localhost/credit"

        override fun page(challenge: String, state: String, returnTo: String) = "${ScriptedApproval.ADDRESS}?state=$state"

        override fun exchange(code: String, verifier: String) = HttpRequest(KEY_URL, emptyMap(), code)

        override fun key(response: HttpResponse) = ApiKey.of(response.body)
    }

    override val catalogue = object : Catalogue {
        override val requests = listOf(HttpRequest(LIST_URL, emptyMap(), body = null))

        override fun read(responses: List<HttpResponse>) = Listing(
            models.map { ListedModel(it.id, it.name, "Scripted", checkNotNull(it.price), canLimitThinking = true, added = 1) } +
                ListedModel("unknown", "Somebody's Model", "Somebody", Price(0.0, 0.0), canLimitThinking = true, added = 1),
            leftOut = 2,
        )
    }

    override fun request(question: Question, model: Model, key: ApiKey) = HttpRequest(URL, mapOf("model" to model.id), question.note)

    override fun answer(response: HttpResponse): EngineReply =
        if (response.status == OK) EngineReply.Text(response.body) else EngineReply.Failure(FailureKind.valueOf(response.body))

    suspend fun reply(request: HttpRequest): HttpResponse {
        val note = request.body.orEmpty()
        if (request.url == LIST_URL) return HttpResponse(OK, "")
        if (request.url == KEY_URL) return HttpResponse(OK, "scripted-key-123456")
        if (request.headers["model"] == "withdrawn") return HttpResponse(0, FailureKind.MODEL_GONE.name)
        if (request.headers["model"] == "paid") return HttpResponse(0, FailureKind.NO_CREDIT.name)
        if (note == "busy") return HttpResponse(0, FailureKind.TOO_MANY_REQUESTS.name)
        if (note == "offline") throw IOException("Scripted to be offline")
        if (note == "slow") delay(SLOW_MS)
        return HttpResponse(OK, answerTo(note))
    }

    fun answerTo(note: String) = ANSWERS.entries.find { it.key in note }?.value ?: answer("no_schedule", days = "not_stated")

    private val ANSWERS = mapOf(
        "1 tabletti aamulla ja 2 tablettia illalla" to answer(
            doses = """{"at":"morning","clock":null,"amount":"1 tabletti"},{"at":"evening","clock":null,"amount":"2 tablettia"}""",
            forDays = 10,
        ),
        "ennen muita" to answer(doses = """{"at":"morning","clock":null,"amount":"1 tabletti"}""", isApart = true),
        "joka kolmas" to answer(
            days = "every_n_days",
            everyDays = 3,
            doses = """{"at":"morning","clock":null,"amount":"1 tabletti"},{"at":"evening","clock":null,"amount":"1 tabletti"}""",
            forDays = 10,
            isApart = true,
        ),
        "maanantaisin" to answer(days = "weekdays", weekday = "mon", doses = """{"at":"morning","clock":null,"amount":"1 tabletti"}"""),
        "3 kertaa" to answer(timesADay = 3, amount = "1 tabletti"),
        "tarvittaessa" to answer("when_needed", days = "not_stated"),
    )

    private fun answer(
        kind: String = "schedule",
        days: String = "every_day",
        weekday: String? = null,
        everyDays: Int? = null,
        doses: String = "",
        timesADay: Int? = null,
        amount: String? = null,
        forDays: Int? = null,
        isApart: Boolean = false,
    ) = """{"kind":"$kind","name":null,"days":"$days","weekdays":[${weekday?.let {
        "\"$it\""
    }.orEmpty()}],"every_days":$everyDays,"days_on":null,"days_off":null,"doses":[$doses],""" +
        """"times_a_day":$timesADay,"amount_each_time":${amount?.let {
            "\"$it\""
        }},"for_days":$forDays,"apart_from_others":$isApart,"others_wait_minutes":null}"""
}
