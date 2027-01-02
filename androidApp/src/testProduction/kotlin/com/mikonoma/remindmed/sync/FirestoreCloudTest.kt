package com.mikonoma.remindmed.sync

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.memoryCacheSettings
import com.mikonoma.remindmed.reminder.MedId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

/** Against Firebase's emulators, with the real access rules. Skipped unless scripts/test-firestore.sh runs it. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [36])
@LooperMode(LooperMode.Mode.INSTRUMENTATION_TEST)
class FirestoreCloudTest : CloudTest() {
    override lateinit var user: String
    override val cloud by lazy { FirestoreCloud(FirebaseFirestore.getInstance(app)) }

    /** Each test has a user of its own. */
    @Before
    fun signIn() {
        assumeTrue(FIRESTORE.isNotEmpty() && AUTHENTICATION.isNotEmpty())
        // The emulator takes an unsigned token of Google's.
        val name = UUID.randomUUID()
        val token = """{"sub": "$name", "email": "$name@example.com", "email_verified": true}"""
        val credential = GoogleAuthProvider.getCredential(token, null)
        user = runBlocking { checkNotNull(FirebaseAuth.getInstance(app).signInWithCredential(credential).await().user).uid }
    }

    @Test
    fun `another user's account is refused`() {
        val refused =
            listOf<suspend () -> Unit>({ cloud.changes("bertta") }, { cloud.send("bertta", med()) }, { cloud.follow("bertta").collect {} })
        for (use in refused) assertEquals(CloudException.Problem.REFUSED, assertFailsWith<CloudException> { runBlocking { use() } }.problem)
    }

    @Test
    fun `what can't be read is told, and the rest comes`() {
        runBlocking {
            cloud.send(user, med())
            FirebaseFirestore.getInstance(app).document("users/$user/meds/newer").set(mapOf("editedAt" to 1L, "changedAt" to Timestamp.now())).await()
            val all = cloud.changes(user)
            assertEquals(listOf(med()), all.meds)
            assertEquals(true, all.hasUnreadable)
            assertEquals(mapOf(MedId("newer") to Instant.ofEpochMilli(1)), all.newerMeds)
        }
    }

    @Test
    fun `what can't be read is never replaced`() {
        runBlocking {
            val newer = FirebaseFirestore.getInstance(app).document("users/$user/meds/${med().id.value}")
            newer.set(mapOf("editedAt" to 1L, "changedAt" to Timestamp.now(), "new" to "kept")).await()
            assertEquals(false, cloud.send(user, med()))
            assertEquals("kept", newer.get().await().getString("new"))
        }
    }

    @Test
    fun `who follows hears of each change once`() = runBlocking {
        cloud.send(user, med())
        val later = med().copy(id = MedId("later"), content = null)
        val heard = async { cloud.follow(user).take(2).toList() }
        while (cloud.changes(user).meds.size < 1) delay(50)
        delay(500)
        cloud.send(user, later)
        assertEquals(listOf(listOf(med()), listOf(later)), withTimeout(20.seconds) { heard.await() }.map { it.meds })
    }

    @Test
    fun `who follows from before it is online gets what the cache had, once the server confirms it`() = runBlocking {
        val database = FirebaseFirestore.getInstance(app)
        cloud.send(user, med())
        val isCached = CompletableDeferred<Unit>()
        // Another listener keeps the med in the cache.
        val other = database.collection("users/$user/meds").whereGreaterThan("editedAt", 0).addSnapshotListener { all, _ ->
            if (all != null && !all.isEmpty) isCached.complete(Unit)
        }
        try {
            isCached.await()
            database.disableNetwork().await()
            val heard = async { cloud.follow(user).first() }
            delay(300)
            database.enableNetwork().await()
            assertEquals(listOf(med()), withTimeout(20.seconds) { heard.await() }.meds)
        } finally {
            database.enableNetwork().await()
            other.remove()
        }
    }

    private companion object {
        val FIRESTORE = System.getenv("FIRESTORE_EMULATOR_HOST").orEmpty()
        val AUTHENTICATION = System.getenv("FIREBASE_AUTH_EMULATOR_HOST").orEmpty()

        /** One for all tests: Firebase can't forget an app that was deleted. */
        val app by lazy {
            val options = FirebaseOptions.Builder().setProjectId("demo-remind-med").setApplicationId("1:1:android:1").setApiKey("none").build()
            FirebaseApp.initializeApp(RuntimeEnvironment.getApplication(), options, "test").also { app ->
                FirebaseFirestore.getInstance(app).run {
                    firestoreSettings = firestoreSettings { setLocalCacheSettings(memoryCacheSettings { }) }
                    FIRESTORE.split(":").let { (host, port) -> useEmulator(host, port.toInt()) }
                }
                AUTHENTICATION.split(":").let { (host, port) -> FirebaseAuth.getInstance(app).useEmulator(host, port.toInt()) }
            }
        }
    }
}
