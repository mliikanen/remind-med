package com.mikonoma.remindmed.ui

import android.text.format.DateFormat
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.mikonoma.remindmed.MedEditor
import com.mikonoma.remindmed.Problem
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.ReminderView
import com.mikonoma.remindmed.meds.Overview
import com.mikonoma.remindmed.meds.Texts
import com.mikonoma.remindmed.meds.Words
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Serializable
private data object Today : NavKey

@Serializable
private data object Meds : NavKey

/** The form of the med with the ID [med], or of a new one. */
@Serializable
private data class MedForm(val med: String?) : NavKey

@Composable
fun AppNavigation(
    reminder: ReminderView,
    overview: Overview?,
    problems: List<Problem>,
    onFix: (Problem) -> Unit,
    onAnswer: OnAnswer,
    onSnooze: () -> Unit,
    onEdit: (MedEditor.() -> Unit) -> Unit,
) {
    val screens = rememberNavBackStack(Today)
    NavDisplay(
        backStack = screens,
        entryProvider = entryProvider {
            entry<Today> {
                TodayScreen(reminder, overview, problems, onFix, onAnswer, onSnooze, onAddMed = { screens.add(MedForm(null)) }) { MainBar(screens) }
            }
            entry<Meds> { MedsScreen(overview, onOpen = { screens.add(MedForm(it?.value)) }, onEdit) { MainBar(screens) } }
            entry<MedForm> { form -> MedFormScreen(form.med, overview, onEdit, onClose = { screens.remove(form) }) }
        },
    )
}

/** Today is always the first screen, so that going back from Meds leads there. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MainBar(screens: NavBackStack<NavKey>) = ShortNavigationBar {
    val isToday = screens.last() == Today
    ShortNavigationBarItem(
        selected = isToday,
        onClick = { screens.remove(Meds) },
        icon = { Icon(painterResource(R.drawable.ic_today), contentDescription = null) },
        label = { Text(stringResource(R.string.today)) },
    )
    ShortNavigationBarItem(
        selected = !isToday,
        onClick = { if (isToday) screens.add(Meds) },
        icon = { Icon(painterResource(R.drawable.ic_pill), contentDescription = null) },
        label = { Text(stringResource(R.string.meds)) },
    )
}

/** Words in the phone's language and formats. */
@Composable
fun rememberWords(): Words {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val today = LocalDate.now()
    return remember(resources, locale, is24Hour, today) {
        val texts = object : Texts {
            override fun text(id: Int, vararg values: Any) = resources.getString(id, *values)

            override fun count(id: Int, count: Int) = resources.getQuantityString(id, count, count)
        }
        fun format(parts: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale)
        Words(texts, format(if (is24Hour) "Hm" else "hm"), format("EEEdMMMM"), locale, today)
    }
}
