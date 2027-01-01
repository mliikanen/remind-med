package com.mikonoma.noteparser

import com.mikonoma.noteparser.engines.Anthropic
import com.mikonoma.noteparser.engines.Gemini
import com.mikonoma.noteparser.engines.Mistral
import com.mikonoma.noteparser.engines.OpenAi
import com.mikonoma.noteparser.engines.OpenRouter

/** Every engine there is. Adding one takes a line here, and nothing else in existing code. */
object Engines {
    /** An engine is a candidate until its saved eval results pass, which a test checks. The app shows only the offered ones. */
    enum class Status { OFFERED, CANDIDATE }

    data class Entry(val engine: Engine, val status: Status)

    val all: List<Entry> = listOf(
        Entry(OpenRouter(), Status.CANDIDATE),
        Entry(Gemini(), Status.CANDIDATE),
        Entry(Mistral(), Status.CANDIDATE),
        Entry(OpenAi(), Status.CANDIDATE),
        Entry(Anthropic(), Status.CANDIDATE),
    )

    val offered: List<Engine> get() = all.filter { it.status == Status.OFFERED }.map { it.engine }
}
