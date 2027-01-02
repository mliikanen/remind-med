package com.mikonoma.remindmed.previews

import androidx.compose.runtime.Composable
import com.mikonoma.remindmed.Problem
import com.mikonoma.remindmed.meds.DoseGroup
import com.mikonoma.remindmed.meds.DoseItem
import com.mikonoma.remindmed.meds.DoseState
import com.mikonoma.remindmed.reminder.DoseId
import com.mikonoma.remindmed.reminder.MedId
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.today.Day
import com.mikonoma.remindmed.today.TodayState
import com.mikonoma.remindmed.ui.MainBar
import com.mikonoma.remindmed.ui.MainScreen
import com.mikonoma.remindmed.ui.RemindMedTheme
import com.mikonoma.remindmed.ui.TodayContent

private val day = Day(
    monday,
    hasMeds = true,
    groups = listOf(
        DoseGroup(monday.atTime(morning), listOf(dose("Iron", DoseState.TAKEN), dose("Zinc", DoseState.SKIPPED))),
        DoseGroup(monday.atTime(evening), listOf(dose("Vitamin D", DoseState.UPCOMING), dose("Magnesium", DoseState.UPCOMING))),
    ),
    hasMore = true,
    next = monday.atTime(evening),
)

private fun dose(name: String, state: DoseState) = DoseItem(DoseId(MedId(name), monday.atTime(evening)), name, "1 tablet", state)

@ScreenshotTest
@LightAndDark
@Composable
fun TodayNothingDue() = Today(TodayState(quiet, day, account = AccountState.SignedIn("anna@example.com")))

@ScreenshotTest
@LightAndDark
@Composable
fun TodayNeedsUpdate() = Today(TodayState(quiet, day, account = AccountState.SignedIn("anna@example.com", needsUpdate = true)))

@ScreenshotTest
@LongLightAndDark
@Composable
fun TodayDueWithProblems() = Today(TodayState(ringing, day.copy(groups = day.groups.take(1)), Problem.entries))

@ScreenshotTest
@LightAndDark
@Composable
fun TodayHeldByCall() = Today(TodayState(ringing.copy(phase = Phase.Held), day.copy(groups = day.groups.take(1))))

@ScreenshotTest
@LightAndDark
@Composable
fun TodayWithoutMeds() = Today(TodayState(quiet, Day(monday, hasMeds = false, groups = emptyList(), hasMore = false, next = null)))

@Composable
private fun Today(state: TodayState) = RemindMedTheme { TodayContent(state, {}, { MainBar(MainScreen.TODAY, onShow = {}) }) }
