package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import kotlin.math.roundToInt

// How a value looks that was filled in from the note: a color, and an icon for those who don't see its difference. The layout around a value
// is the same without its highlight, as that goes away at the first tap, which must not take the focus from the field.

private val ICON_SIZE = 18.dp

/** Screen readers say what the icon means together with the value that it is beside. */
@Composable
fun FilledInIcon(modifier: Modifier = Modifier, description: String? = stringResource(R.string.filled_in_value)) =
    Icon(painterResource(R.drawable.ic_filled_in), description, modifier.size(ICON_SIZE))

/** The icon with its [space] around, which closes while it fades, so that what is beside it moves without a jump. */
@Composable
private fun FadingIcon(highlight: ValueHighlight, space: PaddingValues) {
    if (highlight.level == 0f) return
    val description = if (highlight.isOn) stringResource(R.string.filled_in_value) else null
    Box(
        Modifier.alpha(highlight.level).layout { measurable, constraints ->
            val icon = measurable.measure(constraints.copy(minWidth = 0))
            layout((icon.width * highlight.level).roundToInt(), icon.height) { icon.place(0, 0) }
        },
    ) { FilledInIcon(Modifier.padding(space), description) }
}

/** At the end of a row in a [Highlight]. */
@Composable
fun RowIcon(highlight: ValueHighlight) = FadingIcon(highlight, PaddingValues(end = 12.dp))

/**
 * With a highlight, everything in it has the one color that can be read on it, or the two swapped. The theme's other colors may not differ
 * from it: a highlight can be light in a dark theme.
 */
@Composable
fun ColorsOnHighlight(level: Float, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (container, on) = scheme.tertiaryContainer to scheme.onTertiaryContainer
    val onHighlight = scheme.copy(
        primary = lerp(scheme.primary, on, level),
        onPrimary = lerp(scheme.onPrimary, container, level),
        secondaryContainer = lerp(scheme.secondaryContainer, on, level),
        onSecondaryContainer = lerp(scheme.onSecondaryContainer, container, level),
        onSurface = lerp(scheme.onSurface, on, level),
        onSurfaceVariant = lerp(scheme.onSurfaceVariant, on, level),
        outline = lerp(scheme.outline, on, level),
        outlineVariant = lerp(scheme.outlineVariant, on, level),
    )
    MaterialTheme(onHighlight, content = content)
}

/** Nothing of it is left at 0, and until then it has its own color, and not a darker one. */
@Composable
private fun containerAt(level: Float) = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = level)

/** Around a part of the form. */
@Composable
fun Highlight(level: Float, padding: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) = ColorsOnHighlight(level) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerAt(level),
        contentColor = lerp(LocalContentColor.current, MaterialTheme.colorScheme.onTertiaryContainer, level),
    ) {
        Column(Modifier.padding(padding * level), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** A button that shows a value, which it lets the user change. */
@Composable
fun ValueButton(text: String, highlight: ValueHighlight, style: TextStyle = MaterialTheme.typography.labelLarge, onClick: () -> Unit) = TextButton(
    highlight.turningTo(onClick),
    colors = ButtonDefaults.textButtonColors(
        containerAt(highlight.level),
        lerp(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onTertiaryContainer, highlight.level),
    ),
    interactionSource = highlight.interactions,
) {
    Text(text, style = style)
    FadingIcon(highlight, PaddingValues(start = 4.dp))
}

/** One of the choices in a part of the form. Only the chosen ones were filled in. */
@Composable
fun ValueChip(text: String, isChosen: Boolean, highlight: ValueHighlight, onClick: () -> Unit) = FilterChip(
    isChosen,
    highlight.turningTo(onClick),
    label = {
        if (isChosen) FadingIcon(highlight, PaddingValues(end = 8.dp))
        Text(text)
    },
    interactionSource = highlight.interactions,
)

/** Of a text field. With an error it looks as without a highlight. Its label is on what is around the field, so it keeps its color. */
@Composable
fun highlightColors(level: Float): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    val on = { color: Color -> lerp(color, scheme.onTertiaryContainer, level) }
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = on(scheme.onSurface),
        unfocusedTextColor = on(scheme.onSurface),
        focusedContainerColor = containerAt(level),
        unfocusedContainerColor = containerAt(level),
        focusedTrailingIconColor = scheme.onTertiaryContainer,
        unfocusedTrailingIconColor = scheme.onTertiaryContainer,
        cursorColor = on(scheme.primary),
        focusedBorderColor = on(scheme.primary),
        unfocusedBorderColor = on(scheme.outline),
    )
}

/** For the end of a text field. Its icon is silent, as screen readers wouldn't read a description in a field: [filledInState] is for them. */
fun highlightIcon(level: Float): (@Composable () -> Unit)? = if (level > 0f) ({ FilledInIcon(Modifier.alpha(level), description = null) }) else null

@Composable
fun Modifier.filledInState(highlight: ValueHighlight): Modifier {
    val description = stringResource(R.string.filled_in_value)
    return if (highlight.isOn) semantics { stateDescription = description } else this
}
