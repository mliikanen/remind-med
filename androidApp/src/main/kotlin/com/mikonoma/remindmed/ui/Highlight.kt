package com.mikonoma.remindmed.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R

// How a value looks that was filled in from the note: a color, and an icon for those who don't see its difference. The layout around a value
// is the same without its highlight, as that goes away at the first key press, which must not take the focus from the field.

/** Screen readers say what the icon means together with the value that it is beside. */
@Composable
fun FilledInIcon(modifier: Modifier = Modifier, description: String? = stringResource(R.string.filled_in_value)) =
    Icon(painterResource(R.drawable.ic_filled_in), description, modifier.size(18.dp))

/**
 * With a highlight, everything in it has the one color that can be read on it, or the two swapped. The theme's other colors may not differ
 * from it: a highlight can be light in a dark theme.
 */
@Composable
fun ColorsOnHighlight(isHighlighted: Boolean, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (container, on) = scheme.tertiaryContainer to scheme.onTertiaryContainer
    val onHighlight = scheme.copy(
        primary = on,
        onPrimary = container,
        secondaryContainer = on,
        onSecondaryContainer = container,
        onSurface = on,
        onSurfaceVariant = on,
        outline = on,
        outlineVariant = on,
    )
    MaterialTheme(if (isHighlighted) onHighlight else scheme, content = content)
}

/** Around a part of the form. */
@Composable
fun Highlight(isHighlighted: Boolean, padding: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) = ColorsOnHighlight(isHighlighted) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (isHighlighted) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent,
        contentColor = if (isHighlighted) MaterialTheme.colorScheme.onTertiaryContainer else LocalContentColor.current,
    ) {
        Column(Modifier.padding(if (isHighlighted) padding else 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** A button that shows a value, which it lets the user change. */
@Composable
fun ValueButton(text: String, isHighlighted: Boolean, style: TextStyle = MaterialTheme.typography.labelLarge, onClick: () -> Unit) = TextButton(
    onClick,
    colors = if (isHighlighted) {
        ButtonDefaults.textButtonColors(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
    } else {
        ButtonDefaults.textButtonColors()
    },
) {
    Text(text, style = style)
    if (isHighlighted) FilledInIcon(Modifier.padding(start = 4.dp))
}

/** One of the choices in a part of the form. Only the chosen ones were filled in. */
@Composable
fun ValueChip(text: String, isChosen: Boolean, isHighlighted: Boolean, onClick: () -> Unit) = FilterChip(
    isChosen,
    onClick,
    label = { Text(text) },
    leadingIcon = if (isChosen && isHighlighted) ({ FilledInIcon() }) else null,
)

/** Of a text field. With an error it looks as without a highlight. Its label is on what is around the field, so it keeps its color. */
@Composable
fun highlightColors(isHighlighted: Boolean) = if (isHighlighted) {
    val (container, content) = MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = content,
        unfocusedTextColor = content,
        focusedContainerColor = container,
        unfocusedContainerColor = container,
        focusedTrailingIconColor = content,
        unfocusedTrailingIconColor = content,
        cursorColor = content,
        focusedBorderColor = content,
        unfocusedBorderColor = content,
    )
} else {
    OutlinedTextFieldDefaults.colors()
}

/** For the end of a text field. Its icon is silent, as screen readers wouldn't read a description in a field: [filledInState] is for them. */
fun highlightIcon(isHighlighted: Boolean): (@Composable () -> Unit)? = if (isHighlighted) ({ FilledInIcon(description = null) }) else null

@Composable
fun Modifier.filledInState(isHighlighted: Boolean): Modifier {
    val description = stringResource(R.string.filled_in_value)
    return if (isHighlighted) semantics { stateDescription = description } else this
}
