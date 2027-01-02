package com.mikonoma.remindmed.ui

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.mikonoma.remindmed.TestApp
import com.mikonoma.remindmed.meds.MedsProcessor
import org.fuusio.kide.navigation.ScreenContext
import org.fuusio.kide.navigation.ScreenNavKey
import org.fuusio.kide.navigation.currentNavKey
import org.fuusio.kide.navigation.pushTo
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationTest {
    @get:Rule
    val app = TestApp()

    private inner class Key(override val serialKey: String) : ScreenNavKey<MedsProcessor> {
        override val screen: @Composable (ScreenContext<MedsProcessor>) -> Unit = { }

        override fun createProcessor() = MedsProcessor(app.reminders, app.accounts)
    }

    private val screens = NavBackStack<NavKey>()
    private val context by lazy { ScreenContext(MedsProcessor(app.reminders, app.accounts), screens, onBack = { screens.removeLastOrNull() }) }
    private val today = Key("today")
    private val meds = Key("meds")
    private val form = Key("form")

    @Test
    fun `closing a screen twice leaves the one below it`() {
        listOf(today, meds, form).forEach(screens::pushTo)
        repeat(2) { form.ifOnTop(context) { onBack() } }
        assertEquals<ScreenNavKey<*>?>(meds, screens.currentNavKey())
    }

    @Test
    fun `a screen opens another only once`() {
        screens.pushTo(today)
        repeat(2) { today.ifOnTop(context) { navigateTo(meds) } }
        assertEquals(2, screens.size)
    }
}
