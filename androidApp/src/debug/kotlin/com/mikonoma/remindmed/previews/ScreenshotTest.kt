package com.mikonoma.remindmed.previews

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.ui.tooling.preview.Preview

/** Makes a preview a test, which fails when it no longer looks like its picture in `src/testFake/screenshots` (docs/test-strategy.md). */
@Target(AnnotationTarget.FUNCTION)
annotation class ScreenshotTest

@Preview(name = "light")
@Preview(name = "dark", uiMode = UI_MODE_NIGHT_YES)
annotation class LightAndDark

/** For a screen that scrolls: all of it. */
@Preview(name = "light", heightDp = LONG)
@Preview(name = "dark", heightDp = LONG, uiMode = UI_MODE_NIGHT_YES)
annotation class LongLightAndDark

internal const val LONG = 1800
