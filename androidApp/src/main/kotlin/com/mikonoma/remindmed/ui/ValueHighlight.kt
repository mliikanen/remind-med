package com.mikonoma.remindmed.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.mikonoma.remindmed.meds.Highlights
import com.mikonoma.remindmed.meds.Highlights.Field

private const val FADE_MS = 300

/** How a highlight goes away. */
fun <T> fading(): FiniteAnimationSpec<T> = tween(FADE_MS)

/** The highlight of one element in the form. */
class ValueHighlight(
    /** Whether the user can turn to it. */
    private val isOn: Boolean,
    val isShown: Boolean,
    /** What is left of it to draw: 1 as long as it is shown, and then less and less. Every color and size follows it. */
    val level: Float,
    /** The element's own. */
    val interactions: MutableInteractionSource,
    private val onTurnedTo: () -> Unit,
) {
    /** For what the element does when it is clicked: a screen reader's click isn't among the [interactions]. */
    fun turningTo(onClick: () -> Unit): () -> Unit = {
        if (isOn) onTurnedTo()
        onClick()
    }
}

/**
 * With [isShown], an element shows the highlight that [isOn] says its part of the form has. Of several choices, only the chosen ones do, but
 * the user can turn to any of them. Calls [onTurnedTo] when the element gets the focus or is tapped. A press that becomes a
 * scroll doesn't count.
 */
@Composable
fun rememberHighlight(isOn: Boolean, isShown: Boolean = isOn, onTurnedTo: () -> Unit): ValueHighlight {
    val interactions = remember { MutableInteractionSource() }
    val level by animateFloatAsState(if (isShown) 1f else 0f, if (isShown) snap() else fading())
    val latest by rememberUpdatedState(onTurnedTo)
    LaunchedEffect(interactions, isOn) {
        if (isOn) interactions.interactions.collect { if (it is FocusInteraction.Focus || it is PressInteraction.Release) latest() }
    }
    return ValueHighlight(isOn, isShown, level, interactions, onTurnedTo)
}

/** The highlights in the form's state, for its elements. */
class FormHighlights(private val highlights: Highlights, private val onTurnTo: (Highlights) -> Unit) {
    @Composable
    fun of(field: Field, isChosen: Boolean = true): ValueHighlight {
        val isOn = field in highlights.fields
        return rememberHighlight(isOn, isShown = isOn && isChosen) { onTurnTo(Highlights(fields = setOf(field))) }
    }

    @Composable
    fun ofClockTime(id: String) = rememberHighlight(id in highlights.clockTimes) { onTurnTo(Highlights(clockTimes = setOf(id))) }

    @Composable
    fun ofAmount(id: String) = rememberHighlight(id in highlights.amounts) { onTurnTo(Highlights(amounts = setOf(id))) }
}
