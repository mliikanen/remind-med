package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.Med
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/** What every [Cloud] does: the one in memory that other tests use, and Firestore (scripts/test-firestore.sh). */
abstract class CloudTest {
    /** A user that has nothing in the account yet. */
    protected abstract val user: String
    protected abstract val cloud: Cloud

    private val edited = Instant.parse("2027-01-11T06:00:00.123Z")
    private val day = LocalDate.of(2027, 1, 11)
    private val eight = LocalTime.of(8, 0)

    protected fun med(name: String = "Iron", editedAt: Instant = edited) = SharedMed(
        MedId("iron"),
        editedAt,
        SharedMed.Content(
            Med(MedId("iron"), name, mapOf(eight to "1 tablet", LocalTime.of(20, 30) to "½"), "revision", "With food\nand water"),
            Schedule(
                MedId("iron"),
                listOf(DoseTime("a", eight, day.atTime(6, 0)), DoseTime("b", LocalTime.of(20, 30))),
                start = day,
                end = day.plusDays(9),
                pausedUntil = day.plusDays(2),
                waitAfter = Duration.ofMinutes(30),
                revision = "revision",
                editedAt = editedAt,
            ),
        ),
    )

    private fun dose(status: DoseStatus, answeredAt: Instant?) = SharedDose(
        Dose(DoseId(MedId("iron"), day.atTime(eight)), status, answeredAt, day.atTime(eight), Duration.ofMinutes(30)),
        DoseDetails("Iron", "1 tablet"),
    )

    private fun all() = runBlocking { cloud.changes(user) }

    private fun send(vararg meds: SharedMed) = runBlocking { meds.forEach { cloud.send(user, it) } }

    private fun send(vararg doses: SharedDose) = runBlocking { doses.forEach { cloud.send(user, it) } }

    @Test
    fun `a new account is empty`() {
        assertEquals(emptyList(), all().meds)
        assertEquals(emptyList(), all().doses)
    }

    @Test
    fun `a med comes back with all it has`() {
        send(med())
        assertEquals(listOf(med()), all().meds)
        assertEquals(false, all().hasUnreadable)
    }

    @Test
    fun `a med without an end, a pause or a wait comes back too`() {
        val content = checkNotNull(med().content)
        val plain = med().copy(content = content.copy(schedule = content.schedule.copy(end = null, pausedUntil = null, waitAfter = null)))
        send(plain)
        assertEquals(listOf(plain), all().meds)
    }

    @Test
    fun `only a later edit replaces a med, and deleting is one`() {
        send(med("Iron"), med("Older", edited.minusMillis(1)), med("Same time"))
        assertEquals(listOf(med("Iron")), all().meds)
        send(med("Later", edited.plusMillis(1)))
        assertEquals("Later", all().meds.single().content?.med?.name)
        val deleted = SharedMed(MedId("iron"), edited.plusMillis(2), content = null)
        send(deleted, med("Iron"))
        assertEquals(listOf(deleted), all().meds)
    }

    @Test
    fun `only a later answer replaces a dose, and a missed one never does`() {
        val missed = dose(DoseStatus.MISSED, null)
        val taken = dose(DoseStatus.TAKEN, edited)
        send(missed)
        assertEquals(listOf(missed), all().doses)
        send(taken, missed, dose(DoseStatus.SKIPPED, edited.minusMillis(1)), dose(DoseStatus.SKIPPED, edited))
        assertEquals(listOf(taken), all().doses)
        val skipped = dose(DoseStatus.SKIPPED, edited.plusMillis(1))
        send(skipped)
        assertEquals(listOf(skipped), all().doses)
    }

    @Test
    fun `later on, only what has changed comes`() {
        send(med())
        send(dose(DoseStatus.TAKEN, edited))
        val (meds, doses) = all().until
        assertNotNull(meds)
        assertNotNull(doses)
        val later = runBlocking { cloud.changes(user, Seen(meds.plusSeconds(120), doses.plusSeconds(120))) }
        assertEquals(emptyList(), later.meds)
        assertEquals(emptyList(), later.doses)
        assertEquals(listOf(med()), runBlocking { cloud.changes(user, Seen(meds.minusSeconds(60), doses)) }.meds)
    }

    @Test
    fun `who follows gets what there is, and then each change`() = runBlocking {
        cloud.send(user, med())
        withTimeout(20.seconds) {
            assertNull(cloud.follow(user).first { it.meds.isNotEmpty() }.meds.single().content?.schedule?.editedAt?.takeIf { it != edited })
            val taken = dose(DoseStatus.TAKEN, edited)
            cloud.send(user, taken)
            assertEquals(listOf(taken), cloud.follow(user).first { it.doses.isNotEmpty() }.doses)
        }
    }
}
