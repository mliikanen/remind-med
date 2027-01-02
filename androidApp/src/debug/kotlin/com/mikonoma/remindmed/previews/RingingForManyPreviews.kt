package com.mikonoma.remindmed.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

/** The meds scroll under the panel. */
@ScreenshotTest
@LightAndDark
@Composable
fun RingingForMany() = Ringing(ringingForMany)

@ScreenshotTest
@LightAndDark
@Composable
fun RingingForManySnoozed() = Ringing(ringingForMany.copy(phase = snoozed(20)))

/** The least room that the meds get. */
@ScreenshotTest
@Preview(widthDp = 360, heightDp = 640, fontScale = 2f)
@Composable
fun RingingOnSmallPhone() = Ringing(ringingForMany.copy(phase = snoozed(20)))

/** The first has no note, and that of the second is open. */
@ScreenshotTest
@LightAndDark
@Composable
fun RingingWithNotes() {
    val meds = ringingForMany.meds.orEmpty().take(3).mapIndexed { i, med ->
        med.copy(note = listOf("", "With food, not with milk.\nAt least 2 hours after iron.", "In the morning.")[i])
    }
    Ringing(ringingForMany.copy(doses = meds.mapTo(mutableSetOf()) { it.id }, meds = meds), openNotes = setOf(meds[1].id))
}
