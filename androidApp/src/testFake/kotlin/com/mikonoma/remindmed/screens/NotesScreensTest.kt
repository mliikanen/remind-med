package com.mikonoma.remindmed.screens

import org.junit.Test

private const val FILLED_IN = "Filled in from the note"

class NotesScreensTest : ScreenTest() {
    private fun fillInFrom(note: String) {
        type("Note", note)
        tap("Fill in from note")
    }

    @Test
    fun `the first time, connecting and choosing a model lose nothing, and the note is kept as written`() {
        val note = "1 tabletti aamulla ja 2 tablettia illalla\n10 vrk."
        val app = openApp()
        tap("Add a med")
        type("Name", "Kefalex")
        fillInFrom(note)
        see(Regex("What should read your notes.*"))
        tap("Scripted")
        see(Regex("When you choose .*that note is sent to Scripted.*"))
        // Coming back without approving changes nothing.
        tap("Connect Scripted")
        openedOutside()
        see("Kefalex")
        tap("Connect Scripted")
        approve(app)
        tap(Regex("Scripted Free.*"))
        see(Regex("Filled in from the note.*"))
        see("Added 08:00, 1 tabletti")
        see("Added 20:00, 2 tablettia")
        see(Regex("Last day: No last day → .*"))
        see("Kefalex")
        tap("Save")
        tap("Meds")
        see(Regex("Every day at 08:00, 20:00 · Until .*"))
        tap("Kefalex")
        see(note)
    }

    @Test
    fun `an existing med is filled in, and undone`() {
        openAppWithModel(model = "Scripted Free", reminders = "3600: Iron")
        tap("Iron")
        fillInFrom("1 tabletti 3 kertaa")
        see("Added 14:00, 1 tabletti")
        see("The note doesn't say when, so the app chose this time")
        tap("Undo")
        dontSee("Added 14:00, 1 tabletti")
        see("1 tabletti 3 kertaa")
        see("1 tablet")
        fillInFrom("1 tabletti aamulla ennen muita")
        see("Taken on its own, and other meds wait 30 min")
        see("Other meds wait")
    }

    @Test
    fun `what was filled in is highlighted until it is changed or undone`() {
        openAppWithModel(model = "Scripted Free")
        tap("Add a med")
        type("Name", "Kefalex")
        fillInFrom("1 tabletti aamulla ja 2 tablettia illalla")
        for (value in listOf("08:00", "1 tabletti", "20:00", "2 tablettia")) see(value, FILLED_IN)
        dontSee("Kefalex", FILLED_IN)
        dontSee("Every day", FILLED_IN)
        type("Amount", "3 tablettia")
        dontSee("3 tablettia", FILLED_IN)
        for (value in listOf("08:00", "20:00", "2 tablettia")) see(value, FILLED_IN)

        fillInFrom("1 tabletti aamulla ennen muita")
        see("Take on its own", FILLED_IN)
        tap("Undo")
        dontSee("Take on its own", FILLED_IN)
        see("20:00", FILLED_IN)
        dontSee("3 tablettia", FILLED_IN)
    }

    @Test
    fun `highlighted days lose it with their number, and a highlighted time still shows its problem`() {
        openAppWithModel(model = "Scripted Free")
        tap("Add a med")
        type("Name", "Kefalex")
        fillInFrom("1 tabletti aamulla ja illalla joka kolmas päivä")
        see("Every few days", FILLED_IN)
        see("3", FILLED_IN)
        see("30 min", FILLED_IN)
        dontSee("45 min", FILLED_IN)
        type("Days from one to the next", "4")
        dontSee("Every few days", FILLED_IN)
        dontSee("4", FILLED_IN)
        see("30 min", FILLED_IN)

        fillInFrom("1 tabletti aamulla maanantaisin")
        see("Mon", FILLED_IN)
        dontSee("Tue", FILLED_IN)
        fillInFrom("1 tabletti aamulla ja illalla joka kolmas päivä")
        // Until the answer is there, a time can still be added, which the answer then replaces.
        see("20:00", FILLED_IN)

        tap("Add a time")
        tap("00:00")
        tap("8 hours")
        tap("OK")
        tap("Save")
        see("The same time is there twice")
        see("08:00", FILLED_IN)
    }

    @Test
    fun `what can't be filled in says why, and a slow answer can be cancelled`() {
        openAppWithModel(model = "Scripted Free")
        tap("Add a med")
        fillInFrom("1 tabletti tarvittaessa")
        see(Regex("The note says to take this only when needed.*"))
        fillInFrom("offline")
        see(Regex("No connection.*"))
        fillInFrom("busy")
        see(Regex("Scripted Free is busy.*"))
        see("Choose another model")
        fillInFrom("slow")
        see("Asking Scripted Free…")
        tap("Cancel")
        see("Fill in from note")
    }

    @Test
    fun `Gemini reads on the phone or online, and says where`() {
        openApp()
        tap("Add a med")
        fillInFrom("1 tabletti aamulla maanantaisin")
        tap("Google Gemini")
        see(Regex("Google's Gemini can read your notes online or on this phone.*for a limited time to find misuse."))
        tap("Choose how notes are read")
        see(Regex("Notes are never sent anywhere.*"))
        tap(Regex("Automatic.*"))
        see("Use Automatic?")
        tap("Use anyway")
        see(Regex("You aren't signed in, and this phone has no model.*"))
        tap("Open settings")
        see(Regex("You aren't signed in, so notes aren't read online.*"))
        tap("Download")
        see("This phone has its own model for reading notes.")
        tap("Close")
        tap("Fill in from note")
        see("Read on this phone.")
        see("Mon", FILLED_IN)

        fillInFrom("")
        tap("Close")
        tap("Discard")
        tap("Meds")
        tap("Account and settings")
        tap("Sign in with Google")
        see("Signed in as anna@example.com")
        tap("Close")
        tap("Add a med")
        fillInFrom("1 tabletti 3 kertaa")
        see("Read online.")
        dontSee(Regex("Sometimes got the days wrong.*"))
        fillInFrom("1 tabletti 3 kertaa offline")
        see("Read on this phone, because there was no connection.")
    }

    @Test
    fun `only the user changes a model that can't be used`() {
        openAppWithModel(model = "Scripted Withdrawn").also {
            tap("Add a med")
            fillInFrom("1 tabletti 3 kertaa")
            see("Scripted Withdrawn is no longer available at Scripted.")
            tap("Choose another model")
            tap(Regex("Scripted Paid.*"))
            see(Regex("Scripted says there is no credit left.*"))
            see("Add credit")
            it.close()
        }
        openApp()
        tap("Meds")
        tap("Account and settings")
        see("Scripted can't be used now")
        see(Regex("Notes are read by Scripted Paid.*"))
        tap("Change model")
        dontSee("Scripted Careless")
        tap(Regex("More models.*"))
        tap("Scripted Careless")
        see(Regex("Sometimes got the days wrong in our tests. Check all.*"))
        tap("Cancel")
        type("Search models", "somebody")
        dontSee("Scripted Careless")
        tap("Somebody's Model")
        see(Regex("Notes are read by Somebody's Model.*"))
        see(Regex("This model hasn't been tested with the app.*"))
        dontSee("Scripted can't be used now")
        tap("Disconnect")
        see("Connect Scripted")
    }
}
