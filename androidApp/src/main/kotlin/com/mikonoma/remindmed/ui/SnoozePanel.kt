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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import com.mikonoma.remindmed.reminder.Phase
import com.mikonoma.remindmed.reminder.SNOOZE_WINDOW

/** Answers each press of a volume key: the length moves up or down, and a bar shows how long the next press still counts. */
@Composable
fun SnoozePanel(snooze: Phase.Snoozed) = Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)) {
    val left = remember { Animatable(1f) }
    // Every press is a new snooze, also one that can't change the length.
    LaunchedEffect(snooze) {
        left.snapTo(1f)
        left.animateTo(0f, tween(SNOOZE_WINDOW.toMillis().toInt(), easing = LinearEasing))
    }
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AnimatedContent(
            snooze.length,
            transitionSpec = {
                val from = if (targetState > initialState) 1 else -1
                (slideInVertically { it * from } + fadeIn()) togetherWith (slideOutVertically { -it * from } + fadeOut())
            },
        ) { length -> Text(stringResource(R.string.snoozed_for, LocalResources.current.lengthText(length)), style = MaterialTheme.typography.displaySmall) }
        Text(stringResource(R.string.rings_again_at, timeText(snooze.until)), style = MaterialTheme.typography.titleLarge)
        LinearProgressIndicator(progress = { left.value }, Modifier.fillMaxWidth().clearAndSetSemantics {})
    }
}
