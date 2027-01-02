package com.mikonoma.noteparser

/** What a dose is counted in, by how the words for it begin or end in the languages of the notes. */
private val UNITS = mapOf(
    "tablet" to Regex("""(?!tablespoon)\p{L}*tab[li]\p{L}*|tab|tabs|tbl|pill\p{L}*"""),
    "capsule" to Regex("""\p{L}*kaps\p{L}*|caps\p{L}*"""),
    "ml" to Regex("ml|millil\\p{L}*"),
    "mg" to Regex("mg|millig\\p{L}*"),
    "microgram" to Regex("mikrog\\p{L}*|microg\\p{L}*|mcg|µg|μg|ug"),
    "gram" to Regex("g|gramma\\p{L}*|grams?"),
    "drop" to Regex("tippa\\p{L}*|tippoja|tipan|drops?|dropp\\p{L}*"),
    "spray" to Regex("""\p{L}*suih\p{L}*|sprays?|puffs?|inhal\p{L}*"""),
    "patch" to Regex("""\p{L}*laastar\p{L}*|patch\p{L}*|plåster"""),
    "sachet" to Regex("\\p{L}*pussi\\p{L}*|sachets?"),
    // A tablespoon is three teaspoons. A spoon that isn't said to be either, such as "mittalusikallinen", is its own unit.
    "teaspoon" to Regex("teelusik\\p{L}*|teaspoon\\p{L}*|tl|tsp"),
    "tablespoon" to Regex("ruokalusik\\p{L}*|tablespoon\\p{L}*|rkl|tbsp"),
    "spoon" to Regex("(?!teelusik|ruokalusik|teaspoon|tablespoon)\\p{L}*(lusik|spoon)\\p{L}*"),
    "unit" to Regex("ky|yksikkö\\p{L}*|iu|units?"),
)

/** The units in [text], the same for "tabl." and "tablets". */
internal fun unitsIn(text: String): Set<String> {
    val words = text.lowercase().split(Regex("""[^\p{L}]+"""))
    return UNITS.filterValues { unit -> words.any(unit::matches) }.keys
}

private val CONCENTRATION = Regex("""(\p{L}+)\s*(?:/|per(?!\p{L}))\s*(?:\d+(?:[.,]\d+)?\s*)?(\p{L}+)""")

/** "5 mg/ml" says how strong it is, not how much to take. */
internal fun isConcentration(text: String) =
    CONCENTRATION.findAll(text.lowercase()).any { match -> match.destructured.let { (of, per) -> unitsIn(of).isNotEmpty() && unitsIn(per).isNotEmpty() } }
