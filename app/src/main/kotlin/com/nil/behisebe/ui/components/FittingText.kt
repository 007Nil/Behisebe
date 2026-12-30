package com.nil.behisebe.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer

private const val MIN_SCALE = 0.4f
private const val SCALE_STEP = 0.05f

/** Single-line text that shrinks to fit, so large amounts and font scales are never cut off. */
@Composable
fun FittingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        Text(
            text = text,
            style = rememberFittingStyle(text, style, constraints.maxWidth),
            color = color,
            softWrap = false,
            maxLines = 1,
        )
    }
}

/** [style], scaled down until [text] fits in [maxWidth] pixels. It must set a line height in sp. */
@Composable
fun rememberFittingStyle(text: String, style: TextStyle, maxWidth: Int): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, maxWidth, measurer, density) {
        // Stepwise, because Android scales large and small sp sizes by different factors.
        var scale = 1f
        var fitted = style
        while (
            scale > MIN_SCALE &&
            measurer.measure(text, fitted, softWrap = false, maxLines = 1).size.width > maxWidth
        ) {
            scale -= SCALE_STEP
            fitted = style.copy(
                fontSize = style.fontSize * scale,
                lineHeight = style.lineHeight * scale,
            )
        }
        fitted
    }
}
