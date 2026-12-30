package com.nil.behisebe.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nil.behisebe.ui.theme.tabular

data class DonutSlice(val color: Color, val fraction: Float)

private const val FULL_CIRCLE = 360f
private const val START_ANGLE = -90f
private const val MIN_SWEEP = 6f
private const val SLICE_GAP = 2f

/**
 * Degrees taken by each slice, including the gap after it. Slices too small to see are raised
 * to a minimum and the others shrink in proportion, so the ring still adds up.
 */
internal fun donutSweeps(fractions: List<Float>): List<Float> {
    if (fractions.isEmpty()) return emptyList()
    val minimum = minOf(MIN_SWEEP, FULL_CIRCLE / fractions.size)
    val raised = mutableSetOf<Int>()
    while (raised.size < fractions.size) {
        val available = FULL_CIRCLE - raised.size * minimum
        val total = fractions.filterIndexed { i, _ -> i !in raised }.sum()
        val tooSmall = fractions.indices.filter {
            it !in raised && fractions[it] / total * available < minimum
        }
        if (tooSmall.isEmpty()) {
            return fractions.mapIndexed { i, f ->
                if (i in raised) minimum else f / total * available
            }
        }
        raised += tooSmall
    }
    return fractions.map { FULL_CIRCLE / fractions.size }
}

/**
 * Ring chart with a label in the middle. It sweeps in again whenever [animationKey] changes.
 * [description] replaces the whole chart for screen readers.
 */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    centerLabel: String,
    description: String,
    animationKey: Any,
    modifier: Modifier = Modifier,
    size: Dp = 232.dp,
    strokeWidth: Dp = 26.dp,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val visibleSlices = slices.filter { it.fraction > 0f }
    val sweeps = remember(visibleSlices) { donutSweeps(visibleSlices.map { it.fraction }) }
    val progress = remember(animationKey) { Animatable(0f) }
    LaunchedEffect(progress) {
        progress.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = strokeWidth.toPx())
            val inset = stroke.width / 2f
            val topLeft = Offset(inset, inset)
            val arcSize = Size(this.size.width - stroke.width, this.size.height - stroke.width)

            fun ring(color: Color, startAngle: Float, sweepAngle: Float) = drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke,
            )

            ring(trackColor, START_ANGLE, FULL_CIRCLE)

            val revealed = FULL_CIRCLE * progress.value
            var sliceStart = 0f
            visibleSlices.forEachIndexed { index, slice ->
                val sweep = sweeps[index]
                // A lone slice is a full ring; a gap would make it look incomplete.
                val gap = if (visibleSlices.size == 1) 0f else minOf(SLICE_GAP, sweep / 2f)
                val drawn = minOf(sweep - gap, revealed - sliceStart)
                if (drawn > 0f) ring(slice.color, START_ANGLE + sliceStart + gap / 2f, drawn)
                sliceStart += sweep
            }
        }
        FittingText(
            text = centerLabel,
            style = MaterialTheme.typography.headlineMedium.tabular,
            modifier = Modifier.padding(horizontal = strokeWidth + 12.dp),
        )
    }
}
