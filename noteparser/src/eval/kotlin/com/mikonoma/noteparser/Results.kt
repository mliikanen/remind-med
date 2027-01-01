package com.mikonoma.noteparser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/** What an engine answered, kept as it came, so that anyone can read it and it can be scored again. */
@Serializable
data class Results(val engine: String, val model: String, val fingerprint: String, val date: String, val notes: List<NoteResult>)

@Serializable
data class NoteResult(val note: String, val replies: List<ReplyResult>)

/** [json] is null if the engine refused, or its answer was cut off. */
@Serializable
data class ReplyResult(val json: String? = null, val ms: Long, val inputTokens: Int = 0, val outputTokens: Int = 0)

private val format = Json { prettyPrint = true }

fun Results.write(folder: File) = File(folder, "$engine.json").writeText(format.encodeToString(Results.serializer(), this) + "\n")

fun readResults(folder: File, engine: String): Results? =
    File(folder, "$engine.json").takeIf { it.exists() }?.let { Json.decodeFromString(Results.serializer(), it.readText()) }

/** Changes with anything that could change an engine's answers: the instructions, the schema, the model and its settings. */
fun Engine.fingerprint(): String {
    val request = request(NoteParser.question("1 tabletti aamulla"), checkNotNull(ApiKey.of("no-key")))
    val content = request.url + request.headers.toSortedMap() + request.body
    return MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) }
}

class Scored(val case: Case, val reply: ReplyResult, val score: Score)

/** Scores the replies with the checks and cases as they are now. Notes that are no longer a case are left out. */
fun Results.scored(cases: List<Case>): List<Scored> = notes.flatMap { result ->
    val case = cases.find { it.note == result.note } ?: return@flatMap emptyList()
    result.replies.map { reply ->
        val reading = reply.json?.let { NoteParser.reading(it, case.note) } ?: Reading.Failed(FailureKind.UNREADABLE)
        Scored(case, reply, score(case, reading))
    }
}

fun List<Scored>.share(score: Score): Double = if (isEmpty()) 0.0 else count { it.score == score }.toDouble() / size

const val RUNS = 3
private const val ENOUGH_RIGHT = 0.8

/** A case may be added without running every engine again, but most have to be there. */
private const val ENOUGH_CASES = 0.8

/** Why an engine with these [results] can't be offered, or null if it can. */
fun problemWith(engine: Engine, results: Results?, cases: List<Case>): String? {
    if (results == null) return "there are no saved results"
    if (results.engine != engine.id || results.model != engine.model) return "the results are of ${results.engine} ${results.model}"
    if (results.fingerprint != engine.fingerprint()) return "the results are from before the request changed"
    val scored = results.scored(cases)
    val complete = scored.groupBy { it.case }.filterValues { it.size >= RUNS }.size
    if (complete < ENOUGH_CASES * cases.size) return "only $complete of ${cases.size} cases have $RUNS replies"
    scored.find { it.score == Score.DANGEROUS }?.let { return "a dangerous answer to: ${it.case.note}" }
    for ((name, part) in listOf("all" to scored, "held-out" to scored.filter { it.case.heldOut })) {
        if (part.share(Score.RIGHT) < ENOUGH_RIGHT) return "too few right of the $name cases"
    }
    return null
}
