package com.mikonoma.remindmed.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.mikonoma.remindmed.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi")
class MedsScreensTest {
    @get:Rule(order = 0)
    val phone = object : org.junit.rules.ExternalResource() {
        override fun before() {
            val app = org.robolectric.RuntimeEnvironment.getApplication()
            org.robolectric.shadows.ShadowSettings.set24HourTimeFormat(true)
            org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    @get:Rule(order = 1)
    val screen = createAndroidComposeRule<MainActivity>()

    private fun tap(text: String) = screen.onNodeWithText(text).performClick()

    private fun waitFor(text: String) = try {
        screen.waitUntil(3_000) { screen.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
        throw AssertionError(
            "No '$text' in:\n" + screen.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().joinToString("\n") { root ->
                fun all(n: androidx.compose.ui.semantics.SemanticsNode): List<String> =
                    n.config.filter { it.key.name in setOf("Text", "EditableText", "ContentDescription") }.map { "${it.value}" } + n.children.flatMap(::all)
                all(root).joinToString(" | ")
            },
            e,
        )
    }

    private fun add(name: String) {
        waitFor("Add a med")
        tap("Add a med")
        waitFor("Name")
        screen.onNode(hasText("Name") and hasSetTextAction()).performTextInput(name)
    }

    @Test
    fun `a new time starts with the previous amount`() {
        waitFor("Add a med")
        tap("Add a med")
        waitFor("Save")
        tap("Save")
        waitFor("Enter a name")
        screen.onNode(hasText("Name") and hasSetTextAction()).performTextInput("Iron")
        screen.onNode(hasText("Amount") and hasSetTextAction()).performScrollTo().performTextInput("2 tablets")
        screen.onNodeWithText("Add a time").performScrollTo().performClick()
        screen.onAllNodesWithText("2 tablets")[1].performTextReplacement("1 tablet")
        tap("Save")
        waitFor("Next reminder")
        tap("Meds")
        waitFor("Every day at 08:00, 12:00")
        tap("Iron")
        waitFor("2 tablets")
        screen.onNodeWithText("1 tablet").assertExists()
    }

    @Test
    fun `a cycle in words`() {
        add("Estrogen")
        screen.onNodeWithText("Days on and off").performScrollTo().performClick()
        tap("Save")
        waitFor("Next reminder")
        tap("Meds")
        waitFor("21 days on, 7 days off at 08:00")
    }

    @Test
    fun `back asks before edits are lost, and deleting asks too`() {
        add("Iron")
        screen.waitForIdle()
        screen.runOnUiThread { screen.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Discard your edits?")
        tap("Keep editing")
        tap("Save")
        waitFor("Next reminder")
        tap("Meds")
        waitFor("Every day at 08:00")
        screen.onNodeWithContentDescription("More for Iron").performClick()
        waitFor("Delete")
        tap("Delete")
        waitFor("Delete Iron?")
        tap("Delete")
        waitFor("No meds yet")
        screen.onNodeWithText("No meds yet").assertIsDisplayed()
    }
}
