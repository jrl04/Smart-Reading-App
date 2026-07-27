package com.sgbread.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/**
 * Random, non-overlapping positions (top-left corners, in px) for [count] items of
 * [itemPx] within a [boundsWidthPx] x [boundsHeightPx] area, keeping every item at
 * least [marginPx] away from each edge (so nothing lands flush in a corner).
 * Rejection-sampled against already-placed items so they never stack on top of each
 * other; falls back to whatever the last attempt found if a spot never opens up.
 */
fun scatterPositions(
    count: Int,
    boundsWidthPx: Float,
    boundsHeightPx: Float,
    itemPx: Float,
    seed: Int,
    marginPx: Float = 0f
): List<Offset> {
    val random = Random(seed)
    val minX = marginPx
    val minY = marginPx
    val maxX = (boundsWidthPx - itemPx - marginPx).coerceAtLeast(minX)
    val maxY = (boundsHeightPx - itemPx - marginPx).coerceAtLeast(minY)
    val minDistance = itemPx * 1.15f
    val positions = mutableListOf<Offset>()
    repeat(count) {
        fun randomCandidate() = Offset(
            minX + random.nextFloat() * (maxX - minX),
            minY + random.nextFloat() * (maxY - minY)
        )
        var candidate = randomCandidate()
        var attempts = 0
        while (attempts < 40 && positions.any { (it - candidate).getDistance() < minDistance }) {
            candidate = randomCandidate()
            attempts++
        }
        positions.add(candidate)
    }
    return positions
}

/**
 * Lays out [count] equally-sized items at randomized, non-overlapping positions within
 * the available area, keeping every item away from the edges/corners. [seed] controls
 * the layout (pass the round index so positions change round to round but stay stable
 * across recompositions within a single round). [itemContent] receives each item's index
 * so the caller can render whatever chip/card corresponds to that slot.
 */
@Composable
fun ScatteredChoiceArea(
    count: Int,
    itemSize: Dp,
    seed: Int,
    modifier: Modifier = Modifier,
    edgeMargin: Dp = 12.dp,
    itemContent: @Composable (index: Int) -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val itemPx = with(density) { itemSize.toPx() }
        val marginPx = with(density) { edgeMargin.toPx() }
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val positions = remember(count, seed, widthPx, heightPx, itemPx, marginPx) {
            scatterPositions(count, widthPx, heightPx, itemPx, seed, marginPx)
        }
        for (i in 0 until count) {
            val pos = positions.getOrElse(i) { Offset.Zero }
            val offsetX = with(density) { pos.x.toDp() }
            val offsetY = with(density) { pos.y.toDp() }
            Box(modifier = Modifier.offset(x = offsetX, y = offsetY)) {
                itemContent(i)
            }
        }
    }
}
