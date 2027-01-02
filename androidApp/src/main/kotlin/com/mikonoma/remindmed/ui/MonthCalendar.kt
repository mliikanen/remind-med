package com.mikonoma.remindmed.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikonoma.remindmed.HistoryMonth
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.history.Taken
import com.mikonoma.remindmed.history.taken
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private const val WEEK = 7
private val CORNERS = RoundedCornerShape(12.dp)

/** A month with a circle around each day that has doses, filled as far as they are taken. */
@Composable
fun MonthCalendar(shown: HistoryMonth, chosen: LocalDate, firstDayOfWeek: DayOfWeek, onChoose: (LocalDate) -> Unit) {
    val first = shown.month.atDay(1)
    val before = Math.floorMod(first.dayOfWeek.value - firstDayOfWeek.value, WEEK)
    val days = List(before) { null } + (1..shown.month.lengthOfMonth()).map(shown.month::atDay)
    val words = rememberWords(shown.today)
    Column {
        Row(Modifier.clearAndSetSemantics {}) {
            repeat(WEEK) {
                Text(
                    words.weekday(firstDayOfWeek + it.toLong()),
                    Modifier.weight(1f).padding(bottom = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        days.chunked(WEEK).forEach { week ->
            Row {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        Day(day, shown.days[day]?.taken(), shown.today, isChosen = day == chosen, Modifier.weight(1f)) { onChoose(day) }
                    }
                }
                repeat(WEEK - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Of a day's circle, by its date alone: a coming day may already have answers, from a phone in another time zone. */
private class DayColors(val circle: Color, val onCircle: Color, val withoutDoses: Color)

@Composable
private fun dayColors(day: LocalDate, today: LocalDate) = MaterialTheme.colorScheme.run {
    when {
        day < today -> DayColors(primary, onPrimary, onSurface)

        // The accent, as in the bar of a snooze: it stands out also in Android's muted themes.
        day == today -> DayColors(onTertiaryContainer, tertiaryContainer, onTertiaryContainer)

        else -> DayColors(outlineVariant, onSurfaceVariant, outline)
    }
}

/** [taken] is null on a day without doses. */
@Composable
private fun Day(day: LocalDate, taken: Taken?, today: LocalDate, isChosen: Boolean, modifier: Modifier, onChoose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isToday = day == today
    val description = listOfNotNull(
        dateWithYear(day),
        if (isToday) stringResource(R.string.today) else null,
        taken?.run { pluralStringResource(R.plurals.taken_of, all, count, all) } ?: stringResource(R.string.no_doses),
    ).joinToString()
    Box(
        modifier.testTag("day").heightIn(min = 48.dp).clip(CORNERS)
            .background(if (isToday) colors.tertiaryContainer else Color.Transparent)
            .then(if (isChosen) Modifier.border(2.dp, if (isToday) colors.onTertiaryContainer else colors.primary, CORNERS) else Modifier)
            .selectable(isChosen, onClick = onChoose).semantics { contentDescription = description }.padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Circle(day, taken, dayColors(day, today), isFaint = day > today)
    }
}

/** The number of the day has another colour where the circle is filled. A faint circle has a number that can still be read. */
@Composable
private fun Circle(day: LocalDate, taken: Taken?, colors: DayColors, isFaint: Boolean) {
    // It grows with the text, as far as seven of them fit beside each other.
    val size = with(LocalDensity.current) { 38.sp.toDp() }.coerceIn(38.dp, 44.dp)
    Box(Modifier.size(size).clip(CircleShape).clearAndSetSemantics {}) {
        val ring = if (taken == null) Modifier else Modifier.border(if (isFaint) 1.dp else 2.dp, colors.circle, CircleShape)
        Number(day, if (taken == null || isFaint) colors.withoutDoses else colors.circle, ring)
        val part = taken?.part ?: 0f
        if (part >
            0
        ) {
            Number(day, colors.onCircle, Modifier.drawWithContent { clipToStart(part) { this@drawWithContent.drawContent() } }.background(colors.circle))
        }
    }
}

@Composable
private fun Number(day: LocalDate, color: Color, modifier: Modifier) = Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text("%d".format(LocalConfiguration.current.locales[0], day.dayOfMonth), color = color, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
}

/** Which month is shown, and the way to those beside it, if there are any. */
@Composable
fun MonthSwitcher(shown: HistoryMonth, onEarlier: () -> Unit, onLater: () -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onEarlier, Modifier.testTag("month-earlier"), enabled = shown.month > shown.first) {
            Icon(painterResource(R.drawable.ic_earlier), stringResource(R.string.month_before))
        }
        Text(
            monthText(shown.month),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        IconButton(onLater, Modifier.testTag("month-later"), enabled = shown.month < YearMonth.from(shown.today)) {
            Icon(painterResource(R.drawable.ic_later), stringResource(R.string.month_after))
        }
    }
