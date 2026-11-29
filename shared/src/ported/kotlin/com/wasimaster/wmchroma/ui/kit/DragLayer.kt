// Copied from ui/kit/src/main/java/com/wasimaster/wmchroma/ui/kit/DragLayer.kt by shared/tools/port_ui.py. Do not edit.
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
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Where a dragged swatch came from, so a target can tell a move from a copy. [removable] lets
 * the remove zone take it out of its palette, as it always can for the tray.
 */
data class DragOrigin(val colour: Colour, val swatchId: Long? = null, val paletteId: Long? = null, val removable: Boolean = false)

/** A place a swatch can be dropped: its bounds in the root, and what to do with what lands. */
class DropTarget(val id: String, var bounds: Rect, var accept: (DragOrigin) -> Boolean, var onDrop: (DragOrigin, Offset) -> Unit, val priority: Int = 0)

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

    /** How big the swatch was where it was picked up, in pixels, and where in it the finger took it. */
    internal var size by mutableStateOf(androidx.compose.ui.geometry.Size.Zero)
    internal var grab by mutableStateOf(Offset.Zero)
    internal val targets = mutableStateMapOf<String, DropTarget>()

    /** Where the drop target [id] sits in the root, once it has been laid out. */
    fun boundsOf(id: String): Rect? = targets[id]?.bounds

    /** Where the dragged swatch goes home to when dropped nowhere. */
    internal var home = Offset.Zero
    internal val returning = Animatable(Offset.Zero, Offset.VectorConverter)
    var settling by mutableStateOf(false)
        internal set

    internal fun start(o: DragOrigin, at: Offset, size: androidx.compose.ui.geometry.Size = androidx.compose.ui.geometry.Size.Zero, grab: Offset = Offset.Zero) {
        this.size = size
        this.grab = grab
        dragging = o
        pointer = at
        home = at
        hovering = null
    }

    internal fun move(to: Offset): Boolean {
        pointer = to
        val o = dragging ?: return false
        // A target drawn over others (a remove zone over a grid) says so with a higher priority.
        val over = targets.values.filter { it.bounds.contains(to) && it.accept(o) }.maxByOrNull { it.priority }?.id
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
 *
 * The drag is for a finger only. For a screen reader, Switch Access or a keyboard the tap and
 * the hold are plain actions, named [tapLabel] and [holdLabel]; Enter taps and Shift+Enter holds.
 * Whatever the drag does must also be reachable some other way: the hold's menu, usually.
 */
fun Modifier.dragSource(
    origin: () -> DragOrigin,
    onTap: (() -> Unit)? = null,
    onHold: (() -> Unit)? = null,
    tapLabel: String? = null,
    holdLabel: String? = null,
): Modifier = composed {
    val drag = LocalDrag.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    var topLeft by remember { mutableStateOf(Offset.Zero) }
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val make by rememberUpdatedState(origin)
    val tappable = onTap != null
    val holdable = onHold != null
    this
        .semantics {
            if (tappable || holdable) role = Role.Button
            if (tappable) onClick(tapLabel) { tap?.invoke(); true }
            if (holdable) onLongClick(holdLabel) { hold?.invoke(); true }
        }
        .onKeyEvent {
            if (it.type != KeyEventType.KeyUp || (it.key != Key.Enter && it.key != Key.NumPadEnter && it.key != Key.DirectionCenter)) return@onKeyEvent false
            val act = if (it.isShiftPressed) hold else tap
            act?.invoke()
            act != null
        }
        .then(if (tappable || holdable) Modifier.focusable() else Modifier)
        .onGloballyPositioned { topLeft = it.positionInRoot(); bounds = androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat()) }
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
                drag.start(make(), topLeft + long.position, bounds, long.position)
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
fun Modifier.dropTarget(id: String, accept: (DragOrigin) -> Boolean = { true }, priority: Int = 0, onDrop: (DragOrigin, Offset) -> Unit): Modifier = composed {
    val drag = LocalDrag.current
    val take by rememberUpdatedState(onDrop)
    val ok by rememberUpdatedState(accept)
    androidx.compose.runtime.DisposableEffect(id) {
        onDispose { drag.targets.remove(id) }
    }
    onGloballyPositioned { c ->
        val b = c.boundsInRoot()
        val t = drag.targets[id]
        if (t == null) drag.targets[id] = DropTarget(id, b, { ok(it) }, { o, at -> take(o, at) }, priority) else t.bounds = b
    }
}

/**
 * The swatch under the finger, drawn above every screen, the size it was where it was picked up
 * (up to a limit, so a big band does not cover the screen) and held where the finger took it.
 * Place it last in the root.
 */
@Composable
fun DragOverlay() {
    val drag = LocalDrag.current
    val motion = LocalMotion.current
    val density = LocalDensity.current
    val o = drag.dragging
    val lift = remember { Animatable(1f) }
    LaunchedEffect(o != null) { if (o != null) { lift.snapTo(0.92f); lift.animateTo(1.06f, motion.lively()) } }
    val colour = o?.colour ?: if (drag.settling) lastColour.value else null
    if (o != null) lastColour.value = o.colour
    colour ?: return
    val at = if (o != null) drag.pointer else drag.returning.value
    val fallback = with(density) { 56.dp.toPx() }
    val max = with(density) { 180.dp.toPx() }
    val src = drag.size.takeIf { it.width > 0f && it.height > 0f } ?: androidx.compose.ui.geometry.Size(fallback, fallback)
    // Shrunk to fit the limit, keeping its shape; the grab point shrinks with it.
    val k = minOf(1f, max / maxOf(src.width, src.height))
    val w = src.width * k
    val h = src.height * k
    val grab = if (drag.size.width > 0f) drag.grab * k else Offset(w / 2, h * 1.1f)
    val corner = with(density) { (minOf(w, h) * 0.18f).toDp().coerceIn(8.dp, 20.dp) }
    Box(
        Modifier
            .offset { IntOffset((at.x - grab.x).roundToInt(), (at.y - grab.y).roundToInt()) }
            .size(with(density) { w.toDp() }, with(density) { h.toDp() })
            .graphicsLayer {
                alpha = if (o == null) 0.85f else 1f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(grab.x / w, grab.y / h)
                val sc = if (o != null) lift.value else 1f
                scaleX = sc; scaleY = sc
            }
            .shadow(10.dp, SquircleShape(corner)),
    ) {
        Swatch(colour, Modifier.matchParentSize(), SquircleShape(corner))
    }
}

private val lastColour = mutableStateOf<Colour?>(null)
