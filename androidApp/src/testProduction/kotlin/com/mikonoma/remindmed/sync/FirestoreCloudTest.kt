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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
            listOf<suspend () -> Unit>({ cloud.changes("bertta", null) }, { cloud.send("bertta", med()) }, { cloud.follow("bertta", null).collect {} })
        for (use in refused) assertEquals(CloudException.Problem.REFUSED, assertFailsWith<CloudException> { runBlocking { use() } }.problem)
    }

    @Test
    fun `what can't be read is told, and the rest comes`() {
        runBlocking {
            cloud.send(user, med())
            FirebaseFirestore.getInstance(app).document("users/$user/meds/newer").set(mapOf("editedAt" to 1L, "changedAt" to Timestamp.now())).await()
            val all = cloud.changes(user, null)
            assertEquals(listOf(med()), all.meds)
            assertEquals(true, all.hasUnreadable)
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
