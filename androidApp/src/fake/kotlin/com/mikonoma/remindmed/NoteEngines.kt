package com.mikonoma.remindmed

import com.mikonoma.noteparser.ApiKey
import com.mikonoma.noteparser.EncryptedHttp
import com.mikonoma.noteparser.Engine
import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.Engines
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Http
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.KeyHint
import com.mikonoma.noteparser.Question
import kotlinx.coroutines.delay
import java.io.IOException

val noteEngines: List<Engine> get() = listOf(ScriptedEngine) + Engines.offered

val noteHttp: Http = EncryptedHttp().let { real -> Http { if (it.url == ScriptedEngine.URL) ScriptedEngine.reply(it) else real.send(it) } }

/**
 * Answers a few notes without a network, for Maestro. Any key works but `refused`. Of other notes, `offline` has no connection, `slow`
 * never gets an answer, and the rest have no schedule.
 */
private object ScriptedEngine : Engine {
    const val URL = "scripted"
    private const val OK = 200
    private const val SLOW_MS = 60_000L

    override val id = "scripted"
    override val name = "Scripted"
    override val model = "scripted"
    override val keyHint = KeyHint("nowhere", "Any key but “refused” works.")

    override fun withModel(model: String) = this

    override fun request(question: Question, key: ApiKey) = HttpRequest(URL, mapOf("key" to key.value), question.note)

    override fun answer(response: HttpResponse): EngineReply =
        if (response.status == OK) EngineReply.Text(response.body) else EngineReply.Failure(FailureKind.KEY_REFUSED)

    suspend fun reply(request: HttpRequest): HttpResponse {
        val note = request.body
        if (request.headers["key"] == "refused") return HttpResponse(0, "")
        if (note == "offline") throw IOException("Scripted to be offline")
        if (note == "slow") delay(SLOW_MS)
        return HttpResponse(OK, ANSWERS.entries.find { it.key in note }?.value ?: answer("no_schedule", days = "not_stated"))
    }

    private val ANSWERS = mapOf(
        "1 tabletti aamulla ja 2 tablettia illalla" to answer(
            doses = """{"at":"morning","clock":null,"amount":"1 tabletti"},{"at":"evening","clock":null,"amount":"2 tablettia"}""",
            forDays = 10,
        ),
        "3 kertaa" to answer(timesADay = 3, amount = "1 tabletti"),
        "tarvittaessa" to answer("when_needed", days = "not_stated"),
    )

    private fun answer(
        kind: String = "schedule",
        days: String = "every_day",
        doses: String = "",
        timesADay: Int? = null,
        amount: String? = null,
        forDays: Int? = null,
    ) = """{"kind":"$kind","name":null,"days":"$days","weekdays":[],"every_days":null,"days_on":null,"days_off":null,"doses":[$doses],""" +
        """"times_a_day":$timesADay,"amount_each_time":${amount?.let { "\"$it\"" }},"for_days":$forDays}"""
}
