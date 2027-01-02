package com.mikonoma.remindmed.screens

import android.provider.Settings
import org.junit.Test

/** "Take all" and "Skip all" have to be held. */
class HoldToAnswerTest : ScreenTest() {
    private fun openWithTwo() = openApp(reminders = "-1: Vitamin D, Magnesium").also { see("Take all") }

    @Test
    fun `a tap answers nothing`() {
        openWithTwo()
        listOf("Take all", "Skip all").forEach {
            tap(it)
            idleFor(seconds = 2)
            see("Vitamin D")
            see("Magnesium")
        }
    }

    @Test
    fun `it has to be held for the full time, also with animations turned off`() {
        Settings.Global.putFloat(phone.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        openWithTwo()
        hold("Take all", millis = 450)
        idleFor(seconds = 2)
        see("Vitamin D")
        hold("Take all")
        see("Nothing due")
    }

    @Test
    fun `with a screen reader it is pressed as any button, and says what it does`() {
        openWithTwo()
        activate("Skip all", "mark 2 meds as skipped")
        see("Nothing due")
        see("Skipped")
    }
}
