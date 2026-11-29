// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/capture/Probe.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.capture

import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import com.wasimaster.wmchroma.compat.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import com.wasimaster.wmchroma.compat.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.wasimaster.wmchroma.compat.LocalContext
import com.wasimaster.wmchroma.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.image.CameraMaths
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/** The most pins a picture holds. More than this and the palette stops being one. */
const val MAX_PINS = 8

// The pin loupe's zoom, as view pixels to a picture pixel, and where it is kept.
private const val KEY_PIN_ZOOM = "pin_zoom"
private const val MIN_PIN_ZOOM = 2f
private const val MAX_PIN_ZOOM = 48f

/**
 * A picture and the pins on it. Pins sit in picture pixels, so they stay put when the view
 * changes size; each one's colour is the mean of a small window around it, in linear light.
 */
@Stable
class ProbeState(val bitmap: Bitmap, private val window: () -> Int) {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height).also { bitmap.getPixels(it, 0, width, 0, 0, width, height) }
    val image = bitmap.asImageBitmap()
    val pins = mutableStateListOf<Offset>()

    /** Counts up whenever pins are placed together, so they can appear together. */
    var placed by mutableIntStateOf(0)
        private set

    /** Picture pixels a side of the square each pin's colour is the mean of. */
    val sample: Int get() = window()

    fun colourAt(p: Offset): Colour {
        val x = p.x.roundToInt().coerceIn(0, width - 1)
        val y = p.y.roundToInt().coerceIn(0, height - 1)
        return CameraMaths.colour(CameraMaths.windowMean(pixels, width, height, x, y, window()))
    }

    val colours: List<Colour> get() = pins.map { colourAt(it) }

    fun place(points: List<Offset>) {
        pins.clear()
        pins.addAll(points.take(MAX_PINS))
        placed++
    }

    fun add(p: Offset): Boolean {
        if (pins.size >= MAX_PINS) return false
        pins += p
        return true
    }
}

@Composable
fun rememberProbe(bitmap: Bitmap): ProbeState {
    val p = LocalHost.current.prefs
    return remember(bitmap) { ProbeState(bitmap) { p[S.sampleSize] } }
}

/**
 * The picture with its pins. Drag a pin to move it, with a loupe above the finger; tap the
 * picture to add a pin, tap a pin to open its colour, hold one to remove it. While one finger
 * drags, a second one zooms the loupe: slide it up to look closer, down to see more.
 */
@Composable
fun Probe(state: ProbeState, modifier: Modifier = Modifier) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    var view by remember { mutableStateOf(IntSize.Zero) }
    var dragging by remember { mutableStateOf<Int?>(null) }
    // How big a picture pixel looks in the loupe, in view pixels; kept for the next picture.
    val kept = remember { com.wasimaster.wmchroma.prefs.SharedPreferences(com.wasimaster.wmchroma.Wiring.platform.settings) }
    var zoom by remember { mutableFloatStateOf(kept.getFloat(KEY_PIN_ZOOM, 6f).coerceIn(MIN_PIN_ZOOM, MAX_PIN_ZOOM)) }
    val appear = remember { Animatable(1f) }
    LaunchedEffect(state.placed) {
        if (state.placed > 0) {
            appear.snapTo(0f)
            appear.animateTo(1f, motion.lively())
            haptics.confirm()
        }
    }
    val scale = if (view.width == 0) 1f else minOf(view.width.toFloat() / state.width, view.height.toFloat() / state.height)
    val dst = Size(state.width * scale, state.height * scale)
    val origin = Offset((view.width - dst.width) / 2, (view.height - dst.height) / 2)
    fun toView(p: Offset) = origin + p * scale
    fun toImage(v: Offset) = Offset(((v.x - origin.x) / scale).coerceIn(0f, state.width - 1f), ((v.y - origin.y) / scale).coerceIn(0f, state.height - 1f))
    fun inImage(v: Offset) = Rect(origin, dst).contains(v)
    val hit = with(androidx.compose.ui.platform.LocalDensity.current) { 28.dp.toPx() }
    fun pinAt(v: Offset): Int? = state.pins.indices.minByOrNull { (toView(state.pins[it]) - v).getDistance() }?.takeIf { (toView(state.pins[it]) - v).getDistance() < hit }

    val colours = state.colours
    val shown = colours.map { it.shown() }
    val outline = Color.White
    val shadow = Color.Black.copy(alpha = 0.45f)
    val full = stringResource(R.string.probe_full)
    val addCentre = stringResource(R.string.probe_add_centre)
    val pinsWord = pluralStringResource(R.plurals.probe_pins_said, state.pins.size, state.pins.size)
    val res = LocalContext.current.resources
    val openLabel = stringResource(R.string.open_details)
    val moveLeft = stringResource(R.string.probe_pin_left)
    val moveRight = stringResource(R.string.probe_pin_right)
    val moveUp = stringResource(R.string.probe_pin_up)
    val moveDown = stringResource(R.string.probe_pin_down)
    val removeLabel = stringResource(R.string.probe_pin_remove)
    fun remove(i: Int) {
        if (i !in state.pins.indices) return
        state.pins.removeAt(i)
        host.say(res.getQuantityString(R.plurals.probe_removed_n, state.pins.size, state.pins.size))
    }
    // A step for an action or an arrow key: a fiftieth of the picture's width.
    fun move(i: Int, dx: Float, dy: Float): Boolean {
        if (i !in state.pins.indices) return false
        val step = state.width / 50f
        val at = state.pins[i]
        state.pins[i] = Offset((at.x + dx * step).coerceIn(0f, state.width - 1f), (at.y + dy * step).coerceIn(0f, state.height - 1f))
        return true
    }
    Box(
        modifier
            .onSizeChanged { view = it }
            .pointerInput(state, scale, origin) {
                detectTapGestures(
                    onTap = { v ->
                        val i = pinAt(v)
                        if (i != null) { haptics.click(); host.openDetail(state.colourAt(state.pins[i])) }
                        else if (inImage(v)) { if (state.add(toImage(v))) haptics.click() else { haptics.reject(); host.say(full) } }
                    },
                    onLongPress = { v -> pinAt(v)?.let { haptics.confirm(); remove(it) } },
                )
            }
            .pointerInput(state, scale, origin) {
                // Sliding the second finger this far doubles the zoom, or halves it.
                val doubling = 64.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Past the slop it is a drag, taken here so it is not also a tap or a hold.
                    val first = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                    val i = pinAt(down.position) ?: return@awaitEachGesture
                    dragging = i
                    haptics.lift()
                    val was = zoom
                    fun moveBy(d: Offset) { if (i in state.pins.indices) state.pins[i] = toImage(toView(state.pins[i]) + d) }
                    moveBy(first.position - down.position)
                    var zoomer: PointerId? = null
                    try {
                        while (true) {
                            val e = awaitPointerEvent()
                            val drag = e.changes.firstOrNull { it.id == first.id }
                            if (drag == null || !drag.pressed) break
                            if (drag.positionChanged()) { moveBy(drag.positionChange()); drag.consume() }
                            val other = e.changes.firstOrNull { it.id != first.id && it.pressed }
                            if (other != null && other.id == zoomer) {
                                val before = zoom
                                zoom = (zoom * 2f.pow(-other.positionChange().y / doubling)).coerceIn(MIN_PIN_ZOOM, MAX_PIN_ZOOM)
                                // A tick at every half doubling, so the zoom can be felt.
                                if (floor(log2(before) * 2) != floor(log2(zoom) * 2)) haptics.tick()
                            }
                            other?.consume()
                            zoomer = other?.id
                        }
                        haptics.click()
                    } finally {
                        dragging = null
                        if (zoom != was) kept.edit().apply { putFloat(KEY_PIN_ZOOM, zoom) }.apply()
                    }
                }
            }
            .semantics {
                contentDescription = pinsWord
                customActions = listOf(
                    CustomAccessibilityAction(addCentre) {
                        val added = state.add(Offset(state.width / 2f, state.height / 2f))
                        host.say(if (added) res.getQuantityString(R.plurals.probe_added_n, state.pins.size, state.pins.size) else full)
                        added
                    },
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawImage(state.image, IntOffset.Zero, IntSize(state.width, state.height), IntOffset(origin.x.roundToInt(), origin.y.roundToInt()), IntSize(dst.width.roundToInt(), dst.height.roundToInt()), filterQuality = FilterQuality.Medium)
            val r = 14.dp.toPx() * appear.value
            for (i in state.pins.indices) {
                val c = toView(state.pins[i])
                val big = if (dragging == i) 1.25f else 1f
                drawCircle(shadow, r * big + 4.dp.toPx(), c + Offset(0f, 1.dp.toPx()))
                drawCircle(outline, r * big + 3.dp.toPx(), c)
                drawCircle(shown.getOrElse(i) { Color.Gray }, r * big, c)
            }
            dragging?.let { i ->
                if (i !in state.pins.indices) return@let
                val at = toView(state.pins[i])
                val lr = 56.dp.toPx()
                val centre = Offset(at.x, (at.y - lr - 40.dp.toPx()).let { if (it < lr) at.y + lr + 40.dp.toPx() else it })
                // An odd number of picture pixels across, centred on the one the pin reads, so it
                // stays in the middle; past the picture's edge the loupe is black.
                val px = state.pins[i].x.roundToInt(); val py = state.pins[i].y.roundToInt()
                val k = (lr / zoom).toInt()
                val cell = lr * 2 / (2 * k + 1)
                val path = Path().apply { addOval(Rect(centre, lr)) }
                clipPath(path) {
                    drawRect(Color.Black, centre - Offset(lr, lr), Size(lr * 2, lr * 2))
                    val x0 = maxOf(px - k, 0); val y0 = maxOf(py - k, 0)
                    val x1 = minOf(px + k + 1, state.width); val y1 = minOf(py + k + 1, state.height)
                    if (x1 > x0 && y1 > y0) drawImage(
                        state.image,
                        IntOffset(x0, y0),
                        IntSize(x1 - x0, y1 - y0),
                        IntOffset((centre.x - lr + (x0 - px + k) * cell).roundToInt(), (centre.y - lr + (y0 - py + k) * cell).roundToInt()),
                        IntSize(((x1 - x0) * cell).roundToInt(), ((y1 - y0) * cell).roundToInt()),
                        filterQuality = FilterQuality.None,
                    )
                }
                drawCircle(shown.getOrElse(i) { Color.Gray }, lr, centre, style = Stroke(8.dp.toPx()))
                drawCircle(outline, lr + 4.dp.toPx(), centre, style = Stroke(1.5.dp.toPx()))
                // Close enough to tell, the square of pixels the colour is the mean of; else a ring at the middle.
                val side = state.sample * cell
                if (side >= 6.dp.toPx()) {
                    val tl = centre - Offset(side / 2, side / 2)
                    drawRect(shadow, tl, Size(side, side), style = Stroke(3.dp.toPx()))
                    drawRect(outline, tl, Size(side, side), style = Stroke(1.dp.toPx()))
                } else drawCircle(outline, 3.dp.toPx(), centre, style = Stroke(1.dp.toPx()))
            }
        }
        // Each pin as a target of its own for a screen reader, Switch Access or a keyboard: a
        // click opens its colour, actions move it a step or take it out, the arrow keys move it.
        val half = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.toPx() }
        for (i in state.pins.indices) {
            val c = colours.getOrNull(i)
            if (c != null) {
                val said = stringResource(R.string.probe_pin_n, i + 1, spoken(host.prefs, c, nameOf(c)))
                val at = toView(state.pins[i])
                Box(
                    Modifier
                        .offset { IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt()) }
                        .size(48.dp)
                        .onKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                            when (e.key) {
                                Key.DirectionLeft -> move(i, -1f, 0f)
                                Key.DirectionRight -> move(i, 1f, 0f)
                                Key.DirectionUp -> move(i, 0f, -1f)
                                Key.DirectionDown -> move(i, 0f, 1f)
                                Key.Enter, Key.NumPadEnter -> { host.openDetail(c); true }
                                Key.Delete, Key.Backspace -> { remove(i); true }
                                else -> false
                            }
                        }
                        .focusable()
                        .semantics {
                            contentDescription = said
                            role = Role.Button
                            onClick(openLabel) { host.openDetail(c); true }
                            customActions = listOf(
                                CustomAccessibilityAction(moveLeft) { move(i, -1f, 0f) },
                                CustomAccessibilityAction(moveRight) { move(i, 1f, 0f) },
                                CustomAccessibilityAction(moveUp) { move(i, 0f, -1f) },
                                CustomAccessibilityAction(moveDown) { move(i, 0f, 1f) },
                                CustomAccessibilityAction(removeLabel) { remove(i); true },
                            )
                        },
                )
            }
        }
    }
}

/** The pins' colours in a row under the picture: tap one for its detail. */
@Composable
fun PinStrip(state: ProbeState, onUse: ((Colour) -> Unit)? = null) {
    val host = LocalHost.current
    val res = LocalContext.current.resources
    val clickLabel = stringResource(if (onUse != null) R.string.use_colour else R.string.open_details)
    val removeLabel = stringResource(R.string.probe_pin_remove)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.colours.forEachIndexed { i, c ->
            val fill = c.shown()
            val hex = Formats.Hex.write(c)
            val said = stringResource(R.string.probe_pin_n, i + 1, spoken(host.prefs, c, nameOf(c)))
            val spot = rememberFlightSpot()
            Column(
                Modifier.flightSwatch(spot, 14.dp).flightPress(spot, c).clip(SquircleShape(14.dp)).background(fill)
                    .combinedClickable(
                        onClickLabel = clickLabel, onLongClickLabel = removeLabel,
                        onClick = { if (onUse != null) onUse(c) else host.openDetail(c) },
                        onLongClick = {
                            if (i in state.pins.indices) {
                                state.pins.removeAt(i)
                                host.say(res.getQuantityString(R.plurals.probe_removed_n, state.pins.size, state.pins.size))
                            }
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clearAndSetSemantics { contentDescription = said },
                horizontalAlignment = Alignment.Start,
            ) {
                Box(Modifier.size(width = 56.dp, height = 20.dp))
                Text(hex, Modifier.flightLabel(spot, hex, contentOn(fill)), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = contentOn(fill))
            }
        }
        if (state.pins.isEmpty()) Text(stringResource(R.string.probe_empty), Modifier.height(56.dp).padding(vertical = 16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
