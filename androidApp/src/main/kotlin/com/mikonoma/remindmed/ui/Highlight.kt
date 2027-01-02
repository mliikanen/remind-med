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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikonoma.remindmed.R
import kotlin.math.roundToInt

// How a value looks that was filled in from the note: a color, and an icon for those who don't see its difference. The layout around a value
// is the same without its highlight, as that goes away at the first tap, which must not take the focus from the field.

private const val TEXT_FROM = 0.4f
private const val TEXT_TO = 0.6f
private val ICON_SIZE = 18.dp

/** Screen readers say what the icon means together with the value that it is beside. */
@Composable
fun FilledInIcon(modifier: Modifier = Modifier, description: String? = stringResource(R.string.filled_in_value)) =
    Icon(painterResource(R.drawable.ic_filled_in), description, modifier.size(ICON_SIZE))

/** The icon with its [space] around, which shrinks while it fades, so that what is beside it moves without a jump. */
@Composable
internal fun FadingIcon(highlight: ValueHighlight, space: PaddingValues, isSilent: Boolean = false) {
    if (highlight.level == 0f) return
    val description = if (highlight.isShown && !isSilent) stringResource(R.string.filled_in_value) else null
    Box(
        Modifier.alpha(highlight.level).layout { measurable, constraints ->
            val icon = measurable.measure(constraints.copy(minWidth = 0))
            layout((icon.width * highlight.level).roundToInt(), icon.height) {
                icon.placeWithLayer(0, 0) {
                    scaleX = highlight.level
                    scaleY = highlight.level
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
            }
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
    val text = textLevel(level)
    val (container, on) = scheme.tertiaryContainer to scheme.onTertiaryContainer
    val onHighlight = scheme.copy(
        primary = lerp(scheme.primary, on, text),
        onPrimary = lerp(scheme.onPrimary, container, text),
        secondaryContainer = lerp(scheme.secondaryContainer, on, text),
        onSecondaryContainer = lerp(scheme.onSecondaryContainer, container, text),
        onSurface = lerp(scheme.onSurface, on, text),
        onSurfaceVariant = lerp(scheme.onSurfaceVariant, on, text),
        outline = lerp(scheme.outline, on, text),
        outlineVariant = lerp(scheme.outlineVariant, on, text),
    )
    MaterialTheme(onHighlight, content = content)
}

/**
 * Of the colors on the highlight. The background and what is on it may pass through the same color, so the latter changes faster, halfway:
 * it can't be read only for a moment.
 */
internal fun textLevel(level: Float) = ((level - TEXT_FROM) / (TEXT_TO - TEXT_FROM)).coerceIn(0f, 1f)

/** Nothing of it is left at 0, and until then it has its own color, and not a darker one. */
@Composable
internal fun containerAt(level: Float) = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = level)

/** Around a part of the form. */
@Composable
fun Highlight(level: Float, padding: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) = ColorsOnHighlight(level) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerAt(level),
        contentColor = lerp(LocalContentColor.current, MaterialTheme.colorScheme.onTertiaryContainer, textLevel(level)),
    ) {
        Column(Modifier.padding(padding * level), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** A button that shows a value, which it lets the user change. */
@Composable
fun ValueButton(text: String, tag: String, highlight: ValueHighlight, style: TextStyle = MaterialTheme.typography.labelLarge, onClick: () -> Unit) = TextButton(
    highlight.turningTo(onClick),
    Modifier.testTag(tag),
    colors = ButtonDefaults.textButtonColors(
        containerAt(highlight.level),
        lerp(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onTertiaryContainer, textLevel(highlight.level)),
    ),
    interactionSource = highlight.interactions,
) {
    Text(text, style = style)
    FadingIcon(highlight, PaddingValues(start = 4.dp))
}

/** One of the choices in a part of the form. Only the chosen ones were filled in. */
@Composable
fun ValueChip(text: String, tag: String, isChosen: Boolean, highlight: ValueHighlight, onClick: () -> Unit) = FilterChip(
    isChosen,
    highlight.turningTo(onClick),
    label = {
        FadingIcon(highlight, PaddingValues(end = 8.dp))
        Text(text)
    },
    modifier = Modifier.testTag(tag),
    interactionSource = highlight.interactions,
)
