package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.store.toDays
import com.mikonoma.remindmed.store.toText
import com.mikonoma.remindmed.store.toZone
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

// Meds and doses as the account keeps them: documents of texts, whole numbers, lists and maps. Times are as in the phone's own databases.

/**
 * The newest form of these documents that this version knows. Each document says which one it needs, and an app that doesn't know it leaves
 * the document alone. docs/firebase.md tells when a change needs a new one.
 */
private const val SCHEMA = 1L

fun SharedMed.toDocument(): Map<String, Any?> = mapOf("schema" to SCHEMA, "editedAt" to editedAt.toEpochMilli(), "deleted" to (content == null)) +
    content?.run {
        mapOf(
            "name" to med.name,
            "note" to med.note,
            "revision" to med.revision,
            "amounts" to med.amounts.entries.associate { (time, amount) -> "$time" to amount },
            "times" to schedule.times.map { mapOf("id" to it.id, "time" to "${it.time}", "from" to "${it.effectiveFrom}") },
            "days" to schedule.days.toText(),
            "start" to "${schedule.start}",
            "end" to schedule.end?.toString(),
            "pausedUntil" to schedule.pausedUntil?.toString(),
            "waitAfter" to schedule.waitAfter?.toMillis(),
        )
    }.orEmpty()

fun SharedDose.toDocument(): Map<String, Any?> = mapOf(
    "schema" to SCHEMA,
    "med" to dose.id.med.value,
    "planned" to "${dose.id.planned}",
    "answer" to dose.status.name.takeIf { dose.answeredAt != null },
    "answeredAt" to dose.answeredAt?.toEpochMilli(),
    "answeredZone" to dose.answeredZone?.id,
    "rings" to "${dose.rings}",
    "waitAfter" to dose.waitAfter?.toMillis(),
    "name" to details.name,
    "amount" to details.amount,
)

/** Null if a newer version of the app has saved something that this one doesn't know. */
fun Map<String, Any?>.toSharedMed(id: String): SharedMed? = ifKnown {
    val med = MedId(id)
    SharedMed(med, Instant.ofEpochMilli(number("editedAt")), if (this["deleted"] == true) null else toContent(med))
}

/** Null if a newer version of the app has saved something that this one doesn't know. */
fun Map<String, Any?>.toSharedDose(): SharedDose? = ifKnown {
    val answer = (this["answer"] as String?)?.let(DoseStatus::valueOf)
    val dose = Dose(
        DoseId(MedId(text("med")), LocalDateTime.parse(text("planned"))),
        answer ?: DoseStatus.MISSED,
        answer?.let { Instant.ofEpochMilli(number("answeredAt")) },
        LocalDateTime.parse(text("rings")),
        (this["waitAfter"] as Long?)?.let(Duration::ofMillis),
        answeredZone = (this["answeredZone"] as String?)?.toZone(),
    )
    SharedDose(dose, DoseDetails(text("name"), text("amount")))
}

private fun Map<String, Any?>.toContent(id: MedId): SharedMed.Content {
    val amounts = map("amounts").entries.associate { (time, amount) -> LocalTime.parse(time) to amount as String }
    val times = (this["times"] as List<*>).map { time ->
        val (timeId, at, from) = listOf("id", "time", "from").map { (time as Map<*, *>)[it] as String }
        DoseTime(timeId, LocalTime.parse(at), LocalDateTime.parse(from))
    }
    val revision = text("revision")
    return SharedMed.Content(
        Med(id, text("name"), amounts, revision, text("note")),
        Schedule(
            id,
            times,
            LocalDate.parse(text("start")),
            day("end"),
            text("days").toDays(),
            day("pausedUntil"),
            (this["waitAfter"] as Long?)?.let(Duration::ofMillis),
            revision,
            Instant.ofEpochMilli(number("editedAt")),
        ),
    )
}

private fun Map<String, Any?>.text(name: String) = this[name] as String

private fun Map<String, Any?>.number(name: String) = this[name] as Long

private fun Map<String, Any?>.day(name: String) = (this[name] as String?)?.let(LocalDate::parse)

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.map(name: String) = this[name] as Map<String, Any?>

private fun <T> Map<String, Any?>.ifKnown(read: () -> T): T? = orNull { if (((this["schema"] ?: SCHEMA) as Long) > SCHEMA) null else read() }

/** Whatever is missing, or of another kind, makes the whole unreadable. */
private fun <T> orNull(read: () -> T?): T? = try {
    read()
} catch (_: ClassCastException) {
    null
} catch (_: NullPointerException) {
    null
} catch (_: DateTimeException) {
    null
} catch (_: IllegalArgumentException) {
    null
} catch (_: IllegalStateException) {
    null
} catch (_: NoSuchElementException) {
    null
}
