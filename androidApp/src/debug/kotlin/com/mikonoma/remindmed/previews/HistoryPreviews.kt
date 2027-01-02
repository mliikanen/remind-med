package com.mikonoma.remindmed.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mikonoma.remindmed.HistoryMonth
import com.mikonoma.remindmed.history.HistoryState
import com.mikonoma.remindmed.history.entries
import com.mikonoma.remindmed.meds.DoseGroup
import com.mikonoma.remindmed.meds.DoseItem
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.meds.DoseState.MISSED
import com.mikonoma.remindmed.meds.DoseState.SKIPPED
import com.mikonoma.remindmed.meds.DoseState.TAKEN
import com.mikonoma.remindmed.meds.DoseState.UPCOMING
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.ui.HistoryContent
import com.mikonoma.remindmed.ui.MainBar
import com.mikonoma.remindmed.ui.MainScreen
import com.mikonoma.remindmed.ui.RemindMedTheme
import java.time.LocalDate
import java.time.YearMonth

private val month = YearMonth.from(monday)

private fun day(date: LocalDate, first: DoseState, second: DoseState) = listOf(
    DoseGroup(date.atTime(morning), listOf(item("Iron", date, first, AT_ONCE))),
    DoseGroup(date.atTime(evening), listOf(item("Magnesium", date, second, MINUTES_LATE))),
)

private fun item(name: String, date: LocalDate, state: DoseState, late: Long): DoseItem {
    val planned = date.atTime(if (name == "Iron") morning else evening)
    return DoseItem(DoseId(MedId(name), planned), name, "1 tablet", state, planned.plusMinutes(late).takeIf { state == TAKEN || state == SKIPPED })
}

private const val AT_ONCE = 5L

/** Enough to be answered on the next day. */
private const val MINUTES_LATE = 250L

/** The 1st is before the first med. */
private val shown = HistoryMonth(
    month,
    monday,
    first = month.minusMonths(1),
    days = (2..month.lengthOfMonth()).map(month::atDay).associateWith {
        when (it.dayOfMonth) {
            5 -> day(it, TAKEN, SKIPPED)

            6 -> day(it, MISSED, MISSED)

            8 -> day(it, MISSED, TAKEN)

            monday.dayOfMonth -> day(it, TAKEN, UPCOMING)

            // Answered by a phone where it is already that day.
            12 -> day(it, TAKEN, UPCOMING)

            in 1..monday.dayOfMonth -> day(it, TAKEN, TAKEN)

            else -> day(it, UPCOMING, UPCOMING)
        }
    },
    hasDoses = true,
)

@ScreenshotTest
@LongLightAndDark
@Composable
fun HistoryToday() = History(HistoryState(shown = shown, account = AccountState.SignedIn("anna@example.com")))

@ScreenshotTest
@LongLightAndDark
@Composable
fun HistoryPastDay() = History(HistoryState(chosen = month.atDay(5), shown = shown))

@ScreenshotTest
@Preview(name = "large text", heightDp = LONG, fontScale = 2f)
@Composable
fun HistoryLargeText() = History(HistoryState(shown = shown))

/** With days that have no doses on record. */
@ScreenshotTest
@LongLightAndDark
@Composable
fun HistoryList() = HistoryList(shown.copy(days = shown.days.filterKeys { it.dayOfMonth !in 3..4 && it.dayOfMonth != 9 }))

@ScreenshotTest
@Preview(name = "large text", heightDp = LONG, fontScale = 2f)
@Composable
fun HistoryListLargeText() = HistoryList(shown)

@ScreenshotTest
@LightAndDark
@Composable
fun HistoryWithoutDoses() = History(HistoryState(shown = shown.copy(days = emptyMap(), hasDoses = false)))

@Composable
private fun HistoryList(month: HistoryMonth) = History(HistoryState(isList = true, shown = month, entries = month.entries()))

@Composable
private fun History(state: HistoryState) = RemindMedTheme { HistoryContent(state, {}, { MainBar(MainScreen.HISTORY, onShow = {}) }) }
