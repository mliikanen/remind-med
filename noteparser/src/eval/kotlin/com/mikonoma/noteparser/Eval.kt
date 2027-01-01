package com.mikonoma.noteparser

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.Properties
import kotlin.system.exitProcess
import kotlin.time.measureTimedValue

/** `./gradlew :noteparser:eval --engine=<id>`. docs/adding-an-engine.md explains it. */
fun main(args: Array<String>) {
    val options = args.associate { it.removePrefix("--").substringBefore("=") to it.substringAfter("=", "") }
    try {
        runBlocking { run(plan(options)) }
    } catch (e: Problem) {
        System.err.println(e.message)
        exitProcess(1)
    }
}

private val EVALS = File("evals")
private val RESULTS = File(EVALS, "results")
private val KEYS = File(System.getProperty("user.home"), ".config/remind-med/eval-keys.properties")

/** What to run, once the command makes sense. */
private class Plan(val engine: Engine, val models: List<String>, val key: ApiKey, val ownCases: File?, val isSaving: Boolean, val pace: Pace)

/** How many times each note is read, and how many are read at once. Free plans allow few requests. */
private class Pace(val runs: Int, val atOnce: Int)

private class Problem(message: String) : Exception(message)

private fun demand(isRight: Boolean, problem: () -> String) {
    if (!isRight) throw Problem(problem())
}

private fun plan(options: Map<String, String>): Plan {
    val engine = Engines.all.map { it.engine }.find { it.id == options["engine"] }
        ?: throw Problem("Choose an engine with --engine=<id>: ${Engines.all.joinToString { it.engine.id }}")
    val isSaving = "save" in options
    val own = options["cases"]?.let { File(it, "cases.json") }
    val models = options["model"]?.split(",") ?: listOf(engine.model)
    demand(!isSaving || own == null) { "Your own cases are never saved, so --cases can't be used with --save." }
    demand(!isSaving || models == listOf(engine.model)) { "Only ${engine.model} can be saved, as it is the model the app would use." }
    val pace = Pace(options.number("runs") ?: RUNS, options.number("at-once") ?: AT_ONCE)
    demand(!isSaving || pace.runs == RUNS) { "Only results with $RUNS runs can be saved." }
    val key = key(engine) ?: throw Problem("Add a line ${engine.id}=<your key> to $KEYS")
    return Plan(engine, models, key, own, isSaving, pace)
}

private fun Map<String, String>.number(name: String): Int? = this[name]?.let { text ->
    text.toIntOrNull()?.takeIf { it > 0 } ?: throw Problem("--$name has to be a number above 0.")
}

private suspend fun run(plan: Plan) {
    val cases = readCases(plan.ownCases ?: File(EVALS, "cases.json"))
    val measured = plan.models.map { model ->
        val engine = plan.engine.withModel(model)
        measure(engine, plan.key, cases, plan.pace).also { showMistakes(it, cases) } to engine
    }
    if (plan.isSaving) measured.single().first.write(RESULTS)
    val saved = if (plan.ownCases == null) Engines.all.mapNotNull { readResults(RESULTS, it.engine.id) } else emptyList()
    report((saved + measured.map { it.first }).distinct(), cases)
    if (plan.ownCases != null) return
    for ((results, engine) in measured) println("${engine.model} " + (problemWith(engine, results, cases)?.let { "doesn't pass: $it" } ?: "passes"))
}

private fun showMistakes(results: Results, cases: List<Case>) {
    println("\n${results.model}: every answer that isn't right")
    for (scored in results.scored(cases).filter { it.score != Score.RIGHT }) {
        println("${scored.score}\n  ${scored.case.note}\n  want ${scored.case.want}\n  got  ${scored.reply.json}")
    }
}

private fun key(engine: Engine): ApiKey? {
    if (!KEYS.exists()) return null
    val keys = Properties().apply { KEYS.inputStream().use(::load) }
    return keys.getProperty(engine.id)?.let(ApiKey::of)
}

private const val AT_ONCE = 4
private const val ATTEMPTS = 5
private const val FIRST_WAIT_MS = 2_000L

/** Stops if the engine can't be used, as that says nothing about how well it reads. */
private suspend fun measure(engine: Engine, key: ApiKey, cases: List<Case>, pace: Pace): Results = coroutineScope {
    println("${engine.name} ${engine.model}: ${cases.size} notes, ${pace.runs} times each")
    // Before the rest, so that a wrong key costs one request.
    ask(engine, key, cases.first().note)
    val permits = Semaphore(pace.atOnce)
    val notes = cases.map { case ->
        async { NoteResult(case.note, List(pace.runs) { async { permits.withPermit { ask(engine, key, case.note) } } }.awaitAll()) }
    }.awaitAll()
    Results(engine.id, engine.model, engine.fingerprint(), LocalDate.now().toString(), notes)
}

private val WORTH_A_RETRY = setOf(FailureKind.TOO_MANY_REQUESTS, FailureKind.NO_CONNECTION, FailureKind.TIMED_OUT, FailureKind.OTHER)

private suspend fun ask(engine: Engine, key: ApiKey, note: String): ReplyResult {
    val parser = NoteParser()
    var wait = FIRST_WAIT_MS
    repeat(ATTEMPTS) { attempt ->
        val (reply, time) = measureTimedValue { parser.ask(note, engine, key) }
        val ms = time.inWholeMilliseconds
        when {
            reply is EngineReply.Text -> return ReplyResult(reply.json, ms, reply.usage?.input ?: 0, reply.usage?.output ?: 0)

            reply == EngineReply.Failure(FailureKind.UNREADABLE) -> return ReplyResult(null, ms)

            (reply as EngineReply.Failure).kind !in WORTH_A_RETRY || attempt == ATTEMPTS - 1 -> throw Problem(
                "${engine.model}: ${reply.kind}. Nothing was saved.",
            )
        }
        delay(wait)
        wait *= 2
    }
    error("Not reached")
}

private const val PERCENT = 100
private const val LINE = "%-26s%-12s%8s%10s%7s%9s%11s%9s%16s"
private const val MILLION = 1_000_000
private const val THOUSAND_NOTES = 1_000

private fun report(all: List<Results>, cases: List<Case>) {
    val prices = Json.decodeFromString<Map<String, List<Double>>>(File(EVALS, "prices.json").readText())
    println("\n" + LINE.format("model", "date", "right", "held out", "gap", "made up", "dangerous", "seconds", "$ / 1000 notes"))
    for (results in all) {
        val scored = results.scored(cases)
        if (scored.isEmpty()) continue
        val seconds = scored.map { it.reply.ms }.sorted()[scored.size / 2] / THOUSAND_NOTES.toDouble()
        val cost = prices[results.model]?.let { (input, output) ->
            "%.2f".format(scored.map { it.reply.inputTokens * input + it.reply.outputTokens * output }.average() / MILLION * THOUSAND_NOTES)
        }
        fun List<Scored>.percent(score: Score) = "%.0f %%".format(share(score) * PERCENT)
        println(
            LINE.format(
                results.model,
                results.date,
                scored.percent(Score.RIGHT),
                scored.filter { it.case.heldOut }.percent(Score.RIGHT),
                scored.percent(Score.GAP),
                scored.percent(Score.MADE_UP),
                scored.percent(Score.DANGEROUS),
                "%.1f".format(seconds),
                cost ?: "?",
            ),
        )
    }
}
