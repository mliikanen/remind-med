package com.mikonoma.remindmed.screens

import org.junit.Test
import org.robolectric.RuntimeEnvironment

class HistoryScreenTest : ScreenTest() {
    @Test
    fun `without meds it says what will be here`() {
        openApp()
        tap("History")
        see("No doses yet")
    }

    @Test
    fun `today is listed with the time of each answer, and its circle fills`() {
        openApp(reminders = "-1: Iron, Salt; 900: Zinc")
        tapIn("due-med", "Iron", "due-med-taken")
        tap("Skip")
        tap("History")
        see("January 2027")
        see("Taken at 12:00")
        see("Skipped at 12:00")
        see("Upcoming")
        see("January 11, 2027, Today, 1 of 3 doses taken")
    }

    @Test
    fun `a tapped day is listed instead`() {
        openApp(reminders = "-1: Iron")
        tap("History")
        tap("January 5, 2027, No doses")
        see("No doses were recorded.")
        dontSee("Iron")
    }

    @Test
    fun `the list names the meds of each day by what became of them`() {
        val app = openApp(reminders = "-1: Iron, Salt")
        tapIn("due-med", "Iron", "due-med-taken")
        tap("Skip")
        tap("History")
        tap("List")
        see("Mon, January 11 · Today")
        see("1 of 2 doses taken")
        see("Skipped  Salt 11:59")
        see("Taken  Iron 11:59")
        app.recreate()
        see("Mon, January 11 · Today")
        tap("Calendar")
        see("Taken at 12:00")
    }

    @Test
    fun `the week starts on the day that is usual for the phone's region`() {
        openApp(reminders = "-1: Iron")
        tap("History")
        check(columnOf("January 10, 2027, No doses") == 0) { "Sunday isn't first" }
    }

    @Test
    fun `the week starts on Monday in Finland`() {
        RuntimeEnvironment.setQualifiers("+en-rFI")
        openApp(reminders = "-1: Iron")
        tap("History")
        check(columnOf("11 January 2027, Today, 0 of 1 dose taken") == 0) { "Monday isn't first" }
    }

    @Test
    fun `it is one of three main screens, which Back leaves for Today`() {
        val app = openApp(reminders = "-1: Iron")
        tap("History")
        tap("Meds")
        see("Add a med")
        tap("History")
        tap("January 5, 2027, No doses")
        app.recreate()
        see("No doses were recorded.")
        back(app)
        see("Time for your meds")
        tap("Meds")
        tap("History")
        tap("Today")
        see("Time for your meds")
    }
}
