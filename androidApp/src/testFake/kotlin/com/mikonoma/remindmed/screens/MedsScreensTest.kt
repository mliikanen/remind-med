package com.mikonoma.remindmed.screens

import org.junit.Test

class MedsScreensTest : ScreenTest() {
    private fun addMed(name: String) {
        tap("Add a med")
        type("Name", name)
    }

    @Test
    fun `a new time starts with the previous amount`() {
        openApp()
        tap("Add a med")
        tap("Save")
        see("Enter a name")
        type("Name", "Iron")
        type("Amount", "2 tablets")
        tap("Add a time")
        type("2 tablets", "1 tablet", index = 1)
        tap("Save")
        tap("Meds")
        see("Every day at 08:00, 12:00")
        tap("Iron")
        see("2 tablets")
        see("1 tablet")
    }

    @Test
    fun `a cycle is described in words`() {
        openApp()
        addMed("Estrogen")
        tap("Days on and off")
        tap("Save")
        tap("Meds")
        see("21 days on, 7 days off at 08:00")
        see(Regex("Next: .* at 08:00"))
    }

    @Test
    fun `a time is moved, and going back asks before the edit is lost`() {
        val app = openApp()
        addMed("Iron")
        tap("Save")
        tap("Meds")
        tap("Iron")
        tap("08:00")
        tap("23 hours")
        tap("OK")
        back(app)
        see("Discard your edits?")
        tap("Keep editing")
        tap("Save")
        see("Every day at 23:00")
    }

    @Test
    fun `back from the meds leads to Today`() {
        val app = openApp(reminders = "-1: Iron")
        see("Time for your meds")
        tap("Meds")
        see(Regex("Every day at .*"))
        back(app)
        see("Time for your meds")
    }

    @Test
    fun `a med that is due can be paused, also until a date, resumed and deleted`() {
        openApp(reminders = "-1: Iron")
        see("Time for your meds")
        tap("Meds")
        tap("More for Iron")
        tap("Pause")
        see("Until further notice")
        tap("Pause")
        see("Paused")
        tap("Today")
        see("Nothing due")
        see("Skipped")
        tap("Meds")
        tap("More for Iron")
        tap("Resume")
        dontSee("Paused")
        tap("More for Iron")
        tap("Pause")
        tap("Until a date")
        tap("OK")
        see("Resumes tomorrow")
        tap("Pause")
        see("Paused until tomorrow")
        tap("More for Iron")
        tap("Delete")
        see("Delete Iron?")
        tap("Delete")
        see("No meds yet")
    }

    @Test
    fun `the form shows what a time would ring with`() {
        openApp()
        addMed("Vitamin D")
        see(Regex("Next: .* at 08:00, alone"))
        tap("Save")
        tap("Meds")
        addMed("Iron")
        see(Regex("Next: .* at 08:00, with Vitamin D"))
        tap("Take on its own")
        see("No wait")
        see(Regex("Next: .* at 08:00, alone"))
    }
}
