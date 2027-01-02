package com.mikonoma.remindmed.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection

/**
 * A bar of which [part] is filled, from the side where reading starts. [content] is drawn a second time in the colours of the fill, so
 * that a text stays readable where the edge crosses it. [part] is read only while drawing, so that an animation composes nothing again.
 */
@Composable
fun Filling(part: () -> Float, shape: Shape, empty: FillColors, full: FillColors, modifier: Modifier = Modifier, content: @Composable (Color) -> Unit) =
    Box(modifier.clip(shape), propagateMinConstraints = true) {
        Box(Modifier.background(empty.container), propagateMinConstraints = true) { content(empty.content) }
        Box(
            Modifier
                .clearAndSetSemantics {}
                .drawWithContent { clipToStart(part()) { this@drawWithContent.drawContent() } }
                .background(full.container),
            propagateMinConstraints = true,
        ) { content(full.content) }
    }

/** What is behind a text, and the text. */
data class FillColors(val container: Color, val content: Color)

/** Draws only this [part], from the side where reading starts. */
internal fun DrawScope.clipToStart(part: Float, draw: () -> Unit) {
    val width = size.width * part
    if (layoutDirection == LayoutDirection.Ltr) clipRect(right = width) { draw() } else clipRect(left = size.width - width) { draw() }
}
