package com.mikonoma.noteparser

import com.mikonoma.noteparser.engines.GoogleGemini

/**
 * The phone's model of [GoogleGemini]. It can be used only in the app on a phone, which saves its replies for the evals:
 * scripts/eval-on-phone.sh. The online one has no results of its own, as its free plan allows 20 requests a day. It is the model that was
 * evaluated through OpenRouter.
 */
object GeminiParts : DirectEngine {
    override val id = GoogleGemini.ID
    override val name = "Google Gemini"
    override val models = listOf(GoogleGemini.PHONE_MODEL)
    override val connection = Connection.AppAccount

    override suspend fun ask(question: Question, model: Model) = EngineReply.Failure(FailureKind.OTHER)
}

/** Every engine whose models have results. */
val evaluated: List<Engine> = Engines.all + GeminiParts
