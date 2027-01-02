package com.mikonoma.remindmed.screens

import kotlinx.coroutines.runBlocking
import org.junit.Test

class AccountScreenTest : ScreenTest() {
    private fun otherPhoneHas(med: String) = runBlocking { otherPhone.add(med) }

    @Test
    fun `a new phone gets its meds from the empty start screen, after reading who can see them`() {
        otherPhoneHas("Iron")
        openApp()
        see("Do you have your meds on another phone? Sign in on both to get them here.")
        tap("Sign in with Google")
        see(Regex("Your meds, notes and answers are then stored in Google's Firebase, in Finland.*the app's developer can\\."))
        tap("Sign in with Google")
        see("Signed in as anna@example.com")
        see(Regex("Up to date on .* at 12:00"))
        tap("Close")
        see("Iron")
        dontSee("Sign in with Google")
        seeAlarmAt("13:00")
    }

    @Test
    fun `a med from another phone appears while the app is open`() {
        openApp()
        tap("Sign in with Google")
        tap("Sign in with Google")
        see("Signed in as anna@example.com")
        tap("Close")
        see("No meds yet")
        otherPhoneHas("Zinc")
        see("Zinc")
    }

    @Test
    fun `with meds in both the user chooses`() {
        otherPhoneHas("Iron")
        openApp(reminders = "900: Zinc")
        tap("Account and settings")
        tap("Sign in with Google")
        see("On this phone: Zinc")
        see("In your account: Iron")
        tap("Keep both")
        see("Signed in as anna@example.com")
        tap("Close")
        see("Iron")
        see("Zinc")
    }

    @Test
    fun `both main screens show who is signed in, and open the account`() {
        openApp(reminders = "900: Zinc")
        tap("Account and settings")
        tap("Sign in with Google")
        see("Signed in as anna@example.com")
        tap("Close")
        tap("Account and settings")
        see("Signed in as anna@example.com")
        tap("Close")
        tap("Meds")
        tap("Account and settings")
        see("Signed in as anna@example.com")
    }

    @Test
    fun `signing out is confirmed, and clears the phone`() {
        openApp(reminders = "900: Zinc")
        tap("Account and settings")
        tap("Sign in with Google")
        tap("Sign out")
        see("Sign out?")
        tap("Cancel")
        dontSee("Sign out?")
        see("Signed in as anna@example.com")
        tap("Sign out")
        see("Sign out?")
        tapTagged("sign-out-dialog-confirm")
        tap("Sign in with Google")
        see("Signed in as anna@example.com")
        tap("Close")
        see("Zinc")
    }
}
