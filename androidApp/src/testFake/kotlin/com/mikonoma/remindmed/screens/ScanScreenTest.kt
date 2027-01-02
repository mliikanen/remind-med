package com.mikonoma.remindmed.screens

import androidx.test.core.app.ActivityScenario
import com.mikonoma.remindmed.MainActivity
import com.mikonoma.remindmed.labels.packageOfTestamed
import com.mikonoma.remindmed.labels.sticker
import org.junit.Test

/** With a stand-in for the text recognition, and the real register: 163048 is Kefalex 500 mg. */
class ScanScreenTest : ScreenTest() {
    private fun scan(app: ActivityScenario<MainActivity>, label: String?, button: String = "Scan label") {
        tap(button)
        photograph(app, label)
    }

    @Test
    fun `a sticker fills in a new med`() {
        val app = openApp()
        tap("Add a med")
        AppAtNoon.onLabel = sticker("1 tabletti aamulla", "ja 2 illalla", number = "16 30 48", ingredient = "Kefaleksiini")
        scan(app, "sticker")
        see("Read from the label. Check that it's right.")
        see("Name: Kefalex 500 mg")
        see("Kefalex 500 mg")
        see("1 tabletti aamulla ja 2 illalla")
        dontSee(Regex(".*MALLI.*"))
        tap("Got it")
        dontSee("Name: Kefalex 500 mg")
        tap("Save")
        tap("Meds")
        see("Kefalex 500 mg")
    }

    @Test
    fun `a new sticker for a med is undone, and a package has no instructions`() {
        val app = openApp(reminders = "3600: Iron")
        tap("Meds")
        tap("Iron")
        type("Note", "1 tablet")
        AppAtNoon.onLabel = sticker("2 tablettia aamulla", number = "16 30 48", ingredient = "Kefaleksiini")
        scan(app, "new sticker")
        see("The label is for Kefalex 500 mg. The name here stays as it was.")
        see("2 tablettia aamulla")
        tap("Undo")
        see("1 tablet")
        dontSee("2 tablettia aamulla")
        AppAtNoon.onLabel = packageOfTestamed
        scan(app, "package")
        see(Regex("The label couldn't be read.*"))
    }

    @Test
    fun `nothing found offers to scan again, and no photo changes nothing`() {
        val app = openApp()
        tap("Add a med")
        AppAtNoon.onLabel = emptyList()
        scan(app, "blurred")
        see(Regex("The label couldn't be read.*"))
        AppAtNoon.onLabel = sticker("1 tabletti")
        scan(app, "sticker", button = "Scan again")
        see("The app couldn't tell which med the label is for.")
        see("1 tabletti")
        scan(app, label = null)
        see("1 tabletti")
        see("The app couldn't tell which med the label is for.")
    }

    @Test
    fun `the screen can be recreated while the camera is open`() {
        val app = openApp()
        tap("Add a med")
        type("Name", "Own name")
        AppAtNoon.onLabel = sticker("1 tabletti")
        tap("Scan label")
        waitForPhone("the camera") { true }
        app.recreate()
        photograph(app, "sticker")
        see("Own name")
        see("1 tabletti")
    }

    @Test
    fun `the settings tell what scanning uses`() {
        openApp()
        tap("Meds")
        tap("Account and settings")
        see(Regex("Photos of labels are read on the phone.*ML Kit.*statistics.*"))
        see(Regex("The names of meds come from .*Fimea.* as of .* 20\\d\\d .*"))
    }
}
