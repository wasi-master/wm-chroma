package com.wasimaster.wmchroma.ui.capture

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.semantics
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
import kotlin.math.roundToInt

/** The most pins a picture holds. More than this and the palette stops being one. */
const val MAX_PINS = 8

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
 * picture to add a pin, tap a pin to open its colour, hold one to remove it.
 */
@Composable
fun Probe(state: ProbeState, modifier: Modifier = Modifier) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    var view by remember { mutableStateOf(IntSize.Zero) }
    var dragging by remember { mutableStateOf<Int?>(null) }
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
    val pinsWord = stringResource(R.string.probe_pins, state.pins.size)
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
                    onLongPress = { v -> pinAt(v)?.let { haptics.confirm(); state.pins.removeAt(it) } },
                )
            }
            .pointerInput(state, scale, origin) {
                detectDragGestures(
                    onDragStart = { v -> dragging = pinAt(v); if (dragging != null) haptics.lift() },
                    onDragEnd = { if (dragging != null) haptics.click(); dragging = null },
                    onDragCancel = { dragging = null },
                    onDrag = { change, amount ->
                        val i = dragging ?: return@detectDragGestures
                        change.consume()
                        val now = toView(state.pins[i]) + amount
                        state.pins[i] = toImage(now)
                    },
                )
            }
            .semantics {
                contentDescription = pinsWord
                customActions = listOf(
                    CustomAccessibilityAction(addCentre) { state.add(Offset(state.width / 2f, state.height / 2f)) },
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
                val zoom = 6f
                val src = state.pins[i]
                val half = lr / zoom
                val path = Path().apply { addOval(Rect(centre, lr)) }
                clipPath(path) {
                    drawRect(Color.Black, centre - Offset(lr, lr), Size(lr * 2, lr * 2))
                    val sx = (src.x - half).roundToInt(); val sy = (src.y - half).roundToInt()
                    val sw = (half * 2).roundToInt().coerceAtLeast(1)
                    drawImage(
                        state.image,
                        IntOffset(sx.coerceIn(0, state.width - sw), sy.coerceIn(0, state.height - sw)),
                        IntSize(sw.coerceAtMost(state.width), sw.coerceAtMost(state.height)),
                        IntOffset((centre.x - lr).roundToInt(), (centre.y - lr).roundToInt()),
                        IntSize((lr * 2).roundToInt(), (lr * 2).roundToInt()),
                        filterQuality = FilterQuality.None,
                    )
                }
                drawCircle(shown.getOrElse(i) { Color.Gray }, lr, centre, style = Stroke(8.dp.toPx()))
                drawCircle(outline, lr + 4.dp.toPx(), centre, style = Stroke(1.5.dp.toPx()))
                drawCircle(outline, 3.dp.toPx(), centre, style = Stroke(1.dp.toPx()))
            }
        }
    }
}

/** The pins' colours in a row under the picture: tap one for its detail. */
@Composable
fun PinStrip(state: ProbeState, onUse: ((Colour) -> Unit)? = null) {
    val host = LocalHost.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.colours.forEachIndexed { i, c ->
            val fill = c.shown()
            val hex = Formats.Hex.write(c)
            Column(
                Modifier.clip(SquircleShape(14.dp)).background(fill)
                    .combinedClickable(onClick = { if (onUse != null) onUse(c) else host.openDetail(c) }, onLongClick = { state.pins.removeAt(i) })
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .semantics { contentDescription = hex },
                horizontalAlignment = Alignment.Start,
            ) {
                Box(Modifier.size(width = 56.dp, height = 20.dp))
                Text(hex, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = contentOn(fill))
            }
        }
        if (state.pins.isEmpty()) Text(stringResource(R.string.probe_empty), Modifier.height(56.dp).padding(vertical = 16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
