package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.reminder.Dose
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.reminder.local
import com.mikonoma.remindmed.store.DoseDetails
import com.mikonoma.remindmed.store.Med
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Another phone that is signed in to the scripted account. */
class OtherPhone(accounts: FakeAccounts, private val now: () -> Instant, private val zone: () -> ZoneId) {
    private val cloud = FakeCloud(accounts)
    private val user = scriptedUser.id

    /** Adds a med that is taken daily, an hour from now for the first time. */
    suspend fun add(name: String) {
        val at = now().local(zone()).truncatedTo(ChronoUnit.MINUTES).plusHours(1)
        val med = Med(MedId(UUID.randomUUID().toString()), name, mapOf(at.toLocalTime() to "1 tablet"))
        val schedule = Schedule(med.id, listOf(DoseTime(UUID.randomUUID().toString(), at.toLocalTime())), at.toLocalDate(), editedAt = now())
        cloud.send(user, SharedMed(med.id, schedule.editedAt, SharedMed.Content(med, schedule)))
    }

    /** Takes the first dose of a med that this phone has sent. */
    suspend fun take(name: String) {
        val content = cloud.changes(user, null).meds.mapNotNull { it.content }.single { it.med.name == name }
        val at = content.schedule.start.atTime(content.schedule.times.first().time)
        cloud.send(user, SharedDose(Dose(DoseId(content.med.id, at), DoseStatus.TAKEN, now(), at, content.schedule.waitAfter), DoseDetails(name, "1 tablet")))
    }

    /** What the test control `otherPhone` says, such as `"5: add Zinc; 30: take Iron"`. */
    suspend fun act(script: String) {
        val start = now()
        script.split(";").map { it.split(":").map(String::trim) }.forEach { (seconds, action) ->
            delay(Duration.between(now(), start.plusSeconds(seconds.toLong())).toMillis())
            val (verb, name) = action.split(" ", limit = 2)
            if (verb == "add") add(name) else take(name)
        }
    }
}
