package com.mikonoma.remindmed.sync

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.memoryCacheSettings
import com.mikonoma.remindmed.reminder.MedId
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Duration
import java.time.Instant
import java.util.Date

private const val CHANGED_AT = "changedAt"

/** Changes that were saved at nearly the same time may show up in another order than their times. */
private val OVERLAP = Duration.ofMinutes(1)

/** `users/{uid}/meds` and `users/{uid}/doses` (docs/firebase.md). Without a cache on disk: the phone's own databases have everything. */
class FirestoreCloud(private val database: FirebaseFirestore) : Cloud {
    override suspend fun changes(user: String, since: Seen): Changes = telling {
        val doses = doses(user).changedAfter(since.doses).get(Source.SERVER).await().documents.toDoses()
        val meds = meds(user).changedAfter(since.meds).get(Source.SERVER).await().documents.toMeds()
        Changes(meds.items, doses.items, Seen(meds.until, doses.until), meds.hasUnreadable || doses.hasUnreadable, meds.newer())
    }

    override fun follow(user: String, since: Seen): Flow<Changes> = callbackFlow {
        // Also when the server only confirms what was in the cache, which isn't passed on before that.
        val (passedDoses, passedMeds) = Passed() to Passed()
        val registrations = listOf(
            doses(user).changedAfter(since.doses).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                pass(snapshot, error, passedDoses) { news -> news.toDoses().run { Changes(doses = items, hasUnreadable = hasUnreadable) } }
            },
            meds(user).changedAfter(since.meds).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                pass(snapshot, error, passedMeds) { news -> news.toMeds().run { Changes(meds = items, hasUnreadable = hasUnreadable, newerMeds = newer()) } }
            },
        )
        awaitClose { registrations.forEach { it.remove() } }
    }

    private fun ProducerScope<Changes>.pass(
        snapshot: QuerySnapshot?,
        error: FirebaseFirestoreException?,
        passed: Passed,
        read: (List<DocumentSnapshot>) -> Changes,
    ) {
        if (error != null) {
            close(error.toCloudException())
        } else if (snapshot != null && !snapshot.metadata.isFromCache) {
            val news = passed.newIn(snapshot)
            if (news.isNotEmpty()) trySend(read(news))
        }
    }

    override suspend fun send(user: String, med: SharedMed) =
        meds(user).document(med.id.value).replaceIf(med.toDocument(), { it.toMed() }) { saved -> saved.editedAt < med.editedAt }

    override suspend fun send(user: String, dose: SharedDose): Boolean {
        val id = "${dose.dose.id.med.value}_${dose.dose.id.planned}"
        return doses(user).document(id).replaceIf(dose.toDocument(), { it.toDose() }) { saved ->
            val (answeredAt, before) = dose.dose.answeredAt to saved.dose.answeredAt
            answeredAt != null && (before == null || before < answeredAt)
        }
    }

    /** False if what is there can't be read. */
    private suspend fun <T : Any> DocumentReference.replaceIf(document: Map<String, Any?>, read: (DocumentSnapshot) -> T?, isLater: (T) -> Boolean): Boolean =
        telling {
            database.runTransaction { transaction ->
                val there = transaction.get(this)
                val saved = if (there.exists()) read(there) else null
                if (!there.exists() || (saved != null && isLater(saved))) {
                    transaction.set(this, document + (CHANGED_AT to FieldValue.serverTimestamp()))
                }
                !there.exists() || saved != null
            }.await()
        }

    private fun meds(user: String) = database.collection("users").document(user).collection("meds")

    private fun doses(user: String) = database.collection("users").document(user).collection("doses")
}

/**
 * What a listener has passed on. Each snapshot has everything since the listener began. Firestore's own list of what changed can't be used:
 * it leaves out what came with a snapshot from the cache, which wasn't passed on.
 */
private class Passed {
    private val times = mutableMapOf<String, Date?>()

    fun newIn(snapshot: QuerySnapshot) = snapshot.documents.filter { document ->
        val changedAt = document.getDate(CHANGED_AT)
        (document.id !in times || times[document.id] != changedAt).also { times[document.id] = changedAt }
    }
}

private fun CollectionReference.changedAfter(since: Instant?): Query = if (since == null) this else whereGreaterThan(CHANGED_AT, Date.from(since - OVERLAP))

private class Read<T>(val items: List<T>, val unreadable: List<DocumentSnapshot>, val until: Instant?) {
    val hasUnreadable get() = unreadable.isNotEmpty()
}

private fun Read<SharedMed>.newer() = unreadable.associate { MedId(it.id) to Instant.ofEpochMilli(it.get("editedAt") as? Long ?: 0) }

private fun DocumentSnapshot.toMed() = data.orEmpty().toSharedMed(id)

private fun DocumentSnapshot.toDose() = data.orEmpty().toSharedDose()

private fun List<DocumentSnapshot>.toMeds() = read { it.toMed() }

private fun List<DocumentSnapshot>.toDoses() = read { it.toDose() }

private fun <T : Any> List<DocumentSnapshot>.read(item: (DocumentSnapshot) -> T?): Read<T> {
    val read = map { it to item(it) }
    return Read(
        read.mapNotNull { it.second },
        read.filter { it.second == null }.map { it.first },
        mapNotNull { it.getDate(CHANGED_AT)?.toInstant() }.maxOrNull(),
    )
}

private suspend fun <T> telling(use: suspend () -> T): T = try {
    use()
} catch (e: FirebaseFirestoreException) {
    throw e.toCloudException()
}

private fun FirebaseFirestoreException.toCloudException() = CloudException(
    if (code == Code.PERMISSION_DENIED || code == Code.UNAUTHENTICATED) CloudException.Problem.REFUSED else CloudException.Problem.UNREACHABLE,
    this,
)

fun cloud(context: Context): Cloud {
    FirebaseApp.initializeApp(context)
    val database = FirebaseFirestore.getInstance()
    database.firestoreSettings = firestoreSettings { setLocalCacheSettings(memoryCacheSettings { }) }
    return FirestoreCloud(database)
}
