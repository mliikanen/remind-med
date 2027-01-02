package com.mikonoma.remindmed.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.SNOOZE_WINDOW

/** Answers each press of a volume key: the length moves up or down, and the fill shows how long the next press still counts. */
@Composable
fun SnoozeBar(snooze: Phase.Snoozed) {
    val left = remember { Animatable(1f) }
    // Every press is a new snooze, also one that can't change the length.
    LaunchedEffect(snooze) {
        left.snapTo(1f)
        left.animateTo(0f, tween(SNOOZE_WINDOW.toMillis().toInt(), easing = LinearEasing))
    }
    SnoozeBar(snooze) { left.value }
}

@Composable
fun SnoozeBar(snooze: Phase.Snoozed, left: () -> Float) {
    // The accent keeps some colour also in Android's muted themes.
    val light = MaterialTheme.colorScheme.tertiaryContainer
    val dark = MaterialTheme.colorScheme.onTertiaryContainer
    Filling(left, ButtonDefaults.shape, empty = FillColors(light, dark), full = FillColors(dark, light)) { SnoozeText(snooze, it) }
}

@Composable
private fun SnoozeText(snooze: Phase.Snoozed, color: Color) = Box(Modifier.fillMaxWidth().heightIn(min = 64.dp), contentAlignment = Alignment.Center) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            snooze.length,
            transitionSpec = {
                val from = if (targetState > initialState) 1 else -1
                (slideInVertically { it * from } + fadeIn()) togetherWith (slideOutVertically { -it * from } + fadeOut())
            },
        ) { length ->
            val description = stringResource(R.string.snoozed_for, LocalResources.current.lengthText(length))
            Text(
                stringResource(R.string.snoozed_for, shortText(length)),
                Modifier.semantics { contentDescription = description },
                color,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Text(stringResource(R.string.rings_again_at, timeText(snooze.until)), color = color, style = MaterialTheme.typography.titleMedium)
    }
}
