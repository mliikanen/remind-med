package com.mikonoma.remindmed.sync

import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.TestApp.Companion.ANNA
import com.mikonoma.remindmed.TestApp.Companion.DAY
import com.mikonoma.remindmed.TestApp.Companion.dose
import com.mikonoma.remindmed.reminder.Answer
import com.mikonoma.remindmed.reminder.DoseStatus
import com.mikonoma.remindmed.reminder.DoseTime
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.store.Med
import com.mikonoma.remindmed.sync.CloudException.Problem.REFUSED
import com.mikonoma.remindmed.sync.CloudException.Problem.UNREACHABLE
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import java.time.Instant
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Signing in and out on one phone. What the account has is read and changed as another phone would. */
class AccountsTest {
    private val service = FakeAccounts()
    private val cloud = FakeCloud(service)
    private val other = FakeCloud(service)

    @get:Rule
    val app = TestApp(cloud)

    private val state get() = app.accounts.state.value
    private val signedIn get() = assertIs<AccountState.SignedIn>(state)
    private val inAccount get() = runBlocking { other.changes(ANNA.id) }
    private val medsInAccount get() = inAccount.meds.mapNotNull { it.content?.med?.name }.sorted()

    private fun putInAccount(name: String, editedAt: Instant = Instant.EPOCH) = runBlocking {
        val time = LocalTime.of(20, 0)
        val schedule = Schedule(MedId(name), listOf(DoseTime("$name 20", time)), DAY, editedAt = editedAt)
        other.send(ANNA.id, SharedMed(MedId(name), editedAt, SharedMed.Content(Med(MedId(name), name, mapOf(time to "1 tablet")), schedule)))
    }

    @Test
    fun `without signing in everything works, and nothing is sent`() {
        app.accounts.start()
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        app.engine.answer(setOf(dose("Iron", "08:00")), Answer.TAKEN)
        assertEquals(AccountState.SignedOut(), state)
        assertEquals(Changes(until = Seen(Instant.EPOCH, Instant.EPOCH)), runBlocking { other.changes(ANNA.id) })
        assertEquals(emptyList(), app.jobs)
    }

    @Test
    fun `a new phone gets the account's meds, and rings for them`() {
        putInAccount("Iron")
        app.signIn()
        assertEquals("anna@example.com", signedIn.email)
        assertEquals(DAY.atTime(6, 0), signedIn.upToDateAt)
        assertEquals(listOf("Iron"), app.medNames)
        app.moveTo("20:00")
        assertIs<Phase.Ringing>(app.engine.state.value.phase)
    }

    @Test
    fun `closing Google's sign-in changes nothing and shows no error`() {
        app.add("Iron", "08:00")
        app.accounts.signIn { SignIn.Cancelled }
        assertEquals(AccountState.SignedOut(), state)
        assertEquals(listOf("Iron"), app.medNames)
    }

    @Test
    fun `a sign-in that fails says why, and can be tried again`() {
        app.add("Iron", "08:00")
        app.accounts.signIn { SignIn.Failed }
        assertEquals(AccountState.SignedOut(SignInProblem.FAILED), state)
        cloud.problem = UNREACHABLE
        app.signIn()
        assertEquals(AccountState.SignedOut(SignInProblem.UNREACHABLE), state)
        assertNull(app.user.value)
        assertNull(app.syncStore.membership)
        cloud.problem = null
        app.signIn()
        assertNull(signedIn.problem)
        assertEquals(listOf("Iron"), app.medNames)
        assertEquals(listOf("Iron"), medsInAccount)
    }

    @Test
    fun `a first sign-in sends the phone's meds, while a reminder goes on ringing`() {
        app.add("Iron", "08:00")
        app.add("Zinc", "12:00")
        app.moveTo("08:00")
        app.signIn()
        assertIs<Phase.Ringing>(app.engine.state.value.phase)
        assertEquals(listOf("Iron", "Zinc"), app.medNames)
        assertEquals(listOf("Iron", "Zinc"), medsInAccount)
        app.engine.answer(setOf(dose("Iron", "08:00")), Answer.TAKEN)
        assertEquals(Phase.Idle, app.engine.state.value.phase)
    }

    private fun signInWithMedsInBoth() {
        app.add("Iron", "08:00")
        putInAccount("Zinc")
        app.signIn()
        assertEquals(AccountState.Choosing(listOf("Iron"), listOf("Zinc")), state)
    }

    @Test
    fun `with meds in both, nothing changes until the user chooses, also after a restart`() {
        signInWithMedsInBoth()
        app.restartAccounts()
        assertEquals(AccountState.Choosing(listOf("Iron"), listOf("Zinc")), state)
        runBlocking { app.accounts.sync.now() }
        assertEquals(listOf("Iron"), app.medNames)
        assertEquals(listOf("Zinc"), medsInAccount)
        app.moveTo("08:00")
        assertIs<Phase.Ringing>(app.engine.state.value.phase)
    }

    @Test
    fun `keeping both`() {
        signInWithMedsInBoth()
        app.accounts.choose(MedsChoice.KEEP_BOTH)
        assertIs<AccountState.SignedIn>(state)
        assertEquals(listOf("Iron", "Zinc"), app.medNames)
        assertEquals(listOf("Iron", "Zinc"), medsInAccount)
    }

    @Test
    fun `keeping only the account's removes the phone's own, and their answers`() {
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        app.engine.answer(setOf(dose("Iron", "08:00")), Answer.TAKEN)
        putInAccount("Zinc")
        app.signIn()
        app.accounts.choose(MedsChoice.KEEP_ACCOUNTS)
        assertIs<AccountState.SignedIn>(state)
        assertEquals(listOf("Zinc"), app.medNames)
        assertEquals(emptyList(), app.engine.state.value.doses)
        assertEquals(listOf("Zinc"), medsInAccount)
        assertEquals(emptyList(), inAccount.doses)
    }

    @Test
    fun `a choice made without a connection changes nothing, and can be made again`() {
        signInWithMedsInBoth()
        cloud.problem = UNREACHABLE
        for (choice in listOf(MedsChoice.KEEP_BOTH, MedsChoice.KEEP_ACCOUNTS)) {
            app.accounts.choose(choice)
            assertEquals(AccountState.Choosing(listOf("Iron"), inAccount = null), state)
            assertEquals(listOf("Iron"), app.medNames)
        }
        cloud.problem = null
        app.accounts.choose(MedsChoice.KEEP_ACCOUNTS)
        assertEquals(listOf("Zinc"), app.medNames)
    }

    @Test
    fun `keeping only the account's has its reminders even if the connection is lost in between`() {
        signInWithMedsInBoth()
        app.beforeEdit = { cloud.problem = UNREACHABLE }
        app.accounts.choose(MedsChoice.KEEP_ACCOUNTS)
        assertIs<AccountState.SignedIn>(state)
        assertEquals(listOf("Zinc"), app.medNames)
        app.moveTo("20:00")
        assertIs<Phase.Ringing>(app.engine.state.value.phase)
    }

    @Test
    fun `a choice doesn't mix in what has become unreadable since the question`() {
        for (choice in listOf(MedsChoice.KEEP_BOTH, MedsChoice.KEEP_ACCOUNTS)) {
            if (app.medNames.isEmpty()) signInWithMedsInBoth() else app.signIn()
            cloud.newer += MedId("Zinc")
            app.accounts.choose(choice)
            assertEquals(AccountState.SignedOut(SignInProblem.NEEDS_UPDATE), state)
            assertEquals(listOf("Iron"), app.medNames)
            assertEquals(listOf("Zinc"), medsInAccount)
            cloud.newer.clear()
        }
    }

    @Test
    fun `cancelling the choice ends the sign-in`() {
        signInWithMedsInBoth()
        app.accounts.choose(MedsChoice.CANCEL)
        assertEquals(AccountState.SignedOut(), state)
        assertNull(app.user.value)
        assertEquals(listOf("Iron"), app.medNames)
        assertEquals(listOf("Zinc"), medsInAccount)
    }

    @Test
    fun `the choice waits for an account that can't be reached`() {
        signInWithMedsInBoth()
        cloud.problem = UNREACHABLE
        app.restartAccounts()
        assertEquals(AccountState.Choosing(listOf("Iron"), inAccount = null), state)
        cloud.problem = null
        app.accounts.choose(MedsChoice.ASK_AGAIN)
        assertEquals(AccountState.Choosing(listOf("Iron"), listOf("Zinc")), state)
    }

    @Test
    fun `signing out clears the phone, and signing in again brings everything back`() {
        app.add("Iron", "08:00", "20:00")
        app.moveTo("08:00")
        app.signIn()
        app.engine.answer(setOf(dose("Iron", "08:00")), Answer.TAKEN)
        app.accounts.signOut()
        assertEquals(AccountState.SignedOut(), state)
        assertNull(app.user.value)
        assertEquals("stop", app.jobs.last())
        assertEquals(emptyList(), app.medNames)
        assertEquals(emptyList(), app.engine.state.value.doses)
        app.moveTo("20:00")
        assertEquals(Phase.Idle, app.engine.state.value.phase)
        app.signIn()
        assertEquals(listOf("Iron"), app.medNames)
        assertEquals(DoseStatus.TAKEN, app.engine.state.value.doses.single { it.id == dose("Iron", "08:00") }.status)
    }

    @Test
    fun `signing out ends the ringing`() {
        app.add("Iron", "08:00")
        app.signIn()
        app.moveTo("08:00")
        assertIs<Phase.Ringing>(app.engine.state.value.phase)
        app.accounts.signOut()
        assertEquals(Phase.Idle, app.engine.state.value.phase)
    }

    @Test
    fun `signing out offline warns first, and the user can stay or go`() {
        app.add("Iron", "08:00")
        app.signIn()
        app.moveTo("08:00")
        cloud.problem = UNREACHABLE
        app.engine.answer(setOf(dose("Iron", "08:00")), Answer.TAKEN)
        app.accounts.signOut()
        assertTrue(signedIn.wouldLoseChanges)
        assertFalse(signedIn.isSigningOut)
        assertEquals(listOf("Iron"), app.medNames)
        app.accounts.staySignedIn()
        assertFalse(signedIn.wouldLoseChanges)
        app.accounts.signOut(losesChanges = true)
        assertEquals(AccountState.SignedOut(), state)
        assertEquals(emptyList(), app.medNames)
    }

    @Test
    fun `an answer given just before the phone is cleared isn't lost without a warning`() {
        app.add("Iron", "08:00")
        app.signIn()
        app.moveTo("08:00")
        app.add("Zinc", "12:00")
        // After the last send, the next edit is the clearing.
        cloud.onSend = { app.beforeEdit = { app.engine.answer(setOf(dose("Iron", "08:00")), Answer.TAKEN) } }
        app.accounts.signOut()
        assertTrue(signedIn.wouldLoseChanges)
        assertEquals(listOf("Iron", "Zinc"), app.medNames)
        cloud.onSend = {}
        app.beforeEdit = {}
        app.accounts.signOut()
        assertEquals(AccountState.SignedOut(), state)
        assertEquals(DoseStatus.TAKEN, inAccount.doses.single().dose.status)
    }

    @Test
    fun `a refused sign-in keeps the reminders, and signing in again sends what has changed`() {
        app.add("Iron", "08:00")
        app.signIn()
        cloud.problem = REFUSED
        app.add("Zinc", "12:00")
        runBlocking { assertTrue(app.accounts.sync.now(), "trying again wouldn't help") }
        assertTrue(signedIn.needsSignIn)
        app.moveTo("08:00")
        assertIs<Phase.Ringing>(app.engine.state.value.phase)
        cloud.problem = null
        app.signIn()
        assertFalse(signedIn.needsSignIn)
        assertEquals(listOf("Iron", "Zinc"), app.medNames)
        assertEquals(listOf("Iron", "Zinc"), medsInAccount)
    }

    @Test
    fun `what the account has that this version can't read is never mixed with the phone's meds`() {
        app.add("Iron", "08:00")
        cloud.hasUnreadable = true
        app.signIn()
        assertEquals(AccountState.SignedOut(SignInProblem.NEEDS_UPDATE), app.accounts.state.value)
        assertNull(app.user.value)
        assertEquals(emptyList(), runBlocking { other.changes(ANNA.id) }.meds)
        assertEquals(listOf("Iron"), app.medNames)
    }

    @Test
    fun `a choice left open ends when the account gets something that this version can't read`() {
        signInWithMedsInBoth()
        cloud.hasUnreadable = true
        app.restartAccounts()
        assertEquals(AccountState.SignedOut(SignInProblem.NEEDS_UPDATE), state)
        assertNull(app.user.value)
        assertNull(app.syncStore.membership)
        assertEquals(listOf("Iron"), app.medNames)
        assertEquals(listOf("Zinc"), medsInAccount)
    }

    @Test
    fun `another account can't take over the meds of this one`() {
        app.add("Iron", "08:00")
        app.signIn()
        app.user.value = null
        app.signIn(User("bertta", "bertta@example.com"))
        assertEquals(SignInProblem.OTHER_ACCOUNT, signedIn.problem)
        assertTrue(signedIn.needsSignIn)
        assertEquals(emptyList(), runBlocking { other.changes("bertta") }.meds)
        assertEquals(listOf("Iron"), app.medNames)
    }

    @Test
    fun `only the phone's own changes ask for a sync, once each`() {
        app.accounts.start()
        app.signIn()
        app.jobs.clear()
        cloud.problem = UNREACHABLE
        app.add("Iron", "08:00")
        app.moveTo("08:00")
        assertEquals(listOf("soon"), app.jobs)
        cloud.problem = null
        runBlocking { assertTrue(app.accounts.sync.now()) }
        putInAccount("Zinc")
        runBlocking { assertTrue(app.accounts.sync.now()) }
        assertEquals(listOf("Iron", "Zinc"), app.medNames)
        assertEquals(listOf("soon"), app.jobs)
    }

    @Test
    fun `the account's picture is fetched once, and deleted when signing out`() {
        val fetched = mutableListOf<String>()
        app.onAccountPhoto = { address -> address.encodeToByteArray().also { fetched += address } }
        fun photo() = (app.accounts.state.value as? AccountState.SignedIn)?.photo
        app.accounts.start()
        app.signIn(ANNA.copy(photo = "https://example.com/anna"))
        assertEquals("https://example.com/anna", photo()?.readText())
        app.restartAccounts()
        assertEquals("https://example.com/anna", photo()?.readText())
        assertEquals(listOf("https://example.com/anna"), fetched)
        app.accounts.signOut()
        assertEquals(emptyList(), app.accountPhotos.list().orEmpty().toList())
    }

    @Test
    fun `without a connection the picture is fetched at the next start`() {
        app.accounts.start()
        app.signIn(ANNA.copy(photo = "https://example.com/anna"))
        assertNull(assertIs<AccountState.SignedIn>(app.accounts.state.value).photo)
        app.onAccountPhoto = { byteArrayOf(1) }
        app.restartAccounts()
        assertNotNull(assertIs<AccountState.SignedIn>(app.accounts.state.value).photo)
    }
}
