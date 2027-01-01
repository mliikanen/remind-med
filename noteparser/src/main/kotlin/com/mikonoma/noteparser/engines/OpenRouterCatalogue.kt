package com.mikonoma.noteparser.engines

import com.mikonoma.noteparser.Catalogue
import com.mikonoma.noteparser.HttpRequest
import com.mikonoma.noteparser.HttpResponse
import com.mikonoma.noteparser.ListedModel
import com.mikonoma.noteparser.Listing
import com.mikonoma.noteparser.Price
import kotlinx.serialization.json.JsonElement
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * https://openrouter.ai/docs/api/api-reference/models. The first list has the models, and the second who runs them without keeping what is
 * sent. Only a model that someone in the second list runs, and holds to an answer's schema, can meet what [OpenRouter.request] demands.
 */
object OpenRouterCatalogue : Catalogue {
    private const val MAX_BYTES = 8_000_000
    private const val MILLION = 1_000_000

    override val requests = listOf("models", "endpoints/zdr").map { HttpRequest("https://openrouter.ai/api/v1/$it", emptyMap(), body = null, MAX_BYTES) }

    override fun read(responses: List<HttpResponse>): Listing? {
        if (responses.any { it.status != Status.OK }) return null
        val (all, private) = responses.map { it.json()["data"].items }
        val supported = private.groupBy({ it["model_id"].text }, { endpoint -> endpoint["supported_parameters"].items.mapNotNull { it.text } })
        val forText = all.filter { model ->
            model["architecture"]["output_modalities"].items.map { it.text } == listOf("text") && !model.isSeveral() &&
                !model.isForBatches()
        }
        if (forText.isEmpty() || supported.isEmpty()) return null
        val usable = forText.mapNotNull { model -> listed(model, supported[model["id"].text].orEmpty().filter { "structured_outputs" in it }) }
        return Listing(usable, forText.size - usable.size)
    }

    /**
     * The "latest" ones, which start with a ~, and the routers, whose price isn't known beforehand. OpenRouter decides which model answers, and
     * changes that by itself. But only the user changes the model.
     */
    private fun JsonElement.isSeveral() = this["id"].text.orEmpty().startsWith("~") || (this["pricing"]["prompt"].number ?: -1.0) < 0

    /** The same models again, for big jobs that can wait for hours. */
    private fun JsonElement.isForBatches() = this["id"].text.orEmpty().endsWith(":batch")

    private fun listed(model: JsonElement, supported: List<List<String>>): ListedModel? {
        if (supported.isEmpty()) return null
        val id = model["id"].text ?: return null
        // As in "Maker: Model".
        val name = model["name"].text ?: id
        return ListedModel(
            id,
            name.substringAfter(": "),
            maker = if (": " in name) name.substringBefore(": ") else id.substringBefore("/"),
            Price((model["pricing"]["prompt"].number ?: return null) * MILLION, (model["pricing"]["completion"].number ?: return null) * MILLION),
            canLimitThinking = supported.any { "reasoning" in it },
            added = model["created"].number?.toLong() ?: 0,
            ends = model["expiration_date"].text?.let(::date),
        )
    }

    private val JsonElement?.number get() = text?.toDoubleOrNull()

    private fun date(text: String): LocalDate? = try {
        LocalDate.parse(text.substringBefore("T"))
    } catch (_: DateTimeParseException) {
        null
    }
}
