package com.mikonoma.remindmed.previews

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.mikonoma.noteparser.FailureKind
import com.mikonoma.noteparser.Place
import com.mikonoma.remindmed.labels.ScannedLabel
import com.mikonoma.remindmed.meds.DaysKind
import com.mikonoma.remindmed.meds.DraftTime
import com.mikonoma.remindmed.meds.FillIn
import com.mikonoma.remindmed.meds.Highlights
import com.mikonoma.remindmed.meds.MedDraft
import com.mikonoma.remindmed.meds.MedFormState
import com.mikonoma.remindmed.meds.MedItem
import com.mikonoma.remindmed.meds.MedsState
import com.mikonoma.remindmed.meds.Proposal
import com.mikonoma.remindmed.meds.Scan
import com.mikonoma.remindmed.sync.AccountState
import com.mikonoma.remindmed.ui.MainBar
import com.mikonoma.remindmed.ui.MainScreen
import com.mikonoma.remindmed.ui.MedForm
import com.mikonoma.remindmed.ui.MedsContent
import com.mikonoma.remindmed.ui.RemindMedTheme
import java.time.DayOfWeek

private val empty = MedDraft(id = "new", times = listOf(DraftTime(morning, "", id = "morning")), start = monday)

private val filledIn = empty.copy(
    name = "Iron",
    note = "Iron 1 tablet morning and evening, Mondays and Thursdays. On its own.",
    times = listOf(DraftTime(morning, "1 tablet", id = "morning"), DraftTime(evening, "1 tablet", id = "evening", isChosenByApp = true)),
    kind = DaysKind.WEEKDAYS,
    weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
    isAlone = true,
)

private val form = MedFormState(
    draft = empty,
    original = empty,
    service = service,
    today = monday,
    proposals = mapOf("morning" to Proposal(monday.plusDays(1).atTime(morning), emptyList())),
)

private val filledInForm = form.copy(
    draft = filledIn,
    fillIn = FillIn.Done(empty.copy(note = filledIn.note), hadOwnTimes = false, Highlights()),
    highlights = Highlights().filledIn(empty.copy(note = filledIn.note), filledIn, hadOwnTimes = false),
    proposals = mapOf(
        "morning" to Proposal(monday.plusDays(3).atTime(morning), emptyList()),
        "evening" to Proposal(monday.atTime(evening), listOf("Magnesium")),
    ),
)

@ScreenshotTest
@LongLightAndDark
@Composable
fun MedFormReadOnPhone() = RemindMedTheme {
    val done = FillIn.Done(empty.copy(note = filledIn.note), hadOwnTimes = false, Highlights(), Place.Phone(onlineFailed = FailureKind.NO_CONNECTION))
    MedForm(filledInForm.copy(service = gemini, fillIn = done), isNew = true, {})
}

@ScreenshotTest
@LightAndDark
@Composable
fun Meds() = RemindMedTheme {
    val meds = listOf(
        filledIn,
        empty.copy(id = "d", name = "Vitamin D", times = listOf(DraftTime(evening, "2 drops", id = "d"))),
        empty.copy(id = "z", name = "Zinc", pausedUntil = monday.plusDays(7)),
    )
    MedsContent(
        MedsState(
            monday,
            meds.map {
                MedItem(it.toMed(), it.toSchedule(), monday.atTime(evening))
            },
            account = AccountState.SignedIn("anna@example.com"),
        ),
        {},
        { MainBar(MainScreen.MEDS, onShow = {}) },
    )
}

@ScreenshotTest
@LightAndDark
@Composable
fun MedsNeedsUpdate() = RemindMedTheme {
    val item = MedItem(filledIn.toMed(), filledIn.toSchedule(), monday.atTime(evening))
    MedsContent(MedsState(monday, listOf(item.copy(needsUpdate = true))), {}, { MainBar(MainScreen.MEDS, onShow = {}) })
}

@ScreenshotTest
@LongLightAndDark
@Composable
fun MedFormNew() = RemindMedTheme { MedForm(form, isNew = true, onIntent = {}) }

@ScreenshotTest
@LongLightAndDark
@Composable
fun MedFormFilledIn() = RemindMedTheme { MedForm(filledInForm, isNew = true, onIntent = {}) }

/** Some wallpapers give a dark theme a highlight that is light, so the theme's other colors can't be read on it. */
@ScreenshotTest
@Preview(name = "dark", heightDp = LONG, uiMode = UI_MODE_NIGHT_YES)
@Composable
fun MedFormWithLightHighlights() = RemindMedTheme {
    val colors = MaterialTheme.colorScheme.copy(tertiaryContainer = Color(0xFFFFD8E4), onTertiaryContainer = Color(0xFF31111D))
    MaterialTheme(colors) { MedForm(filledInForm, isNew = true, onIntent = {}) }
}

/** Of a made-up med. */
private fun scanned(name: String, label: ScannedLabel): MedFormState {
    val before = empty.copy(name = name, note = "1 tablet in the morning")
    val after = before.copy(name = name.ifBlank { label.med.orEmpty() }, note = label.instructions ?: before.note)
    return form.copy(draft = after, scan = Scan.Done(before, Highlights(), label))
}

@ScreenshotTest
@LongLightAndDark
@Composable
fun MedFormScanned() = RemindMedTheme {
    MedForm(scanned(name = "", ScannedLabel("2 tablets in the morning and 1 in the evening.", "Testamed 20 mg")), isNew = true, onIntent = {})
}

@ScreenshotTest
@LongLightAndDark
@Composable
fun MedFormScannedOtherMed() = RemindMedTheme { MedForm(scanned(name = "Morning pill", ScannedLabel(null, "Testamed 20 mg")), isNew = false, onIntent = {}) }

@ScreenshotTest
@LongLightAndDark
@Composable
fun MedFormScannedNothing() = RemindMedTheme { MedForm(form.copy(scan = Scan.NothingFound), isNew = true, onIntent = {}) }
