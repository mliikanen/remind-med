package com.mikonoma.remindmed.previews

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.ui.FillColors
import com.mikonoma.remindmed.ui.HoldButtonFace
import com.mikonoma.remindmed.ui.RemindMedTheme

/** Halfway to acting. */
@ScreenshotTest
@LightAndDark
@Composable
fun HoldHalfway() = RemindMedTheme {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        val colors = MaterialTheme.colorScheme
        val button = Modifier.fillMaxWidth().heightIn(min = 64.dp)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldButtonFace(
                "Take all",
                { HALF },
                FillColors(colors.primary, colors.onPrimary),
                FillColors(colors.primaryContainer, colors.onPrimaryContainer),
                button,
            )
            HoldButtonFace(
                "Skip all",
                { HALF },
                FillColors(Color.Transparent, colors.onSurfaceVariant),
                FillColors(colors.secondary, colors.onSecondary),
                button,
                border = ButtonDefaults.outlinedButtonBorder(),
            )
        }
    }
}

private const val HALF = 0.5f
