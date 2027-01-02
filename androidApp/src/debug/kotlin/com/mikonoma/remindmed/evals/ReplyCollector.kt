package com.mikonoma.remindmed.evals

import com.mikonoma.noteparser.EngineReply
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.NoteParser
import com.mikonoma.noteparser.Question
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

/** What `noteparser:eval` takes with `--replies`. */
@Serializable
data class CollectedNote(val note: String, val replies: List<CollectedReply>)

/** [json] is null if the model refused, or its answer couldn't be read. */
@Serializable
data class CollectedReply(val json: String?, val ms: Long, val inputTokens: Int, val outputTokens: Int)

/** Reads each of the notes in [folder] three times, and saves every reply at once, so that it can go on later from where it ended. */
class ReplyCollector(folder: File, model: String, private val ask: suspend (Question) -> EngineReply) {
    private val notes = File(folder, "notes.json")
    private val replies = File(folder, "$model.json")
    private val status = File(folder, "$model.status")
    private val _progress = MutableStateFlow("")
    val progress: StateFlow<String> = _progress

    /** Ends with "done", or "stopped" and why. */
    suspend fun collect() = withContext(Dispatchers.IO) {
        val wanted = Json.decodeFromString<List<String>>(notes.readText())
        val all = (if (replies.exists()) Json.decodeFromString<List<CollectedNote>>(replies.readText()) else emptyList())
            .associateTo(LinkedHashMap()) { it.note to it.replies }
        while (true) {
            val note = wanted.find { all[it].orEmpty().size < RUNS } ?: return@withContext show("done")
            show("${all.values.sumOf { it.size }} of ${wanted.size * RUNS}")
            when (val reply = reply(note)) {
                is Collected.Reply -> all[note] = all[note].orEmpty() + reply.reply
                is Collected.Stopped -> return@withContext show("stopped: ${reply.kind}")
            }
            replies.writeText(Json.encodeToString(all.map { CollectedNote(it.key, it.value) }))
        }
    }

    private fun show(text: String) {
        _progress.value = text
        status.writeText(text)
    }

    private sealed interface Collected {
        class Reply(val reply: CollectedReply) : Collected

        class Stopped(val kind: FailureKind) : Collected
    }

    /** A failure says nothing about how well the model reads, so it is tried again. */
    private suspend fun reply(note: String): Collected {
        var last = FailureKind.OTHER
        repeat(ATTEMPTS) { attempt ->
            val (reply, time) = measureTimedValue { withTimeoutOrNull(LIMIT) { ask(NoteParser.question(note)) } }
            val ms = time.inWholeMilliseconds
            when (reply) {
                null -> last = FailureKind.TIMED_OUT

                is EngineReply.Text -> return Collected.Reply(CollectedReply(reply.json, ms, reply.usage?.input ?: 0, reply.usage?.output ?: 0))

                is EngineReply.Failure -> {
                    if (reply.kind == FailureKind.UNREADABLE) return Collected.Reply(CollectedReply(null, ms, 0, 0))
                    last = reply.kind
                }
            }
            if (attempt < ATTEMPTS - 1) delay(WAIT * (attempt + 1))
        }
        return Collected.Stopped(last)
    }

    private companion object {
        const val RUNS = 3
        const val ATTEMPTS = 4
        val LIMIT = 30.seconds
        val WAIT = 10.seconds
    }
}
