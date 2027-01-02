package com.mikonoma.remindmed.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.text.util.LocalePreferences
import com.mikonoma.remindmed.meds.Texts
import com.mikonoma.remindmed.meds.Words
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** For a date that isn't about today. */
@Composable
fun dateWithYear(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMMy"), locale))
}

/** Such as "January 2027". */
@Composable
fun monthText(month: YearMonth): String {
    val locale = LocalConfiguration.current.locales[0]
    return month.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "LLLLy"), locale))
}

/** As chosen in the phone's regional preferences, or else as is usual for its region. */
@Composable
fun firstDayOfWeek(): DayOfWeek = when (LocalePreferences.getFirstDayOfWeek(LocalConfiguration.current.locales[0])) {
    LocalePreferences.FirstDayOfWeek.TUESDAY -> DayOfWeek.TUESDAY
    LocalePreferences.FirstDayOfWeek.WEDNESDAY -> DayOfWeek.WEDNESDAY
    LocalePreferences.FirstDayOfWeek.THURSDAY -> DayOfWeek.THURSDAY
    LocalePreferences.FirstDayOfWeek.FRIDAY -> DayOfWeek.FRIDAY
    LocalePreferences.FirstDayOfWeek.SATURDAY -> DayOfWeek.SATURDAY
    LocalePreferences.FirstDayOfWeek.SUNDAY -> DayOfWeek.SUNDAY
    else -> DayOfWeek.MONDAY
}

/** Words in the phone's language and formats, as said on the day [today]. */
@Composable
fun rememberWords(today: LocalDate): Words {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    return remember(resources, locale, is24Hour, today) {
        val texts = object : Texts {
            override fun text(id: Int, vararg values: Any) = resources.getString(id, *values)

            override fun count(id: Int, count: Int) = resources.getQuantityString(id, count, count)
        }
        fun format(parts: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale)
        Words(texts, format(if (is24Hour) "Hm" else "hm"), format("EEEdMMMM"), locale, today)
    }
}
