package com.mikonoma.noteparser

import com.mikonoma.noteparser.engines.Anthropic
import com.mikonoma.noteparser.engines.Gemini
import com.mikonoma.noteparser.engines.Mistral
import com.mikonoma.noteparser.engines.OpenAi
import com.mikonoma.noteparser.engines.OpenRouter

/** Every engine there is. Adding one takes a line here, and nothing else in existing code. */
object Engines {
    val all: List<Engine> = listOf(OpenRouter, Gemini, Mistral, OpenAi, Anthropic)

    /** The app shows only these: those with a model that has passed our evals. */
    val offered: List<Engine> get() = all.filter { engine -> engine.models.any { it.verdict == Verdict.TESTED } }
}
