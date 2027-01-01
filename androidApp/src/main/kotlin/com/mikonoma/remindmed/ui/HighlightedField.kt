package com.mikonoma.remindmed.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R

/**
 * Around a text field with [highlightColors]. Material's text fields animate to a new color by themselves, and would come after the rest of
 * the highlight, which has its own animation.
 */
@Composable
fun HighlightedField(level: Float, field: @Composable () -> Unit) {
    val usual = MaterialTheme.motionScheme
    val following = remember(usual) {
        object : MotionScheme by usual {
            override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
        }
    }
    MaterialTheme(motionScheme = if (level > 0f) following else usual, content = field)
}

/** Of a text field. With an error it looks as without a highlight. Its label is on what is around the field, so it keeps its color. */
@Composable
fun highlightColors(level: Float): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    val on = { color: Color -> lerp(color, scheme.onTertiaryContainer, textLevel(level)) }
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = on(scheme.onSurface),
        unfocusedTextColor = on(scheme.onSurface),
        focusedContainerColor = containerAt(level),
        unfocusedContainerColor = containerAt(level),
        focusedSuffixColor = scheme.onTertiaryContainer,
        unfocusedSuffixColor = scheme.onTertiaryContainer,
        cursorColor = on(scheme.primary),
        focusedBorderColor = on(scheme.primary),
        unfocusedBorderColor = on(scheme.outline),
    )
}

/**
 * For the end of a text field, as its suffix: a trailing icon would keep its full width until it is gone, and then the text would jump. It is
 * silent, as screen readers wouldn't read a description in a field: [filledInState] is for them.
 */
fun highlightIcon(highlight: ValueHighlight): (@Composable () -> Unit)? =
    if (highlight.level > 0f) ({ FadingIcon(highlight, PaddingValues(start = 8.dp), isSilent = true) }) else null

/** What screen readers know of a text field's highlight. Their click on a field that has the focus already gives no other sign of it. */
@Composable
fun Modifier.filledInState(highlight: ValueHighlight): Modifier {
    val description = stringResource(R.string.filled_in_value)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // In place of the field's own click, so it does the same too.
    val onClick = highlight.turningTo {
        focus.requestFocus()
        keyboard?.show()
    }
    val state = if (highlight.isShown) {
        Modifier.semantics {
            stateDescription = description
            onClick {
                onClick()
                true
            }
        }
    } else {
        Modifier
    }
    return this then state.focusRequester(focus)
}
