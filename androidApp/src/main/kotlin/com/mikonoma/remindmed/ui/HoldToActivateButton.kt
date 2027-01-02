package com.mikonoma.remindmed.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A button for what a tap by mistake must not do. It fills while a finger holds it, and acts once it is full. Let go, it empties at half
 * the speed, and holding it again goes on from there. When [subject] changes, it starts over, and the finger has to be lifted first.
 *
 * Without touch it acts at once: screen readers, switches and voice control use the click action, which [description] explains.
 */
@Composable
fun HoldToActivateButton(
    text: String,
    description: String,
    empty: FillColors,
    full: FillColors,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    subject: Any? = null,
    hold: Hold = remember(subject) { Hold() },
    onActivate: () -> Unit,
) {
    val activate by rememberUpdatedState(onActivate)
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(hold, hold.isHeld) {
        if (hold.fills()) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            activate()
        }
    }
    val interactions = remember { MutableInteractionSource() }
    HoldButtonFace(
        text,
        { hold.part },
        empty,
        full,
        modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(description) {
                    activate()
                    true
                }
            }
            .pointerInput(hold) { followHolding(hold) }
            .onKeyEvent { event -> event.isPress.also { if (it) activate() } }
            .focusable(interactionSource = interactions)
            .clip(ButtonDefaults.shape)
            // Only for the focus of a keyboard: the fill is what shows a touch.
            .indication(interactions, ripple()),
        border,
    )
}

/** What the button looks like when [part] of it is full. */
@Composable
fun HoldButtonFace(text: String, part: () -> Float, empty: FillColors, full: FillColors, modifier: Modifier = Modifier, border: BorderStroke? = null) {
    val shape = ButtonDefaults.shape
    Filling(part, shape, empty, full, modifier.then(if (border == null) Modifier else Modifier.border(border, shape))) { color ->
        Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(text, color = color, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** How full a button is, and whether a finger holds it. */
class Hold {
    var part by mutableFloatStateOf(0f)
        private set
    var isHeld by mutableStateOf(false)
        private set

    fun start() {
        isHeld = true
    }

    /** What has acted has to be held for the full time again. */
    fun end() {
        isHeld = false
        if (part >= 1f) part = 0f
    }

    /**
     * Follows the finger until this is full or empty, and returns whether it is full. It counts the time of the frames: an animation would
     * be full at once when animations are turned off in the phone's settings.
     */
    suspend fun fills(): Boolean {
        var last = withFrameNanos { it }
        while (if (isHeld) part < 1f else part > 0f) {
            withFrameNanos { now ->
                val change = (now - last) / NANOS_TO_FILL
                part = (if (isHeld) part + change else part - change / 2).coerceIn(0f, 1f)
                last = now
            }
        }
        return isHeld
    }

    private companion object {
        /** Longer than Android's own long press, which a resting hand can reach. */
        const val NANOS_TO_FILL = 600_000_000f
    }
}

/** Sliding off the button ends it, and so does scrolling. */
private suspend fun PointerInputScope.followHolding(hold: Hold) = awaitEachGesture {
    awaitFirstDown().consume()
    hold.start()
    try {
        waitForUpOrCancellation()?.consume()
    } finally {
        hold.end()
    }
}

/** A key that presses buttons, and isn't still held from the screen before. */
private val KeyEvent.isPress
    get() = type == KeyEventType.KeyDown && nativeKeyEvent.repeatCount == 0 &&
        key in setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.Spacebar)
