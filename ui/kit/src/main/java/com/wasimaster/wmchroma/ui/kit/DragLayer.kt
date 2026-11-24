package com.wasimaster.wmchroma.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Where a dragged swatch came from, so a target can tell a move from a copy. */
data class DragOrigin(val colour: Colour, val swatchId: Long? = null, val paletteId: Long? = null)

/** A place a swatch can be dropped: its bounds in the root, and what to do with what lands. */
class DropTarget(val id: String, var bounds: Rect, var accept: (DragOrigin) -> Boolean, var onDrop: (DragOrigin, Offset) -> Unit)

/**
 * One drag at a time, across every screen: the swatch under the finger, where it is, and the
 * targets that have said where they are. Drawn by [DragOverlay] above everything, so a swatch
 * can travel from the tray into any tool.
 */
@Stable
class DragState {
    var dragging by mutableStateOf<DragOrigin?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        internal set
    var hovering by mutableStateOf<String?>(null)
        private set
    internal val targets = mutableStateMapOf<String, DropTarget>()

    /** Where the drop target [id] sits in the root, once it has been laid out. */
    fun boundsOf(id: String): Rect? = targets[id]?.bounds

    /** Where the dragged swatch goes home to when dropped nowhere. */
    internal var home = Offset.Zero
    internal val returning = Animatable(Offset.Zero, Offset.VectorConverter)
    var settling by mutableStateOf(false)
        internal set

    internal fun start(o: DragOrigin, at: Offset) {
        dragging = o
        pointer = at
        home = at
        hovering = null
    }

    internal fun move(to: Offset): Boolean {
        pointer = to
        val o = dragging ?: return false
        val over = targets.values.firstOrNull { it.bounds.contains(to) && it.accept(o) }?.id
        val changed = over != hovering
        hovering = over
        return changed && over != null
    }

    /** Drops on whatever is under the finger; false when that is nothing. */
    internal fun drop(): Boolean {
        val o = dragging ?: return false
        val t = hovering?.let { targets[it] }
        dragging = null
        hovering = null
        if (t == null) return false
        t.onDrop(o, pointer - t.bounds.topLeft)
        return true
    }

    internal fun cancel() {
        dragging = null
        hovering = null
    }
}

val LocalDrag = staticCompositionLocalOf { DragState() }

/**
 * Makes this a swatch that can be picked up: press and hold, then move. A hold that does not
 * move becomes [onHold] instead, and a tap is [onTap].
 */
fun Modifier.dragSource(origin: () -> DragOrigin, onTap: (() -> Unit)? = null, onHold: (() -> Unit)? = null): Modifier = composed {
    val drag = LocalDrag.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    var topLeft by remember { mutableStateOf(Offset.Zero) }
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val make by rememberUpdatedState(origin)
    this
        .onGloballyPositioned { topLeft = it.positionInRoot() }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val long = awaitLongPressOrCancellation(down.id)
                if (long == null) {
                    // Released before the hold: a tap, unless the finger slid off to scroll.
                    if (currentEvent.changes.any { it.id == down.id && !it.pressed && !it.isConsumed }) tap?.invoke()
                    return@awaitEachGesture
                }
                haptics.lift()
                drag.start(make(), topLeft + long.position)
                var moved = false
                while (true) {
                    val ev = awaitPointerEvent()
                    val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!p.pressed) break
                    if (p.positionChange() != Offset.Zero) {
                        if ((p.position - long.position).getDistance() > 12.dp.toPx()) moved = true
                        p.consume()
                        if (drag.move(topLeft + p.position)) haptics.tick()
                    }
                }
                if (!moved) {
                    drag.cancel()
                    hold?.invoke()
                } else if (drag.drop()) {
                    haptics.click()
                } else {
                    // Dropped nowhere: the swatch glides back to where it was picked up.
                    scope.launch {
                        drag.settling = true
                        drag.returning.snapTo(drag.pointer)
                        drag.returning.animateTo(drag.home, motion.glide())
                        drag.settling = false
                    }
                }
            }
        }
}

/** Makes this a place swatches can be dropped. [accept] can turn some away (the palette they came from, say). */
fun Modifier.dropTarget(id: String, accept: (DragOrigin) -> Boolean = { true }, onDrop: (DragOrigin, Offset) -> Unit): Modifier = composed {
    val drag = LocalDrag.current
    val take by rememberUpdatedState(onDrop)
    val ok by rememberUpdatedState(accept)
    androidx.compose.runtime.DisposableEffect(id) {
        onDispose { drag.targets.remove(id) }
    }
    onGloballyPositioned { c ->
        val b = c.boundsInRoot()
        val t = drag.targets[id]
        if (t == null) drag.targets[id] = DropTarget(id, b, { ok(it) }, { o, at -> take(o, at) }) else t.bounds = b
    }
}

/** The swatch under the finger, drawn above every screen. Place it last in the root. */
@Composable
fun DragOverlay() {
    val drag = LocalDrag.current
    val motion = LocalMotion.current
    val o = drag.dragging
    val lift = remember { Animatable(1f) }
    LaunchedEffect(o != null) { if (o != null) { lift.snapTo(0.8f); lift.animateTo(1.12f, motion.lively()) } }
    val size = 56.dp
    val half = with(LocalDensity.current) { (size / 2).toPx() }
    val colour = o?.colour ?: if (drag.settling) lastColour.value else null
    if (o != null) lastColour.value = o.colour
    colour ?: return
    val at = if (o != null) drag.pointer else drag.returning.value
    Box(
        Modifier
            .offset { IntOffset((at.x - half).roundToInt(), (at.y - half * 2.2f).roundToInt()) }
            .size(size)
            .graphicsLayer { alpha = if (o == null) 0.85f else 1f }
            .scale(if (o != null) lift.value else 1f)
            .shadow(8.dp, SquircleShape(16.dp)),
    ) {
        Swatch(colour, Modifier.size(size), SquircleShape(16.dp))
    }
}

private val lastColour = mutableStateOf<Colour?>(null)
