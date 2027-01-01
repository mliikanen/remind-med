package com.mikonoma.noteparser

import com.mikonoma.noteparser.engines.OpenRouterCatalogue
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** With parts of OpenRouter's real lists of 2027-01-01. */
class CatalogueTest {
    private val day = LocalDate.of(2027, 1, 1)
    private val lists = listOf("models", "private").map { HttpResponse(200, assertNotNull(javaClass.getResource("/openrouter-$it.json")).readText()) }
    private val listing = assertNotNull(OpenRouterCatalogue.read(lists))

    private fun own(vararg verdicts: Pair<String, Verdict>) = verdicts.map { (id, verdict) -> Model(id, "Our name of $id", verdict, Price(9.0, 9.0)) }

    private fun group(own: List<Model>, suitability: Suitability) = offers(own, listing, day).filter { it.suitability == suitability }.map { it.model.id }

    @Test
    fun `only models that somebody runs as the app demands are listed`() {
        assertEquals(
            setOf(
                "anthropic/claude-haiku-5.5",
                "anthropic/claude-sonnet-5.6",
                "mistralai/mistral-5-flash",
                "z-ai/glm-5.3:free",
                "inclusionai/lingsante-3.1-air-vl",
                "inference-net/schematron-v2-turbo",
            ),
            listing.models.map { it.id }.toSet(),
        )
        // The one that nobody runs privately. Those that aren't for text, aren't one model, or are for batches don't count.
        assertEquals(1, listing.leftOut)
    }

    /** OpenRouter changes by itself what these are, and only the user changes the model. */
    @Test
    fun `an entry that stands for changing models isn't listed`() {
        assertEquals(emptyList(), listing.models.filter { it.id.startsWith("~") || it.price.input < 0 })
    }

    @Test
    fun `it says what a model costs, whether it can limit its thinking, and when it ends`() {
        fun listed(id: String) = listing.models.single { it.id == id }
        val haiku = listed("anthropic/claude-haiku-5.5")
        assertEquals(listOf("Claude Haiku 5.5", "Anthropic"), listOf(haiku.name, haiku.maker))
        assertEquals(0.1, haiku.price.input, 1e-9)
        assertEquals(0.5, haiku.price.output, 1e-9)
        assertEquals(true to null, haiku.canLimitThinking to haiku.ends)
        assertEquals(false, listed("inference-net/schematron-v2-turbo").canLimitThinking)
        assertEquals(true, listed("z-ai/glm-5.3:free").price.isFree)
        assertEquals(LocalDate.of(2027, 1, 10), listed("inclusionai/lingsante-3.1-air-vl").ends)
    }

    @Test
    fun `they are grouped from more to less suitable`() {
        val own = own(
            "mistralai/mistral-5-flash" to Verdict.TESTED,
            "anthropic/claude-haiku-5.5" to Verdict.TESTED,
            "inference-net/schematron-v2-turbo" to Verdict.NOT_RECOMMENDED,
            "z-ai/glm-5.3:free" to Verdict.CANDIDATE,
            "gone/model" to Verdict.TESTED,
        )
        // In our order, and without the one that is gone.
        assertEquals(listOf("mistralai/mistral-5-flash", "anthropic/claude-haiku-5.5"), group(own, Suitability.TESTED))
        assertEquals(listOf("anthropic/claude-sonnet-5.6"), group(own, Suitability.PROMISING))
        assertEquals(listOf("z-ai/glm-5.3:free"), group(own, Suitability.UNTESTED))
        // The other one ends soon.
        assertEquals(setOf("inference-net/schematron-v2-turbo", "inclusionai/lingsante-3.1-air-vl"), group(own, Suitability.NOT_RECOMMENDED).toSet())
        // The price is the provider's, as ours may be old.
        assertEquals(0.084, assertNotNull(offers(own, listing, day).first().model.price).input, 1e-9)
    }

    @Test
    fun `an older or cheaper model of the same maker isn't promising`() {
        assertEquals(emptyList(), group(own("anthropic/claude-sonnet-5.6" to Verdict.TESTED), Suitability.PROMISING))
    }

    @Test
    fun `without the lists only evaluated models are offered, and without prices`() {
        val own = own("a" to Verdict.NOT_RECOMMENDED, "b" to Verdict.CANDIDATE, "c" to Verdict.TESTED)
        val offers = offers(own, null, day)
        assertEquals(listOf("c" to null, "a" to null), offers.map { it.model.id to it.model.price })
    }

    @Test
    fun `lists that can't be fetched or read are none`() {
        fun list(http: Http) = runBlocking { NoteParser(http).list(OpenRouterCatalogue) }
        assertEquals(listing, list { request -> lists[if (request.url.endsWith("/models")) 0 else 1] })
        assertNull(list { throw IOException("offline") })
        assertNull(list { request -> if (request.url.endsWith("/models")) lists[0] else HttpResponse(500, "") })
        for (body in listOf("", "nonsense", "[]", """{"data":[]}""", """{"data":[1,{"id":"a"}]}""")) assertNull(list { HttpResponse(200, body) }, body)
    }
}
