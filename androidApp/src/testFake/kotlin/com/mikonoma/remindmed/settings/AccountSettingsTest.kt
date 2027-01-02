package com.mikonoma.remindmed.settings

import com.mikonoma.remindmed.Phone
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.meds.MedFormIntent
import com.mikonoma.remindmed.meds.MedFormProcessor
import com.mikonoma.remindmed.meds.MedQuestion
import com.mikonoma.remindmed.meds.MedsIntent
import com.mikonoma.remindmed.meds.MedsProcessor
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Schedule
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.sync.CloudException.Problem.UNREACHABLE
import com.mikonoma.remindmed.sync.FakeAccounts
import com.mikonoma.remindmed.sync.FakeCloud
import com.mikonoma.remindmed.sync.MedsChoice
import com.mikonoma.remindmed.sync.SignIn
import com.mikonoma.remindmed.sync.SignInProblem
import com.mikonoma.remindmed.today.TodayEffect
import com.mikonoma.remindmed.today.TodayIntent
import com.mikonoma.remindmed.today.TodayProcessor
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The account section of the settings, and the offer on the empty start screen. */
class AccountSettingsTest {
    private val service = FakeAccounts()
    private val cloud = FakeCloud(service)

    @get:Rule
    val app = TestApp(cloud)

    private val settings by lazy {
        SettingsProcessor(app.engineSettings, app.connecting, app.labels, app.accounts, app.phoneReading).apply { dispatch(SettingsIntent.Show) }
    }
    private val account get() = settings.state.account

    @Test
    fun `signing in asks Google, and then shows the account`() {
        val effects = app.effectsOf(settings)
        assertEquals(AccountState.SignedOut(), account)
        settings.dispatch(SettingsIntent.SignIn)
        assertEquals(listOf<SettingsEffect>(SettingsEffect.AskGoogle), effects)
        app.signIn()
        assertEquals("anna@example.com", assertIs<AccountState.SignedIn>(account).email)
    }

    @Test
    fun `a sign-in that fails is told`() {
        settings
        app.accounts.signIn { SignIn.Failed }
        assertEquals(AccountState.SignedOut(SignInProblem.FAILED), account)
    }

    /** The phone signs in with one med, and out again. Then it has another one. */
    private fun chooseBetween() {
        app.add("Zinc", "08:00")
        app.signIn()
        app.accounts.signOut()
        app.add("Iron", "08:00")
        app.signIn()
        assertEquals(AccountState.Choosing(listOf("Iron"), listOf("Zinc")), account)
    }

    @Test
    fun `cancelling the choice, and then keeping both`() {
        chooseBetween()
        settings.dispatch(SettingsIntent.ChooseMeds(MedsChoice.CANCEL))
        assertEquals(listOf("Iron"), app.medNames)
        assertEquals(AccountState.SignedOut(), account)
        app.signIn()
        settings.dispatch(SettingsIntent.ChooseMeds(MedsChoice.KEEP_BOTH))
        assertEquals(listOf("Iron", "Zinc"), app.medNames)
        assertIs<AccountState.SignedIn>(account)
    }

    @Test
    fun `only the account's meds, once it can be reached`() {
        chooseBetween()
        cloud.problem = UNREACHABLE
        settings.dispatch(SettingsIntent.ChooseMeds(MedsChoice.ASK_AGAIN))
        assertEquals(null, assertIs<AccountState.Choosing>(account).inAccount)
        cloud.problem = null
        settings.dispatch(SettingsIntent.ChooseMeds(MedsChoice.ASK_AGAIN))
        settings.dispatch(SettingsIntent.ChooseMeds(MedsChoice.KEEP_ACCOUNTS))
        assertEquals(listOf("Zinc"), app.medNames)
    }

    @Test
    fun `signing out has to be confirmed, and once more if changes would be lost`() {
        app.add("Iron", "08:00")
        app.signIn()
        settings.dispatch(SettingsIntent.SignOut)
        assertTrue(settings.state.isSigningOut)
        settings.dispatch(SettingsIntent.CancelSignOut)
        assertFalse(settings.state.isSigningOut)
        assertIs<AccountState.SignedIn>(account)

        cloud.problem = UNREACHABLE
        app.reminders.edit { pause(app.schedule("Iron")!!.med, Schedule.UNTIL_FURTHER_NOTICE) }
        settings.dispatch(SettingsIntent.SignOut)
        settings.dispatch(SettingsIntent.ConfirmSignOut)
        assertFalse(settings.state.isSigningOut)
        assertTrue(assertIs<AccountState.SignedIn>(account).wouldLoseChanges)
        settings.dispatch(SettingsIntent.CancelSignOut)
        assertFalse(assertIs<AccountState.SignedIn>(account).wouldLoseChanges)
        assertEquals(listOf("Iron"), app.medNames)

        settings.dispatch(SettingsIntent.SignOut)
        settings.dispatch(SettingsIntent.ConfirmSignOut)
        settings.dispatch(SettingsIntent.ConfirmSignOut)
        assertEquals(AccountState.SignedOut(), account)
        assertEquals(emptyList(), app.medNames)
    }

    @Test
    fun `the start screen offers signing in until someone has`() {
        val phone = object : Phone {
            override fun problems() = emptyList<Nothing>()

            override fun isNotificationQuestionAhead() = false

            override fun onNotificationsExplained() = Unit
        }
        val today = TodayProcessor(app.reminders, phone, app.accounts)
        val effects = app.effectsOf(today)
        assertTrue(today.state.isSignInOffered)
        today.dispatch(TodayIntent.OpenAccount)
        assertEquals(listOf<TodayEffect>(TodayEffect.ShowAccount), effects)
        app.signIn()
        assertFalse(today.state.isSignInOffered)
    }

    @Test
    fun `a med from a newer version can be looked at and not changed, until the app is updated`() {
        app.add("Iron", "08:00")
        app.add("Zinc", "08:00")
        app.signIn()
        val meds = MedsProcessor(app.reminders, app.accounts).apply { dispatch(MedsIntent.Show) }
        val form = MedFormProcessor(MedId("Iron"), app.reminders, app.notes, app.engineSettings, app.connecting, app.labels)
        form.dispatch(MedFormIntent.Show)
        meds.dispatch(MedsIntent.Ask(MedQuestion.Delete(MedId("Iron"), "Iron")))
        cloud.newer += MedId("Iron")
        runBlocking { app.accounts.sync.now() }
        assertEquals(mapOf("Iron" to true, "Zinc" to false), meds.state.meds.associate { it.med.name to it.needsUpdate })
        meds.dispatch(MedsIntent.Confirm)
        assertTrue(form.state.needsUpdate)
        form.dispatch(MedFormIntent.Change(assertNotNull(form.state.draft).copy(name = "Iron 2")))
        form.dispatch(MedFormIntent.Save)
        assertEquals(listOf("Iron", "Zinc"), app.medNames)
        app.restartAccounts()
        assertTrue(assertIs<AccountState.SignedIn>(app.accounts.state.value).needsUpdate, "it is remembered")

        cloud.newer.clear()
        runBlocking { app.accounts.sync.now() }
        assertFalse(form.state.needsUpdate)
        form.dispatch(MedFormIntent.Save)
        assertEquals(listOf("Iron 2", "Zinc"), app.medNames)
    }
}
