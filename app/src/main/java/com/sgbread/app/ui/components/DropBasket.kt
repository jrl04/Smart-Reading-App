package com.sgbread.app.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/**
 * Tracks the state of a single-target drag-and-drop interaction: which item (if any) is
 * being dragged, by how much, and whether it's currently hovering the drop target. Shared
 * by every "drag a chip into the basket/blank" activity so the gesture math, hit-testing,
 * and snap-back-on-miss behavior live in one place instead of being copy-pasted per screen.
 */
class DropBasketState<K> {
    var draggingKey by mutableStateOf<K?>(null)
        internal set
    var dragOffset by mutableStateOf(Offset.Zero)
        internal set
    var isHoveringTarget by mutableStateOf(false)
        internal set

    internal val itemPositions = mutableMapOf<K, Offset>()
    internal var targetCenter: Offset? = null
    internal var targetRadius = 0f

    fun registerItemPosition(key: K, center: Offset) {
        itemPositions[key] = center
    }

    fun registerTarget(center: Offset, radius: Float) {
        targetCenter = center
        targetRadius = radius
    }

    /** The live drag offset to apply to [key]'s chip -- zero unless it's the one being dragged. */
    fun dragOffsetFor(key: K): IntOffset =
        if (draggingKey == key) IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) else IntOffset.Zero

    fun reset() {
        draggingKey = null
        dragOffset = Offset.Zero
        isHoveringTarget = false
    }
}

@Composable
fun <K> rememberDropBasketState(vararg keys: Any?): DropBasketState<K> =
    remember(*keys) { DropBasketState() }

/**
 * Adds the drag-detection gesture for a [DropBasketState]-driven basket/blank drop target.
 * [candidateKeys] filters which currently-registered item positions are pickable this round
 * (so stale positions from an earlier round can't "win" the nearest-item check). [locked]
 * disables starting a new drag (e.g. while feedback is showing). [onPickup] fires when a
 * drag starts on an item; [onDrop] fires only when released within the target's hit radius --
 * on a miss the state resets itself (visual snap-back), no caller action needed.
 */
fun <K> Modifier.dropBasketGestures(
    state: DropBasketState<K>,
    candidateKeys: Set<K>,
    hitRadiusPx: Float,
    locked: Boolean = false,
    onPickup: (K) -> Unit = {},
    onDrop: (K) -> Unit
): Modifier = this.pointerInput(candidateKeys, hitRadiusPx, locked) {
    detectDragGestures(
        onDragStart = { offset ->
            if (locked) return@detectDragGestures
            val nearest = state.itemPositions.entries
                .filter { (key, _) -> key in candidateKeys }
                .minByOrNull { (_, pos) -> (pos - offset).getDistance() }
            if (nearest != null && (nearest.value - offset).getDistance() < hitRadiusPx) {
                state.draggingKey = nearest.key
                state.dragOffset = Offset.Zero
                onPickup(nearest.key)
            }
        },
        onDrag = { _, dragAmount ->
            val key = state.draggingKey
            if (key != null) {
                state.dragOffset += dragAmount
                val start = state.itemPositions[key]
                val center = state.targetCenter
                if (start != null && center != null) {
                    state.isHoveringTarget = (start + state.dragOffset - center).getDistance() < state.targetRadius
                }
            }
        },
        onDragEnd = {
            val key = state.draggingKey
            val start = key?.let { state.itemPositions[it] }
            val center = state.targetCenter
            val hit = key != null && start != null && center != null &&
                (start + state.dragOffset - center).getDistance() < state.targetRadius
            state.isHoveringTarget = false
            if (hit) {
                onDrop(key!!)
            } else {
                state.reset()
            }
        },
        onDragCancel = { state.reset() }
    )
}

/**
 * Wraps a draggable chip/card: registers its laid-out center (in [containerCoords]'s local
 * space) as [key]'s position for hit-testing, and applies the live drag offset while it's
 * the item currently being dragged.
 */
@Composable
fun <K> DraggableItem(
    key: K,
    state: DropBasketState<K>,
    containerCoords: LayoutCoordinates?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (key == state.draggingKey) return@onGloballyPositioned
                val container = containerCoords ?: return@onGloballyPositioned
                val center = Offset(coords.size.width / 2f, coords.size.height / 2f)
                state.registerItemPosition(key, container.localPositionOf(coords, center))
            }
            .offset { state.dragOffsetFor(key) }
    ) {
        content()
    }
}

/**
 * Wraps the single drop target (basket/blank): registers its laid-out center and hit
 * radius (its half-width times [radiusMultiplier], matching the slightly-larger-than-drawn
 * hit zone used by every screen this was extracted from).
 */
@Composable
fun <K> DropTargetAnchor(
    state: DropBasketState<K>,
    containerCoords: LayoutCoordinates?,
    radiusMultiplier: Float = 1.3f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            val container = containerCoords ?: return@onGloballyPositioned
            val center = Offset(coords.size.width / 2f, coords.size.height / 2f)
            state.registerTarget(container.localPositionOf(coords, center), coords.size.width / 2f * radiusMultiplier)
        }
    ) {
        content()
    }
}
