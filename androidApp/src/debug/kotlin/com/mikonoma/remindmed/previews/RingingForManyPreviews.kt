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
