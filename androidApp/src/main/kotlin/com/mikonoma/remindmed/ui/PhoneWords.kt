package com.mikonoma.remindmed.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.mikonoma.remindmed.meds.Texts
import com.mikonoma.remindmed.meds.Words
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** For a date that isn't about today. */
@Composable
fun dateWithYear(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMMy"), locale))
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
