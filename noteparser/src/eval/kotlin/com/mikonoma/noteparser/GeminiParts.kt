package com.mikonoma.noteparser

import com.mikonoma.noteparser.engines.GoogleGemini

/**
 * The two models of [GoogleGemini], each with results of its own. They can be used only in the app on a phone, which saves their replies for
 * the evals: scripts/eval-on-phone.sh.
 */
object GeminiParts : DirectEngine {
    override val id = GoogleGemini.ID
    override val name = "Google Gemini"
    override val models = listOf(GoogleGemini.ONLINE_MODEL, GoogleGemini.PHONE_MODEL)
    override val connection = Connection.AppAccount

    override suspend fun ask(question: Question, model: Model) = EngineReply.Failure(FailureKind.OTHER)
}

/** Every engine whose models have results. */
val evaluated: List<Engine> = Engines.all + GeminiParts
