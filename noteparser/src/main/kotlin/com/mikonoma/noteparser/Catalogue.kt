package com.mikonoma.noteparser

import java.time.LocalDate

/** What a provider says about its models. Like an engine, it only translates. */
interface Catalogue {
    val requests: List<HttpRequest>

    /** Null if the responses, in the order of [requests], can't be read. */
    fun read(responses: List<HttpResponse>): Listing?
}

/** The models that could read a note the way the app demands, and how many others there are. */
data class Listing(val models: List<ListedModel>, val leftOut: Int)

/** [added] is in seconds since 1970, and [ends] is when the provider will withdraw the model, if it has said so. */
data class ListedModel(
    val id: String,
    val name: String,
    val maker: String,
    val price: Price,
    val canLimitThinking: Boolean,
    val added: Long,
    val ends: LocalDate? = null,
)

/** From more to less suitable. */
enum class Suitability {
    /** Passed our evals. */
    TESTED,

    /** From the maker of a tested model, and at least as new and as expensive: likely its bigger sibling. A guess, and nothing more. */
    PROMISING,

    /** Nothing is known but that it meets the demands. */
    UNTESTED,

    /** Failed our evals, or ends soon. */
    NOT_RECOMMENDED,
}

/** A model that the user can choose. */
data class Offer(val model: Model, val suitability: Suitability, val maker: String? = null, val ends: LocalDate? = null)

private const val SOON_DAYS = 30L

/**
 * [own] are the models that we have evaluated or mean to, best first. Without a [listing] only the evaluated ones are offered, and without
 * prices, which may have changed. With one, those that it doesn't have are left out.
 */
fun offers(own: List<Model>, listing: Listing?, today: LocalDate): List<Offer> {
    if (listing == null) return own.mapNotNull { model -> model.verdict.suitability?.let { Offer(model.copy(price = null), it) } }.sortedBy { it.suitability }
    val tested = listing.models.filter { listed -> own.any { it.id == listed.id && it.verdict == Verdict.TESTED } }
    val order = own.withIndex().associate { (index, model) -> model.id to index }
    return listing.models.map { listed ->
        val known = own.find { it.id == listed.id }
        val suitability = when {
            listed.ends != null && listed.ends < today.plusDays(SOON_DAYS) -> Suitability.NOT_RECOMMENDED
            else -> known?.verdict?.suitability ?: if (tested.any(listed::isSiblingOf)) Suitability.PROMISING else Suitability.UNTESTED
        }
        val model = Model(listed.id, known?.name ?: listed.name, known?.verdict ?: Verdict.CANDIDATE, listed.price, listed.canLimitThinking, known?.flaw)
        listed to Offer(model, suitability, listed.maker, listed.ends)
    }.sortedWith(
        compareBy<Pair<ListedModel, Offer>> { it.second.suitability }
            .thenBy { (listed, offer) -> if (offer.suitability == Suitability.TESTED) order[listed.id] else null }
            .thenBy { (listed, offer) -> if (offer.suitability == Suitability.PROMISING) listed.price.centsForNote else null }
            .thenBy { it.first.maker.lowercase() }
            .thenByDescending { it.first.added },
    ).map { it.second }
}

private val Verdict.suitability
    get() = when (this) {
        Verdict.TESTED -> Suitability.TESTED
        Verdict.NOT_RECOMMENDED -> Suitability.NOT_RECOMMENDED
        Verdict.CANDIDATE -> null
    }

private fun ListedModel.isSiblingOf(tested: ListedModel) = maker == tested.maker && added >= tested.added && price.centsForNote >= tested.price.centsForNote
