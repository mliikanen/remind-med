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
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess
import kotlin.time.measureTimedValue

/** `./gradlew :noteparser:eval --engine=<id> --model=<id>`, or without a model to score the saved results again. docs/adding-an-engine.md explains it. */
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
private class Plan(
    val engine: Engine,
    val models: List<Model>,
    val key: ApiKey?,
    val ownCases: File?,
    val isSaving: Boolean,
    val pace: Pace,
    /** What a phone collected. Null asks the engine instead. */
    val replies: List<NoteResult>?,
)

/** How many times each note is read, and how many are read at once. Free plans allow few requests. */
private class Pace(val runs: Int, val atOnce: Int)

private class Problem(message: String) : Exception(message)

private fun demand(isRight: Boolean, problem: () -> String) {
    if (!isRight) throw Problem(problem())
}

private fun plan(options: Map<String, String>): Plan {
    val engine = evaluated.find { it.id == options["engine"] }
        ?: throw Problem("Choose an engine with --engine=<id>: ${evaluated.joinToString { it.id }}")
    val isSaving = "save" in options
    val own = options["cases"]?.let { File(it, "cases.json") }
    val listed = engine.models.associateBy { it.id }
    val wanted = options["model"]?.split(",").orEmpty()
    val models = wanted.map { listed[it] ?: Model(it, it, Verdict.CANDIDATE) }
    demand(!isSaving || own == null) { "Your own cases are never saved, so --cases can't be used with --save." }
    demand(!isSaving || wanted.all { it in listed }) { "Only models that are listed in the engine can be saved." }
    val pace = Pace(options.number("runs") ?: RUNS, options.number("at-once") ?: AT_ONCE)
    demand(!isSaving || pace.runs == RUNS) { "Only results with $RUNS runs can be saved." }
    val replies = options["replies"]?.let { Json.decodeFromString<List<NoteResult>>(File(it).readText()) }
    demand(models.isEmpty() || (engine is DirectEngine) == (replies != null)) { "Use scripts/eval-on-phone.sh for ${GeminiParts.id}, and only for it." }
    demand(replies == null || models.size == 1) { "Collected replies are of one model." }
    val key = if (models.isEmpty() || engine is DirectEngine) null else key(engine)
    return Plan(engine, models, key, own, isSaving, pace, replies)
}

private fun Map<String, String>.number(name: String): Int? = this[name]?.let { text ->
    text.toIntOrNull()?.takeIf { it > 0 } ?: throw Problem("--$name has to be a number above 0.")
}

private suspend fun run(plan: Plan) {
    val cases = readCases(plan.ownCases ?: File(EVALS, "cases.json"))
    val measured = plan.models.map { model ->
        (plan.replies?.let { collected(plan, model, it) } ?: measure(plan, model, cases)).also { results ->
            showMistakes(results, cases)
            if (plan.isSaving) results.write(RESULTS)
        } to model
    }
    val shown = evaluated.flatMap { engine -> engine.models.mapNotNull { readResults(RESULTS, engine, it) } }.filter { plan.ownCases == null }
    report((shown + measured.map { it.first }).distinct(), cases)
    if (plan.ownCases != null) return
    val unsaved = measured.map { (results, model) -> model to results }
    val saved = plan.engine.models.filter { it !in plan.models }.mapNotNull { model -> readResults(RESULTS, plan.engine, model)?.let { model to it } }
    for ((model, results) in saved + unsaved) {
        println("${model.id} " + (problemWith(plan.engine, model, results, cases)?.let { "doesn't pass: $it" } ?: "passes"))
    }
}

private fun collected(plan: Plan, model: Model, replies: List<NoteResult>) =
    Results(plan.engine.id, model.id, plan.engine.fingerprint(model), LocalDate.now().toString(), replies)

private fun showMistakes(results: Results, cases: List<Case>) {
    println("\n${results.model}: every answer that isn't right")
    for (scored in results.scored(cases).filter { it.score != Score.RIGHT }) {
        println(scored.score)
        println("  ${scored.case.note}")
        println("  want ${scored.case.want}")
        println("  got  ${scored.reply.json}")
    }
}

private fun key(engine: Engine): ApiKey {
    val keys = Properties().apply { if (KEYS.exists()) KEYS.inputStream().use(::load) }
    return keys.getProperty(engine.id)?.let(ApiKey::of) ?: throw Problem("Add a line ${engine.id}=<your key> to $KEYS")
}

private const val AT_ONCE = 4
private const val ATTEMPTS = 5
private const val FIRST_WAIT_MS = 2_000L

/**
 * Reads each note until it has enough replies, going on from the saved results if they are of the same request. If the model stays too busy, it
 * ends with the replies it got, so that they aren't paid for twice.
 */
private suspend fun measure(plan: Plan, model: Model, cases: List<Case>): Results = coroutineScope {
    val (engine, pace) = plan.engine to plan.pace
    val fingerprint = engine.fingerprint(model)
    val earlier = if (plan.isSaving) readResults(RESULTS, engine, model)?.takeIf { it.fingerprint == fingerprint } else null
    val missing = earlier.missing(cases, pace.runs)
    println("${engine.name} ${model.id}: ${cases.size} notes, ${pace.runs} times each, ${missing.size} replies to go")
    val permits = Semaphore(pace.atOnce)
    val isBusy = AtomicBoolean()
    val replies = missing.map { case ->
        async {
            permits.withPermit {
                val reply = if (isBusy.get()) null else ask(plan, model, case.note)
                if (reply == null) isBusy.set(true)
                case.note to reply
            }
        }
    }.awaitAll()
    val left = replies.count { it.second == null }
    if (left > 0) println("${model.id} is too busy: $left replies are missing. " + if (plan.isSaving) "Run it again to go on." else "")
    val all =
        earlier?.notes.orEmpty().flatMap { note -> note.replies.map { note.note to it } } + replies.mapNotNull { (note, reply) -> reply?.let { note to it } }
    val notes = all.groupBy({ it.first }, { it.second }).map { (note, its) -> NoteResult(note, its) }
    Results(engine.id, model.id, fingerprint, LocalDate.now().toString(), notes)
}

private val WORTH_A_RETRY = setOf(FailureKind.TOO_MANY_REQUESTS, FailureKind.NO_CONNECTION, FailureKind.TIMED_OUT, FailureKind.OTHER)

/** Null if it is still too busy after a few attempts. Any other failure ends everything, as it says nothing about how well the model reads. */
private suspend fun ask(plan: Plan, model: Model, note: String): ReplyResult? {
    val parser = NoteParser()
    var wait = FIRST_WAIT_MS
    repeat(ATTEMPTS) { attempt ->
        val (reply, time) = measureTimedValue { parser.ask(note, plan.engine, model, plan.key) }
        val ms = time.inWholeMilliseconds
        when (reply) {
            is EngineReply.Text -> return ReplyResult(reply.json, ms, reply.usage?.input ?: 0, reply.usage?.output ?: 0)

            is EngineReply.Failure -> {
                if (reply.kind == FailureKind.UNREADABLE) return ReplyResult(null, ms)
                if (reply.kind == FailureKind.TOO_MANY_REQUESTS && attempt == ATTEMPTS - 1) return null
                if (reply.kind !in WORTH_A_RETRY || attempt == ATTEMPTS - 1) throw Problem("${model.id}: ${reply.kind}. Nothing new of it was saved.")
            }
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
