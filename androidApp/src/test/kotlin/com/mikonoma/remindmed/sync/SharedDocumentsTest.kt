package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.reminder.MedId
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** [CloudTest] covers what can be read. */
class SharedDocumentsTest {
    private val med = mapOf(
        "editedAt" to 1_000L, "deleted" to false, "name" to "Iron", "note" to "", "revision" to "1", "amounts" to mapOf("08:00" to "1 tablet"),
        "times" to listOf(mapOf("id" to "a", "time" to "08:00", "from" to "2027-01-11T06:00")), "days" to "every", "start" to "2027-01-11",
    )
    private val dose = mapOf(
        "med" to "iron",
        "planned" to "2027-01-11T08:00",
        "answer" to "TAKEN",
        "answeredAt" to 1_000L,
        "rings" to "2027-01-11T08:00",
        "name" to "Iron",
        "amount" to "",
    )

    @Test
    fun `what a newer version of the app has changed can't be read, whatever it is`() {
        assertNotNull(med.toSharedMed("iron"))
        assertNotNull(dose.toSharedDose())
        for ((name, value) in listOf(
            "days" to "EVERY_FULL_MOON",
            "times" to "08:00",
            "name" to null,
            "start" to "soon",
            "amounts" to listOf(1L),
            "editedAt" to "now",
            "waitAfter" to "30 min",
        )) {
            assertNull((med + (name to value)).toSharedMed("iron"), name)
        }
        for ((name, value) in listOf("answer" to "POSTPONED", "planned" to "morning", "answeredAt" to null, "med" to null)) {
            assertNull((dose + (name to value)).toSharedDose(), name)
        }
    }

    @Test
    fun `the time zone of an answer is read if this phone knows it`() {
        fun zoneOf(name: String?) = checkNotNull((dose + ("answeredZone" to name)).toSharedDose()).dose.answeredZone
        assertEquals(ZoneId.of("Asia/Tokyo"), zoneOf("Asia/Tokyo"))
        assertNull(zoneOf("Moon/Base"))
        assertNull(zoneOf(null))
        assertNull(checkNotNull(dose.toSharedDose()).dose.answeredZone)
        val answered = checkNotNull((dose + ("answeredZone" to "Asia/Tokyo")).toSharedDose())
        assertEquals("Asia/Tokyo", answered.toDocument()["answeredZone"])
    }

    @Test
    fun `what needs a newer form is left alone, even if it looks the same`() {
        for (isKnown in listOf(true, false)) {
            val schema = "schema" to if (isKnown) 1L else 2L
            assertEquals(isKnown, (med + schema).toSharedMed("iron") != null)
            assertEquals(isKnown, (med + schema + ("deleted" to true)).toSharedMed("iron") != null)
            assertEquals(isKnown, (dose + schema).toSharedDose() != null)
        }
        assertEquals(1L, assertNotNull(med.toSharedMed("iron")).toDocument()["schema"])
        assertEquals(1L, assertNotNull(dose.toSharedDose()).toDocument()["schema"])
    }

    @Test
    fun `a deleted med needs nothing else`() {
        assertEquals(SharedMed(MedId("iron"), Instant.ofEpochMilli(5), null), mapOf("editedAt" to 5L, "deleted" to true).toSharedMed("iron"))
    }
}
