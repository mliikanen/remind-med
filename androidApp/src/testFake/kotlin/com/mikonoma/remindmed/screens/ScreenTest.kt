package com.mikonoma.remindmed.screens

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Application
import android.app.KeyguardManager
import android.app.KeyguardManager.KeyguardDismissCallback
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.media.AudioManager.STREAM_ALARM
import android.os.VibratorManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.mikonoma.remindmed.MainActivity
import com.mikonoma.remindmed.RemindMedApp
import com.mikonoma.remindmed.ScriptedApproval
import com.mikonoma.remindmed.ScriptedCamera
import com.mikonoma.remindmed.alarm.RingingService
import com.mikonoma.remindmed.labels.TextLine
import com.mikonoma.remindmed.labels.TextRecognizer
import com.mikonoma.remindmed.notes.KeystoreCipher
import com.mikonoma.remindmed.sync.OtherPhone
import com.mikonoma.remindmed.sync.scriptedAccounts
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowKeyguardManager
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowNotificationManager
import org.robolectric.shadows.ShadowSettings
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * The whole `fake` app in Robolectric, used through its screens as a user does (docs/test-strategy.md). Texts are matched whole, like in
 * Maestro. What Android does between the app's parts, such as opening the ringing screen, is done here with what the app gave Android.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    application = AppAtNoon::class,
    sdk = [36],
    qualifiers = "w411dp-h914dp-xxhdpi",
    shadows = [ReversingCipher::class, NotificationsOfPhone::class, KeyguardOfPhone::class],
    instrumentedPackages = ["com.mikonoma.remindmed.notes"],
)
abstract class ScreenTest {
    val compose = createEmptyComposeRule()

    /** From the outside in: the app closes only after the screenshot of a failure. */
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(PhoneWithApp()).around(ScreenshotOfFailure()).around(compose)

    /** Whether the phone needs its PIN. If the app asked to unlock it, it is told when that happens. */
    protected var isLocked by KeyguardOfPhone::isLocked

    /** The phone is unlocked while the screen that asked for it is being replaced, so Android has no one to tell. */
    protected fun unlockUnnoticed() = KeyguardOfPhone.reset()

    /** As after a restart, when Android still has work to do before the phone counts as unlocked. */
    protected fun sayUnlockedTooEarly() {
        compose.waitForIdle()
        KeyguardOfPhone.tell { onDismissSucceeded() }
    }

    /** The user goes back from the PIN. */
    protected fun cancelUnlocking() {
        compose.waitForIdle()
        KeyguardOfPhone.tell { onDismissCancelled() }
    }

    protected fun idleFor(seconds: Long) = ShadowLooper.idleMainLooper(seconds, TimeUnit.SECONDS)

    protected val phone: Application get() = RuntimeEnvironment.getApplication()
    private val alarms get() = shadowOf(phone.getSystemService(AlarmManager::class.java))
    private val opened = mutableListOf<ActivityScenario<*>>()
    private var ringing: ServiceController<RingingService>? = null

    private inner class PhoneWithApp : ExternalResource() {
        override fun before() = setUpPhone()

        override fun after() = closeApp()
    }

    private fun setUpPhone() {
        AppAtNoon.afterNoon = Duration.ZERO
        ShadowSettings.set24HourTimeFormat(true)
        // Not the default length of 0: a sound like that, repeated, never lets the main thread rest.
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(SOUND_MS, 0) }
        shadowOf(phone).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotificationsOfPhone.canUseFullScreen = true
        KeyguardOfPhone.reset()
        scriptedAccounts.clear()
        forgetSharedFolders()
        callMode(AudioManager.MODE_NORMAL)
        phone.getSystemService(AudioManager::class.java).run { setStreamVolume(STREAM_ALARM, getStreamMaxVolume(STREAM_ALARM), 0) }
    }

    /** Each test has folders of its own, and this remembers the first one's. */
    private fun forgetSharedFolders() {
        val folders = FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.get(null) as MutableMap<*, *>
        folders.clear()
    }

    private fun closeApp() {
        opened.asReversed().forEach { it.close() }
        ringing?.destroy()
    }

    /** What Android tells of calls: one of the modes of [AudioManager]. */
    protected fun callMode(mode: Int) {
        phone.getSystemService(AudioManager::class.java).mode = mode
    }

    /** The sound goes on and off together with the vibration. */
    protected val isAlarmOn get() = shadowOf(phone.getSystemService(VibratorManager::class.java).defaultVibrator).isVibrating

    /** Opens the app, with the arguments that flows give it (`TestControls`). */
    protected fun openApp(reminders: String? = null, vararg seconds: Pair<String, Int>): ActivityScenario<MainActivity> {
        val intent = Intent(phone, MainActivity::class.java).putExtra("reminders", reminders)
        seconds.forEach { (name, length) -> intent.putExtra(name, length) }
        return open(intent)
    }

    /** Another phone with the same account. */
    protected val otherPhone by lazy { OtherPhone(scriptedAccounts, { NOON.atZone(ZoneId.systemDefault()).toInstant() }, ZoneId::systemDefault) }

    /** The user approves in what stands in for the browser, which leads back to the app. */
    protected fun approve(app: ActivityScenario<MainActivity>) {
        val browser = open<ScriptedApproval>(openedOutside().setClass(phone, ScriptedApproval::class.java))
        tap("Approve")
        val link = openedOutside()
        browser.close()
        returnTo(app, link)
    }

    protected fun waitForCamera() = waitForPhone("the camera") { shadowOf(phone).peekNextStartedActivity() != null }

    /** The user takes a photo of one of the scripted labels in what stands in for the camera app. Null goes back without one. */
    protected fun photograph(app: ActivityScenario<MainActivity>, label: String?) {
        waitForCamera()
        val request = shadowOf(phone).nextStartedActivityForResult
        val camera = ActivityScenario.launchActivityForResult<ScriptedCamera>(request.intent)
        shadowOf(phone).clearNextStartedActivities()
        if (label != null) tap(label) else camera.onActivity { it.finish() }
        val result = camera.result
        camera.close()
        app.onActivity { it.activityResultRegistry.dispatchResult(request.requestCode, result.resultCode, result.resultData) }
    }

    protected fun openAppWithModel(model: String = "Scripted Free", reminders: String? = null): ActivityScenario<MainActivity> {
        val app = openApp(reminders)
        tap("Meds")
        tap("Account and settings")
        tap("Scripted")
        tap("Connect Scripted")
        approve(app)
        see(Regex("Scripted is connected.*"))
        tap("Choose a model")
        tap(Regex("$model.*"))
        see(Regex("Notes are read by $model.*"))
        tap("Close")
        return app
    }

    protected fun <A : Activity> open(intent: Intent): ActivityScenario<A> = ActivityScenario.launch<A>(intent).also(opened::add).also {
        shadowOf(phone).clearNextStartedActivities()
    }

    /** The app is done once the alarm is set. Android does the waiting, and [ring] is what comes of it. */
    protected fun seeAlarmAt(time: String) {
        val expected = NOON.toLocalDate().atTime(LocalTime.parse(time))
        waitForPhone("an alarm at $time") { nextAlarm()?.let { LocalDateTime.ofInstant(it, ZoneId.systemDefault()) } == expected }
    }

    private fun nextAlarm() = alarms.peekNextScheduledAlarm()?.let { Instant.ofEpochMilli(it.triggerAtMs) }

    /** The scheduled alarm goes off, and Android opens the ringing screen over the lock screen. */
    protected fun ring(): ActivityScenario<Activity> {
        soundAlarm()
        return open(shadowOf(notification().fullScreenIntent).savedIntent)
    }

    /** The scheduled alarm goes off, and Android shows only the notification. */
    protected fun soundAlarm() {
        waitForPhone("an alarm that is due") { nextAlarm()?.let { it <= NOON.atZone(ZoneId.systemDefault()).toInstant() } == true }
        alarms.fireAlarm(checkNotNull(alarms.peekNextScheduledAlarm()))
        waitForPhone("the ringing service") { shadowOf(phone).peekNextStartedService() != null }
        ringing = Robolectric.buildService(RingingService::class.java, shadowOf(phone).nextStartedService).create().startCommand(0, 1)
    }

    /** Android removes the one before it, and Robolectric doesn't. */
    protected fun notification(): Notification {
        val id = shadowOf(checkNotNull(ringing).get()).lastForegroundNotificationId
        return shadowOf(phone.getSystemService(NotificationManager::class.java)).getNotification(id)
    }

    /** What the app opened outside itself, such as the browser. */
    protected fun openedOutside(): Intent {
        waitForPhone("something opened") { shadowOf(phone).peekNextStartedActivity() != null }
        return shadowOf(phone).nextStartedActivity
    }

    /** The screen with this test tag is open. */
    protected fun seeScreen(tag: String) = see(hasTestTag(tag), "the screen '$tag'")

    protected fun see(text: String) = see(hasWhole(text), "'$text'")

    protected fun see(text: Regex) = see(hasWhole(text), "$text")

    /** Something with this text, of which screen readers also say [description]. */
    protected fun see(text: String, description: String) = see(hasWhole(text) and isSaidToBe(description), "'$text' ($description)")

    protected fun dontSee(text: String, description: String) = waitUntil("no '$text' ($description)") { !exists(hasWhole(text) and isSaidToBe(description)) }

    protected fun dontSee(text: String) = waitUntil("no '$text'") { !exists(hasWhole(text)) }

    protected fun dontSee(text: Regex) = waitUntil("no $text") { !exists(hasWhole(text)) }

    /** Each of these below the one before it. */
    protected fun seeInOrder(vararg texts: Regex) {
        texts.forEach(::see)
        val tops = texts.map { compose.onNode(hasWhole(it)).fetchSemanticsNode().positionInRoot.y }
        check(tops == tops.sorted()) { "${texts.asList()} are at $tops" }
    }

    protected fun tap(text: Regex) {
        val wanted = hasWhole(text) and hasClickAction()
        awaitOne(wanted, "$text")
        show(wanted).performClick()
    }

    /** Keeps a finger on it, which a button can ask for so that a tap by mistake does nothing. */
    protected fun hold(text: String, millis: Long = 1_000) {
        val wanted = hasWhole(text) and hasClickAction()
        awaitOne(wanted, "'$text'")
        show(wanted).performTouchInput { down(center) }
        // Otherwise the clock runs on until the button is full.
        compose.mainClock.autoAdvance = false
        try {
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(millis)
            // What it did may have closed the screen.
            if (exists(wanted)) compose.onNode(wanted).performTouchInput { up() }
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    /** As screen readers and switches do. */
    protected fun activate(text: String, description: String) {
        val wanted = hasWhole(text) and SemanticsMatcher("'$description'") { it.config.getOrNull(SemanticsActions.OnClick)?.label == description }
        awaitOne(wanted, "'$text' ($description)")
        show(wanted).performSemanticsAction(SemanticsActions.OnClick)
    }

    protected fun tap(text: String) {
        val wanted = hasWhole(text) and hasClickAction()
        awaitOne(wanted, "'$text'")
        show(wanted).performClick()
    }

    /** By its test tag, as its text is also elsewhere. */
    protected fun tapTagged(tag: String) {
        awaitOne(hasTestTag(tag), "'$tag'")
        show(hasTestTag(tag)).performClick()
    }

    /** What has the test tag [tag] in the [item] of a list that shows [text]. */
    protected fun tapIn(item: String, text: String, tag: String) {
        val wanted = hasTestTag(tag) and hasAnyAncestor(hasTestTag(item) and (hasWhole(text) or hasAnyDescendant(hasWhole(text))))
        awaitOne(wanted, "'$tag' of '$text'")
        show(wanted).performClick()
    }

    /** Replaces what is in the field that has this label or text, or in the one at [index] of them. */
    protected fun type(field: String, text: String, index: Int = 0) {
        val wanted = hasWhole(field) and hasSetTextAction()
        see(wanted, "the field '$field'")
        compose.onAllNodes(wanted)[index].performScrollTo().performTextReplacement(text)
        // What typing changes around the field must not end it.
        waitUntil("the focus to stay in '$field'") { exists(hasWhole(text) and hasSetTextAction() and isFocused()) }
    }

    /** As the keyboard moves it. */
    protected fun focusOn(field: String, index: Int = 0) {
        compose.onAllNodes(hasWhole(field) and hasSetTextAction())[index].performScrollTo().performSemanticsAction(SemanticsActions.RequestFocus)
    }

    /** Where the cursor is, in the field that has the focus. */
    protected fun append(field: String, text: String) = compose.onNode(hasWhole(field) and hasSetTextAction() and isFocused()).performTextInput(text)

    /** Now, without waiting. */
    protected fun exists(text: String, description: String? = null) =
        exists(if (description == null) hasWhole(text) else hasWhole(text) and isSaidToBe(description))

    /** As screen readers do it, without a touch. */
    protected fun click(text: String) {
        val it = hasWhole(text) and hasClickAction()
        // Scrolling needs the clock to go on.
        (if (compose.mainClock.autoAdvance) show(it) else compose.onNode(it)).performSemanticsAction(SemanticsActions.OnClick)
    }

    /** What is drawn behind what has this text, [fromLeft] of its edge. */
    protected fun colorBehind(text: String, index: Int = 0, fromLeft: Int = 20): Color =
        compose.onAllNodes(hasWhole(text) and hasClickAction())[index].captureToImage().run { toPixelMap()[fromLeft, height / 2] }

    protected fun widthOf(text: String): Int = compose.onNode(hasWhole(text) and hasClickAction()).fetchSemanticsNode().size.width

    protected fun topOf(text: String): Float = compose.onNode(hasWhole(text) and hasClickAction()).fetchSemanticsNode().positionInRoot.y

    /** Counted from where reading starts, for things as wide as this one. */
    protected fun columnOf(text: String): Int {
        see(text)
        return compose.onNode(hasWhole(text)).fetchSemanticsNode().run { positionInRoot.x.toInt() / size.width }
    }

    protected fun back(app: ActivityScenario<MainActivity>) {
        compose.waitForIdle()
        app.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    }

    /** Another app, or Android, opens a link in the app that is already open. */
    protected fun returnTo(app: ActivityScenario<MainActivity>, link: Intent) =
        app.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, link) }

    protected fun waitUntil(wanted: String, isDone: () -> Boolean) = try {
        compose.waitUntil(TIMEOUT_MS, isDone)
    } catch (e: ComposeTimeoutException) {
        throw AssertionError(
            "Waited for $wanted. On the screen:\n${compose.onAllNodes(isRoot()).fetchSemanticsNodes().joinToString("\n") {
                it.allTexts()
            }}",
            e,
        )
    }

    /** Waits for something that isn't on a screen. None needs to be open. */
    protected fun waitForPhone(wanted: String, isDone: () -> Boolean) {
        val deadline = System.nanoTime() + TIMEOUT_MS * 1_000_000
        while (!isDone()) {
            if (System.nanoTime() > deadline) throw AssertionError("Waited for $wanted.")
            ShadowLooper.idleMainLooper(STEP_MS, TimeUnit.MILLISECONDS)
            Thread.sleep(1)
        }
    }

    /** In the part of the screen that is visible, after scrolling there as a user would. */
    private fun see(wanted: SemanticsMatcher, name: String) = waitUntil(name) {
        val all = compose.onAllNodes(wanted)
        all.fetchSemanticsNodes(atLeastOneRootRequired = false).indices.any {
            isSeen(all[it], isInScroll = exists(wanted and hasAnyAncestor(hasScrollAction())))
        }
    }

    private fun isSeen(node: SemanticsNodeInteraction, isInScroll: Boolean) = try {
        if (isInScroll) node.performScrollTo()
        node.isDisplayed()
    } catch (_: AssertionError) {
        // It is gone meanwhile, or isn't the one that scrolls.
        false
    }

    /** What was tapped before may still be changing the screen. */
    private fun awaitOne(wanted: SemanticsMatcher, name: String) {
        waitUntil("one $name to tap") { compose.onAllNodes(wanted).fetchSemanticsNodes(atLeastOneRootRequired = false).size == 1 }
        checkTags()
    }

    /** Whatever the user can tap or type in has a test tag (docs/test-strategy.md). What is inside Material's pickers can't get one. */
    private fun checkTags() {
        val inPicker = hasAnyAncestor(hasTestTag("time-picker") or hasTestTag("date-picker"))
        val hasTag = SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag)
        val untagged = (hasClickAction() or hasSetTextAction()) and !hasTag and !inPicker
        val found = compose.onAllNodes(untagged).fetchSemanticsNodes(atLeastOneRootRequired = false).map { it.allTexts() }
        check(found.isEmpty()) { "without a test tag: $found" }
    }

    private fun exists(wanted: SemanticsMatcher) = compose.onAllNodes(wanted).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun show(wanted: SemanticsMatcher) = compose.onNode(wanted).also {
        if (exists(wanted and hasAnyAncestor(hasScrollAction()))) it.performScrollTo()
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val STEP_MS = 20L
        const val SOUND_MS = 10_000
    }
}

/** Roborazzi's report shows the picture, and the test's own report says where it is. */
@OptIn(ExperimentalRoborazziApi::class)
private class ScreenshotOfFailure : TestWatcher() {
    private val Description.picture get() = File("build/outputs/roborazzi/${testClass.simpleName} $methodName.png")

    override fun starting(description: Description) {
        description.picture.delete()
    }

    override fun failed(e: Throwable, description: Description) {
        // There is nothing to compare it with.
        captureScreenRoboImage(description.picture.path, RoborazziOptions(taskType = RoborazziTaskType.Record))
        println("The screen when it failed: ${description.picture.toURI()}")
    }
}

private fun hasWhole(text: String) = SemanticsMatcher("'$text'") { node -> node.texts().any { it == text } }

private fun hasWhole(text: Regex) = SemanticsMatcher("$text") { node -> node.texts().any(text::matches) }

private fun isSaidToBe(description: String) = SemanticsMatcher(description) { node ->
    description in node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() ||
        node.config.getOrNull(SemanticsProperties.StateDescription) == description
}

private fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
    listOfNotNull(config.getOrNull(SemanticsProperties.EditableText)?.text) +
    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

private fun SemanticsNode.allTexts(): String = (texts() + children.map { it.allTexts() }).filter(String::isNotEmpty).joinToString(" | ")

private val NOON = LocalDateTime.of(2027, 1, 11, 12, 0)

/** The app on a Monday when it is always noon, or [afterNoon]. */
class AppAtNoon : RemindMedApp() {
    override fun now(): Instant = NOON.atZone(ZoneId.systemDefault()).toInstant() + afterNoon

    override fun recognizer() = TextRecognizer { onLabel }

    companion object {
        /** What is read from any photo. */
        var onLabel: List<TextLine> = emptyList()

        /** Less than a second: only to tell two moments apart. */
        var afterNoon: Duration = Duration.ZERO
    }
}

/** Robolectric itself always says that full-screen alarms aren't allowed. */
@Implements(NotificationManager::class)
class NotificationsOfPhone : ShadowNotificationManager() {
    @Implementation
    fun canUseFullScreenIntent() = canUseFullScreen

    companion object {
        var canUseFullScreen = true
    }
}

/** Robolectric has no secure hardware to keep a key in, so only Maestro covers the real one. */
@Implements(KeystoreCipher::class)
class ReversingCipher {
    @Implementation
    fun encrypt(text: String) = text.reversed()

    @Implementation
    fun decrypt(text: String): String? = text.reversed()
}

/** As Android does, and Robolectric doesn't, it takes several requests, and tells nothing to an activity that is gone. */
@Implements(KeyguardManager::class)
class KeyguardOfPhone : ShadowKeyguardManager() {
    @Implementation
    override fun isDeviceLocked() = isLocked

    @Implementation
    override fun requestDismissKeyguard(activity: Activity, callback: KeyguardDismissCallback) {
        if (isLocked) requests += activity to callback else callback.onDismissError()
    }

    companion object {
        private val requests = mutableListOf<Pair<Activity, KeyguardDismissCallback>>()

        var isLocked = false
            set(value) {
                field = value
                if (!value) tell { onDismissSucceeded() }
            }

        fun tell(message: KeyguardDismissCallback.() -> Unit) {
            val told = requests.filterNot { (activity, _) -> activity.isDestroyed }
            requests.clear()
            told.forEach { (_, callback) -> callback.message() }
        }

        fun reset() {
            requests.clear()
            isLocked = false
        }
    }
}
