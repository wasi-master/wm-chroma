package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.PlaneRenderer
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Words for the plane's accessibility actions, from the app's resources. */
data class PlaneWords(
    val name: String, val lighter: String, val darker: String, val moreVivid: String, val lessVivid: String, val wholePlane: String,
    /** "Zoom in", the action that stands in for a pinch; none when blank. */
    val zoomIn: String = "",
    /** How far in, with one %.1f for the factor ("Zoomed in %.1f times"); the chip's own text when blank. */
    val zoomed: String = "",
    /** Said in a chip on the plane while the colour lies past its sides; none when blank. */
    val outside: String = "",
)

/**
 * The part of the plane in view after a pinch: its top-left corner on the plane, and how far in.
 * At [zoom] 1 it is the whole plane.
 */
private data class Window(val u0: Float = 0f, val v0: Float = 0f, val zoom: Float = 1f) {
    fun u(x: Float, w: Float) = u0 + x / w / zoom
    fun v(y: Float, h: Float) = v0 + y / h / zoom
    fun x(u: Double, w: Float) = ((u - u0) * zoom * w).toFloat()
    fun y(v: Double, h: Float) = ((v - v0) * zoom * h).toFloat()

    /** Zoomed by [by] and moved by [pan], the point of the plane under [centroid] staying under the fingers. */
    fun pinched(centroid: Offset, pan: Offset, by: Float, w: Float, h: Float): Window {
        val z = (zoom * by).coerceIn(1f, MAX_ZOOM)
        val nu = u(centroid.x, w) - (centroid.x + pan.x) / w / z
        val nv = v(centroid.y, h) - (centroid.y + pan.y) / h / z
        return Window(nu.coerceIn(0f, 1f - 1f / z), nv.coerceIn(0f, 1f - 1f / z), z)
    }
}

private const val MAX_ZOOM = 8f

private data class PlaneKey(val plane: Plane, val hue: Double, val gamut: Gamut, val w: Int, val h: Int, val deep: Boolean, val window: Window)

/** Rows in the edges drawn as paths: enough that the curve stays smooth on a large screen. */
private const val EDGE_ROWS = 161

/**
 * A picture of the plane and all that is drawn with it: the part of the plane it shows, the
 * chroma span it was made at, and its edges as u for each of [EDGE_ROWS] rows of that part.
 * [edge] is where the picture ends (the screen's gamut); [srgb] is sRGB's edge. Both are null on a
 * plane without an edge. They are made together, so the edge never runs ahead of the colours.
 */
private class PlaneImage(
    val bitmap: androidx.compose.ui.graphics.ImageBitmap,
    val window: Window,
    val plane: Plane,
    val hue: Double,
    val span: Double,
    val edge: DoubleArray?,
    val srgb: DoubleArray?,
)

/** Renders [k], at 1/[coarse] of its size for a first quick look; null when there is nothing to draw. */
private fun renderPlane(k: PlaneKey, coarse: Int = 1): PlaneImage? {
    if (k.w <= 0 || k.h <= 0) return null
    val w = (k.w / coarse).coerceAtLeast(12); val h = (k.h / coarse).coerceAtLeast(12)
    val span = PlaneRenderer.span(k.plane, k.hue, k.gamut)
    val u0 = k.window.u0.toDouble(); val v0 = k.window.v0.toDouble(); val part = 1.0 / k.window.zoom
    val bitmap = if (k.deep) {
        FloatArray(w * h * 4).also { PlaneRenderer.renderLinear(k.plane, k.hue, w, h, k.gamut, it, span, u0, v0, part, bleed = true) }.let { linearToBitmap(it, w, h) }
    } else {
        ByteArray(w * h * 4).also { PlaneRenderer.render(k.plane, k.hue, w, h, k.gamut, it, span, u0, v0, part, bleed = true) }.let { rgbaToBitmap(it, w, h, k.gamut) }
    }
    val srgb = if (k.plane.hasEdge) PlaneRenderer.fence(k.hue, Gamut.SRGB, EDGE_ROWS, k.plane, span, v0, part) else null
    val edge = when {
        srgb == null -> null
        k.gamut == Gamut.SRGB || k.plane == Plane.HCT -> srgb
        else -> PlaneRenderer.fence(k.hue, k.gamut, EDGE_ROWS, k.plane, span, v0, part)
    }
    return PlaneImage(bitmap, k.window, k.plane, k.hue, span, edge, srgb)
}

/**
 * The 2-D picker. The picture is rendered on a background thread at a fraction of the view's
 * pixels and scaled with bilinear filtering (a plane is smooth, so nothing is lost); the gamut
 * edges are vector paths drawn over it, so they stay sharp.
 *
 * On the chroma planes the thumb cannot leave what the screen can show: it slides along the
 * edge, with a low tick as it meets it. Where the screen is Display P3, the sRGB edge is a
 * dashed line inside, and crossing it ticks too.
 *
 * Two fingers zoom in, up to eight times, for small steps in a tight spot; a chip in the corner
 * shows how far and goes back to the whole plane.
 *
 * Without a finger: TalkBack's actions step lighter, darker, more and less vivid, and zoom in
 * round the thumb; with focus, the arrow keys do the same steps, smaller, larger with Shift.
 */
@Composable
fun PlaneView(
    plane: Plane,
    hue: Double,
    colour: Colour,
    words: PlaneWords,
    describe: (Colour) -> String,
    modifier: Modifier = Modifier,
    showFence: Boolean = true,
    useP3: Boolean = true,
    onChange: (Colour) -> Unit,
    onCommit: (Colour) -> Unit,
) {
    val display = LocalGamut.current
    val renderGamut = if (useP3 && display == Gamut.DISPLAY_P3) Gamut.DISPLAY_P3 else Gamut.SRGB
    val cc = LocalChromaColors.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    var viewPx by remember { mutableStateOf(IntSize.Zero) }
    val rw = (viewPx.width / 3).coerceIn(48, 240)
    val rh = (viewPx.height / 3).coerceIn(48, 240)
    val fill = colour.shown()
    val deep = LocalDeepColour.current
    var window by remember(plane) { mutableStateOf(Window()) }
    val currentWindow by rememberUpdatedState(window)

    // The picture, its edges and its span come from one render, off the main thread, so they
    // change together. Until a new plane's picture is ready the old one stays, whole; then the
    // two cross-fade, the edge morphs and the thumb travels to where the colour sits on the new one.
    val key = PlaneKey(plane, hue, renderGamut, rw, rh, deep, window)
    val keyState = remember { mutableStateOf(key) }
    keyState.value = key
    var shown by remember { mutableStateOf<PlaneImage?>(null) }
    var previous by remember { mutableStateOf<PlaneImage?>(null) }
    val swap = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        snapshotFlow { keyState.value }.conflate().collect { k ->
            val before = shown
            fun arrive(im: PlaneImage) {
                val was = shown
                if (was != null && was.plane != im.plane) {
                    previous = was
                    launch { swap.snapTo(0f); swap.animateTo(1f, motion.glide()) }
                }
                shown = im
            }
            // A new plane or hue shows first from a coarse picture, a ninth of the work, so the
            // picture keeps up with a slider; the sharp one follows once the key holds still. The
            // edges are paths either way, so only the inside of the picture is ever soft.
            if (before == null || before.plane != k.plane || before.hue != k.hue) {
                withContext(Dispatchers.Default) { runCatching { renderPlane(k, coarse = 3) }.getOrNull() }?.let(::arrive)
                if (keyState.value != k) return@collect
            }
            withContext(Dispatchers.Default) { runCatching { renderPlane(k) }.getOrNull() }?.let(::arrive)
        }
    }
    // What a touch lands on is the plane in view, which for a moment after a switch is the old one.
    val viewPlane = shown?.plane ?: plane
    val span = shown?.span ?: PlaneRenderer.span(plane, hue, renderGamut)
    val currentPlane by rememberUpdatedState(viewPlane)
    val currentSpan by rememberUpdatedState(span)
    // A finger stays on the plane, but the sliders can take the colour past it.
    val outside = viewPlane.isOutside(colour, span)

    val currentHue by rememberUpdatedState(hue)
    val currentColour by rememberUpdatedState(colour)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    var pressed by remember { mutableStateOf(false) }
    val ring by animateFloatAsState(if (pressed) 1.18f else 1f, motion.release(), label = "ring")
    // The thumb travels to a tap; under a drag it follows the finger directly.
    val travel = remember { Animatable(1f) }
    var from by remember { mutableStateOf(Offset.Zero) }

    fun pick(x: Float, y: Float, w: Float, h: Float, state: BooleanArray): Colour {
        val p = currentPlane
        val u = currentWindow.u(x, w).toDouble().coerceIn(0.0, 1.0)
        val v = currentWindow.v(y, h).toDouble().coerceIn(0.0, 1.0)
        val raw = p.colourAt(u, v, currentHue, currentColour.alpha, currentSpan)
        if (!p.hasEdge) return raw
        // The edge at this very lightness, not the drawn one's nearest row: between rows that one
        // can sit a little outside, which on CIE LCH let a drag to the edge reach past sRGB.
        val edge = PlaneRenderer.edgeChroma(p, currentHue, v, renderGamut)
        val atEdge = raw.c2 >= edge
        // HCT is sRGB's alone, so its one edge is sRGB's on any screen.
        val outsideSrgb = p != Plane.HCT && renderGamut != Gamut.SRGB &&
            minOf(raw.c2, edge) > PlaneRenderer.edgeChroma(p, currentHue, v, Gamut.SRGB) + 1e-6
        // state[0]: at the edge last time; state[1]: outside sRGB last time.
        if (atEdge != state[0] || outsideSrgb != state[1]) haptics.fence()
        state[0] = atEdge; state[1] = outsideSrgb
        // On all three chroma planes the second coordinate is the chroma.
        return raw.copy(c2 = minOf(raw.c2, edge))
    }

    val shape = SquircleShape(20.dp)
    val keys = remember { MutableInteractionSource() }
    val focused by keys.collectIsFocusedAsState()
    fun step(dl: Double, dc: Double) = nudge(currentColour, currentPlane, currentSpan, currentHue, renderGamut, dl, dc, commit)
    /** Twice as far in, round the thumb. */
    fun zoomIn() {
        val w = viewPx.width.toFloat(); val h = viewPx.height.toFloat()
        if (w <= 0f || h <= 0f) return
        val (u, v) = currentPlane.position(currentColour, currentSpan)
        window = currentWindow.pinched(Offset(currentWindow.x(u, w), currentWindow.y(v, h)), Offset.Zero, 2f, w, h)
    }
    Box(
        modifier
            .onSizeChanged { viewPx = it }
            .semantics {
                contentDescription = words.name
                stateDescription = describe(colour) + if (outside && words.outside.isNotBlank()) ". " + words.outside else ""
                customActions = listOf(
                    CustomAccessibilityAction(words.lighter) { step(0.05, 0.0); true },
                    CustomAccessibilityAction(words.darker) { step(-0.05, 0.0); true },
                    CustomAccessibilityAction(words.moreVivid) { step(0.0, 0.05); true },
                    CustomAccessibilityAction(words.lessVivid) { step(0.0, -0.05); true },
                ) + (if (words.zoomIn.isNotBlank() && window.zoom < MAX_ZOOM) listOf(CustomAccessibilityAction(words.zoomIn) { zoomIn(); true }) else emptyList()) +
                    (if (window.zoom > 1f) listOf(CustomAccessibilityAction(words.wholePlane) { window = Window(); true }) else emptyList())
            }
            .onKeyEvent { e ->
                val (dl, dc) = when (e.key) {
                    Key.DirectionUp -> 1.0 to 0.0
                    Key.DirectionDown -> -1.0 to 0.0
                    Key.DirectionRight -> 0.0 to 1.0
                    Key.DirectionLeft -> 0.0 to -1.0
                    else -> return@onKeyEvent false
                }
                if (e.type == KeyEventType.KeyDown) {
                    // A step a fiftieth of the plane, a tenth with Shift; finer still when zoomed in.
                    val k = (if (e.isShiftPressed) 0.1 else 0.02) / window.zoom
                    step(dl * k, dc * k)
                }
                true
            }
            .focusable(interactionSource = keys)
            .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .pointerInput(renderGamut) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val state = booleanArrayOf(false, false)
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val before = currentColour
                    pressed = true
                    val (u0, v0) = currentPlane.position(currentColour, currentSpan)
                    from = Offset(currentWindow.x(u0, w), currentWindow.y(v0, h))
                    var c = pick(down.position.x, down.position.y, w, h, state)
                    scope.launch { travel.snapTo(0f); travel.animateTo(1f, motion.glide()) }
                    change(c)
                    var dragged = false
                    var pinched = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.changes.count { it.pressed } >= 2) {
                            // A second finger makes this a pinch, not a pick: the colour goes back to what it was.
                            if (!pinched) {
                                pinched = true
                                pressed = false
                                scope.launch { travel.snapTo(1f) }
                                change(before)
                            }
                            val centroid = ev.calculateCentroid(useCurrent = false)
                            if (centroid != Offset.Unspecified) window = currentWindow.pinched(centroid, ev.calculatePan(), ev.calculateZoom(), w, h)
                            ev.changes.forEach { it.consume() }
                            continue
                        }
                        if (pinched) {
                            if (ev.changes.none { it.pressed }) break
                            continue
                        }
                        val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!p.pressed) break
                        if (p.positionChange() != Offset.Zero) {
                            if (!dragged) { dragged = true; scope.launch { travel.snapTo(1f) } }
                            p.consume()
                            c = pick(p.position.x, p.position.y, w, h, state)
                            change(c)
                        }
                    }
                    pressed = false
                    if (pinched) {
                        // Nearly all the way out is all the way out.
                        if (currentWindow.zoom < 1.08f) window = Window()
                        return@awaitEachGesture
                    }
                    if (!dragged) haptics.click()
                    commit(c)
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            // Only the picture is clipped to the rounded shape; the thumb is drawn after, whole,
            // so it stays visible in the corners.
            val clip = Path().apply { addOutline(shape.createOutline(this@Canvas.size, layoutDirection, this@Canvas)) }
            val f = swap.value.coerceIn(0f, 1f)
            val old = previous.takeIf { f < 1f }
            clipPath(clip) {
            drawRect(cc.surround)
            // The outgoing picture whole, then the incoming one over it, fading in.
            old?.let { picture(it, window, cc.surround) }
            shown?.let { im ->
                if (old == null) picture(im, window, cc.surround)
                else drawContext.canvas.run {
                    saveLayer(Rect(Offset.Zero, this@Canvas.size), Paint().apply { alpha = f })
                    picture(im, window, cc.surround)
                    restore()
                }
            }
            if (showFence) {
                // The sRGB edge, morphing from the old plane's; a plane without one has it at the right side, unseen.
                val now = shown?.srgb
                val alpha = (if (now != null) 1f else 0f) * (if (old == null) 1f else f) + (if (old?.srgb != null) 1f - f else 0f)
                val e = if (old == null || old.window != shown?.window) now else {
                    val was = old.srgb
                    DoubleArray(EDGE_ROWS) { i -> val a = was?.get(i) ?: 1.0; a + ((now?.get(i) ?: 1.0) - a) * f }
                }
                val win = shown?.window ?: old?.window
                if (e != null && win != null && alpha > 0f) {
                    val dash = if (renderGamut != Gamut.SRGB && viewPlane != Plane.HCT) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())) else null
                    drawPath(
                        edgePath(e, win, window, this.size.width, this.size.height),
                        cc.fence.copy(alpha = 0.75f * alpha.coerceIn(0f, 1f)),
                        style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash),
                    )
                }
            }
            }
            val target = spot(viewPlane, colour, span, window, this.size.width, this.size.height)
            val moved = old?.let { o -> lerp(spot(o.plane, colour, o.span, window, this.size.width, this.size.height), target, f) } ?: target
            val t = travel.value
            val at = if (t >= 1f) moved else Offset(from.x + (moved.x - from.x) * t, from.y + (moved.y - from.y) * t)
            val r = 11.dp.toPx() * ring
            // A colour past the plane's side (or out of a zoomed-in view) has its thumb's centre on
            // that side, clipped to the plane: half a thumb, so it reads as "beyond", not "here".
            val w = this.size.width; val h = this.size.height
            val pinned = outside || at.x < 0f || at.x > w || at.y < 0f || at.y > h
            val on = Offset(at.x.coerceIn(0f, w), at.y.coerceIn(0f, h))
            val thumb: DrawScope.() -> Unit = {
                drawCircle(fill, r, on)
                drawCircle(Color.White, r, on, style = Stroke(3.dp.toPx()))
                drawCircle(Color.Black.copy(alpha = 0.45f), r + 1.5.dp.toPx(), on, style = Stroke(1.dp.toPx()))
            }
            if (pinned) clipPath(clip, block = thumb) else thumb()
            colourBubble(on, fill, ((ring - 1f) / 0.18f).coerceIn(0f, 1f), cc.checkerA)
        }
        if (window.zoom > 1f) {
            val zoomText = "%.1f×".format(window.zoom)
            val zoomSaid = if (words.zoomed.isBlank()) zoomText else words.zoomed.format(window.zoom)
            Text(
                zoomText,
                Modifier.align(Alignment.TopEnd).minimumInteractiveComponentSize().padding(4.dp).clip(CircleShape).background(cc.surround.copy(alpha = 0.85f))
                    .clickable(role = Role.Button, onClickLabel = words.wholePlane) { window = Window(); haptics.click() }
                    .semantics { contentDescription = zoomSaid }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = cc.fence,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        // On the plane, not under it: a line that came and went below would push the sliders
        // down under the finger that is dragging one. Bottom left is where a colour past the
        // sides never sits, since the sliders run past the right side and the top.
        if (outside && words.outside.isNotBlank()) {
            Text(
                words.outside,
                Modifier.align(Alignment.BottomStart).padding(8.dp).clip(CircleShape).background(cc.surround.copy(alpha = 0.85f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = cc.warn,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/**
 * [im] where its part of the plane now is in [window] (a pinch can run ahead of the renderer), and
 * past its edge the page's [surround], painted as a smooth path over the picture. The picture runs
 * on past the edge in the edge's own colours, so the path's soft rim blends colour into grey.
 */
private fun DrawScope.picture(im: PlaneImage, window: Window, surround: Color) {
    val w = size.width; val h = size.height
    val scale = window.zoom / im.window.zoom
    val left = window.x(im.window.u0.toDouble(), w); val top = window.y(im.window.v0.toDouble(), h)
    // The renderer puts its first and last pixels' centres on the part's sides, so the bitmap
    // reaches half a pixel past each; drawn so, every sample sits where its colour is on the plane.
    val bw = im.bitmap.width; val bh = im.bitmap.height
    val px = w * scale / (bw - 1); val py = h * scale / (bh - 1)
    drawImage(
        im.bitmap,
        dstOffset = IntOffset((left - px / 2).roundToInt(), (top - py / 2).roundToInt()),
        dstSize = IntSize((px * bw).roundToInt(), (py * bh).roundToInt()),
        filterQuality = FilterQuality.Low,
    )
    val e = im.edge ?: return
    val bottom = window.y(im.window.v0 + 1.0 / im.window.zoom, h)
    val right = left + w * scale + px
    drawPath(edgePath(e, im.window, window, w, h).apply { lineTo(right, bottom + py); lineTo(right, top - py); close() }, surround)
}

/** An edge [e] (u for each row of the part [part]) as a path in [window]'s view of the plane, top to bottom. */
private fun edgePath(e: DoubleArray, part: Window, window: Window, w: Float, h: Float): Path = Path().apply {
    val size = 1.0 / part.zoom
    for (i in e.indices) {
        val px = window.x(e[i], w)
        val py = window.y(part.v0 + size * i / (e.size - 1), h)
        if (i == 0) moveTo(px, py) else lineTo(px, py)
    }
}

/** Where [c] sits on [plane] at [span], in the view's pixels. */
private fun spot(plane: Plane, c: Colour, span: Double, window: Window, w: Float, h: Float): Offset {
    val (u, v) = plane.position(c, span)
    return Offset(window.x(u, w), window.y(v, h))
}

/**
 * Moves [c] by [dl] of lightness and [dc] of the plane's chroma axis (both as fractions), for
 * TalkBack and the keyboard. It keeps the plane's [hue], as a touch does, so a grey made more
 * vivid takes the hue on screen, and stops at the screen's edge as a finger would.
 */
private fun nudge(c: Colour, plane: Plane, span: Double, hue: Double, gamut: Gamut, dl: Double, dc: Double, done: (Colour) -> Unit) {
    val (u, v) = plane.position(c, span)
    val nv = (v - dl).coerceIn(0.0, 1.0)
    val raw = plane.colourAt((u + dc).coerceIn(0.0, 1.0), nv, hue, c.alpha, span)
    done(if (plane.hasEdge) raw.copy(c2 = minOf(raw.c2, PlaneRenderer.edgeChroma(plane, hue, nv, gamut))) else raw)
}

/** The hue of [c] on [plane], or [fallback] where it has none. */
fun hueOn(plane: Plane, c: Colour, fallback: Double): Double {
    val s = c.to(plane.space)
    val h = if (plane.space.hueIndex >= 0) s[plane.space.hueIndex] else Double.NaN
    return if (h.isNaN()) fallback else h
}

/** True when [c] reads as having no hue in [space]. */
fun isAchromatic(c: Colour, space: Space = Space.OKLCH): Boolean = c.to(space).let { s -> s.space.hueIndex >= 0 && s[s.space.hueIndex].isNaN() }
