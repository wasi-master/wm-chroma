package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Slice
import com.wasimaster.wmchroma.engine.image.Slices
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Words for a cut's accessibility actions, from the app's resources. */
data class SliceWords(
    val name: String,
    val lighter: String,
    val darker: String,
    val moreVivid: String,
    val lessVivid: String,
    val hueOn: String,
    val hueBack: String,
)

/** All that decides what a cut looks like. On the GPU the size is left at nil: the shader draws at any. */
private data class SliceKey(
    val slice: Slice, val space: Space, val fixed: Double, val span: Double,
    val fill: Gamut, val outlines: List<Gamut>, val w: Int, val h: Int,
)

/**
 * One cut as it is drawn. On the GPU that is the key alone. Where the GPU cannot draw it, the
 * CPU makes a small [bitmap] with every pixel coloured, the edge of the gamut it is cut to
 * ([fillEdge]) and the outlines drawn over it ([lineEdges]); the edges are paths, so they stay
 * sharp over the soft picture.
 */
private class SlicePicture(val key: SliceKey, val bitmap: ImageBitmap?, val fillEdge: Slices.Edge?, val lineEdges: List<Slices.Edge>) {
    val onGpu: Boolean get() = bitmap == null

    // The paths hold for as long as the view keeps its size.
    private var pathsFor: Size? = null
    private var region: Path? = null
    private var lines: List<Path> = emptyList()

    fun region(size: Size): Path? { build(size); return region }

    fun lines(size: Size): List<Path> { build(size); return lines }

    private fun build(size: Size) {
        if (size == pathsFor) return
        pathsFor = size
        region = fillEdge?.let { regionPath(it, size.width, size.height) }
        lines = lineEdges.map { linePath(it, size.width, size.height, lower = key.slice == Slice.CHROMA) }
    }
}

/** The CPU's picture of [k], or null when there is nothing to draw. */
private fun cpuPicture(k: SliceKey): SlicePicture? {
    if (k.w <= 1 || k.h <= 1) return null
    val bytes = ByteArray(k.w * k.h * 4)
    Slices.render(k.slice, k.space, k.fixed, k.w, k.h, k.fill, k.span, bytes)
    // The chroma cut's columns each cost a search, so it gets fewer.
    val columns = if (k.slice == Slice.CHROMA) 181 else 361
    val edges = HashMap<Gamut, Slices.Edge>()
    fun edge(g: Gamut) = edges.getOrPut(g) { Slices.edge(k.slice, k.space, k.fixed, g, k.span, columns) }
    return SlicePicture(k, rgbaToBitmap(bytes, k.w, k.h, k.fill), edge(k.fill), k.outlines.map { edge(it) })
}

/** How strongly a gamut's outline is drawn: sRGB's plainly, the wider ones fainter the further out they lie. */
private fun outlineAlpha(g: Gamut): Float = when (g) {
    Gamut.SRGB -> 0.75f
    Gamut.DISPLAY_P3 -> 0.55f
    Gamut.REC2020 -> 0.4f
}

/** The inside of [e] as closed shapes, one for each run of columns the gamut has something in. */
private fun regionPath(e: Slices.Edge, w: Float, h: Float): Path = Path().apply {
    val n = e.columns
    var i = 0
    while (i < n) {
        if (e.top[i].isNaN()) { i++; continue }
        var j = i
        while (j + 1 < n && !e.top[j + 1].isNaN()) j++
        for (k in i..j) {
            val x = w * k / (n - 1)
            val y = (e.top[k] * h).toFloat()
            if (k == i) moveTo(x, y) else lineTo(x, y)
        }
        for (k in j downTo i) lineTo(w * k / (n - 1), (e.bottom[k] * h).toFloat())
        close()
        i = j + 1
    }
}

/**
 * [e] as lines: the upper limit of each run of columns, and with [lower] the lower limit too,
 * the two joined where a run ends inside the graph.
 */
private fun linePath(e: Slices.Edge, w: Float, h: Float, lower: Boolean): Path = Path().apply {
    val n = e.columns
    var i = 0
    while (i < n) {
        if (e.top[i].isNaN()) { i++; continue }
        var j = i
        while (j + 1 < n && !e.top[j + 1].isNaN()) j++
        val x0 = w * i / (n - 1)
        val x1 = w * j / (n - 1)
        if (lower && i > 0) { moveTo(x0, (e.bottom[i] * h).toFloat()); lineTo(x0, (e.top[i] * h).toFloat()) } else moveTo(x0, (e.top[i] * h).toFloat())
        for (k in i + 1..j) lineTo(w * k / (n - 1), (e.top[k] * h).toFloat())
        if (lower) {
            if (j < n - 1) lineTo(x1, (e.bottom[j] * h).toFloat()) else moveTo(x1, (e.bottom[j] * h).toFloat())
            for (k in j - 1 downTo i) lineTo(w * k / (n - 1), (e.bottom[k] * h).toFloat())
        }
        i = j + 1
    }
}

/** The view's rounded outline, made again only when its size changes. */
private class SliceClip {
    private var size: Size? = null
    private var path: Path? = null

    fun of(s: Size, make: () -> Path): Path {
        path?.let { if (s == size) return it }
        return make().also { size = s; path = it }
    }
}

/**
 * A graph of one cut through OKLCH or CIE LCH ([space]): two of lightness, chroma and hue spread
 * across and up, the third held at [colour]'s own. Colour fills as much of it as the screen
 * shows; the rest is the page's grey, with the [outlines] of the gamuts asked for drawn over
 * both. Two thin lines cross at the colour, so its place can be read off both ways.
 *
 * A finger picks what is under it and stays inside what the screen shows, sliding along the edge
 * with a low tick as it meets it. Without a finger: TalkBack's actions step each way, and with
 * focus the arrow keys do, smaller, larger with Shift.
 *
 * On Android 13 and on the GPU draws the graph, sharp at once; before that the CPU makes a small
 * picture and the edges are paths over it.
 *
 * [handoff] is for a switch to or from another kind of area, as on the planes and the wheel.
 */
// The shader is made only on Android 13 and on, and every use of it waits for it to be there.
@Suppress("NewApi")
@Composable
fun SliceView(
    slice: Slice,
    space: Space,
    colour: Colour,
    fallbackHue: Double,
    words: SliceWords,
    describe: (Colour) -> String,
    modifier: Modifier = Modifier,
    span: Double = Slices.span(space, false),
    outlines: List<Gamut> = listOf(Gamut.SRGB),
    useP3: Boolean = true,
    handoff: AreaHandoff? = null,
    onChange: (Colour) -> Unit,
    onCommit: (Colour) -> Unit,
) {
    val display = LocalGamut.current
    val fill = if (useP3 && display == Gamut.DISPLAY_P3) Gamut.DISPLAY_P3 else Gamut.SRGB
    val cc = LocalChromaColors.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    val sp = Slices.spaceOf(space)
    var viewPx by remember { mutableStateOf(IntSize.Zero) }
    val thumbFill = colour.shown()
    val gpu = remember { if (android.os.Build.VERSION.SDK_INT >= 33) SliceShader.make() else null }
    val fixed = Slices.fixedOf(slice, sp, colour, fallbackHue)
    val key = SliceKey(
        slice, sp, fixed, span, fill, outlines.take(3),
        if (gpu != null) 0 else (viewPx.width / 4).coerceIn(32, 180),
        if (gpu != null) 0 else (viewPx.height / 4).coerceIn(24, 120),
    )
    val now = remember(key) { if (gpu != null) SlicePicture(key, null, null, emptyList()) else runCatching { cpuPicture(key) }.getOrNull() }
    // On a switch of cut or of space, the last picture of the old one fades into the new and the
    // thumb travels to where the colour sits on the new one.
    val last = remember { arrayOfNulls<SlicePicture>(1) }
    val previous = remember(slice, sp) { last[0]?.takeIf { it.key.slice != slice || it.key.space != sp } }
    SideEffect { last[0] = now }
    val swap = remember(slice, sp) { Animatable(if (previous == null) 1f else 0f) }
    LaunchedEffect(slice, sp) { swap.animateTo(1f, motion.glide()) }

    val currentSlice by rememberUpdatedState(slice)
    val currentSpace by rememberUpdatedState(sp)
    val currentSpan by rememberUpdatedState(span)
    val currentFixed by rememberUpdatedState(fixed)
    val currentColour by rememberUpdatedState(colour)
    val currentHue by rememberUpdatedState(fallbackHue)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    var pressed by remember { mutableStateOf(false) }
    val ring by animateFloatAsState(if (pressed) 1.18f else 1f, motion.release(), label = "ring")
    // The thumb travels to a tap; under a drag it follows the finger directly.
    val travel = remember { Animatable(1f) }
    var from by remember { mutableStateOf(Offset.Zero) }

    /** What the finger at ([x], [y]) picks, with the cut held at [held]; [state] remembers whether the last one was at the edge. */
    fun pick(x: Float, y: Float, w: Float, h: Float, held: Double, state: BooleanArray): Colour {
        val u = (x / w).toDouble().coerceIn(0.0, 1.0)
        val v = (y / h).toDouble().coerceIn(0.0, 1.0)
        val c = Slices.pick(currentSlice, currentSpace, u, v, held, fill, currentSpan, currentColour.alpha)
        val (pu, pv) = Slices.position(currentSlice, currentSpace, c, currentSpan, currentHue)
        val atEdge = abs(pu - u) > 1e-4 || abs(pv - v) > 1e-4
        if (atEdge != state[0]) haptics.fence()
        state[0] = atEdge
        return c
    }

    /** Moves the colour by parts of the graph, across and up, for TalkBack and the keyboard. */
    fun step(across: Double, up: Double) {
        val (u, v) = Slices.position(currentSlice, currentSpace, currentColour, currentSpan, currentHue)
        commit(Slices.pick(currentSlice, currentSpace, (u + across).coerceIn(0.0, 1.0), (v - up).coerceIn(0.0, 1.0), currentFixed, fill, currentSpan, currentColour.alpha))
    }

    val shape = SquircleShape(20.dp)
    val clipCache = remember { SliceClip() }
    val keys = remember { MutableInteractionSource() }
    val focused by keys.collectIsFocusedAsState()
    // Lightness runs across the hue cut and up the chroma cut; hue across the other two; chroma up the first two.
    val acrossMore = if (slice == Slice.HUE) words.lighter else words.hueOn
    val acrossLess = if (slice == Slice.HUE) words.darker else words.hueBack
    val upMore = if (slice == Slice.CHROMA) words.lighter else words.moreVivid
    val upLess = if (slice == Slice.CHROMA) words.darker else words.lessVivid
    Box(
        modifier
            .onSizeChanged { viewPx = it }
            .semantics {
                contentDescription = words.name
                stateDescription = describe(colour)
                customActions = listOf(
                    CustomAccessibilityAction(acrossMore) { step(0.05, 0.0); true },
                    CustomAccessibilityAction(acrossLess) { step(-0.05, 0.0); true },
                    CustomAccessibilityAction(upMore) { step(0.0, 0.05); true },
                    CustomAccessibilityAction(upLess) { step(0.0, -0.05); true },
                )
            }
            .onKeyEvent { e ->
                val (across, up) = when (e.key) {
                    Key.DirectionRight -> 1.0 to 0.0
                    Key.DirectionLeft -> -1.0 to 0.0
                    Key.DirectionUp -> 0.0 to 1.0
                    Key.DirectionDown -> 0.0 to -1.0
                    else -> return@onKeyEvent false
                }
                if (e.type == KeyEventType.KeyDown) {
                    // A step a fiftieth of the graph, a tenth with Shift.
                    val k = if (e.isShiftPressed) 0.1 else 0.02
                    step(across * k, up * k)
                }
                true
            }
            .focusable(interactionSource = keys)
            .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .pointerInput(fill) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val state = booleanArrayOf(false)
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    // The cut stays the one the finger came down on, whatever the colour does on its way round.
                    val held = currentFixed
                    pressed = true
                    val (u0, v0) = Slices.position(currentSlice, currentSpace, currentColour, currentSpan, currentHue)
                    from = Offset((u0 * w).toFloat().coerceIn(0f, w), (v0 * h).toFloat().coerceIn(0f, h))
                    var c = pick(down.position.x, down.position.y, w, h, held, state)
                    scope.launch { travel.snapTo(0f); travel.animateTo(1f, motion.glide()) }
                    change(c)
                    var dragged = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!p.pressed) break
                        if (p.positionChange() != Offset.Zero) {
                            if (!dragged) { dragged = true; scope.launch { travel.snapTo(1f) } }
                            p.consume()
                            c = pick(p.position.x, p.position.y, w, h, held, state)
                            change(c)
                        }
                    }
                    pressed = false
                    if (!dragged) haptics.click()
                    commit(c)
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val whole = Rect(Offset.Zero, size)
            val w = size.width; val h = size.height
            // Only the picture is clipped to the rounded shape; the thumb is drawn after, whole.
            val clip = clipCache.of(size) { Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@Canvas)) } }
            val f = swap.value.coerceIn(0f, 1f)
            val old = previous.takeIf { f < 1f }
            val lineWidth = 1.5.dp.toPx()
            fun gpuPaint(im: SlicePicture, g: SliceShader): android.graphics.Paint {
                val k = im.key
                g.set(
                    k.slice, k.space, k.fixed, k.span, k.fill, w, h,
                    k.outlines, FloatArray(3) { i -> k.outlines.getOrNull(i)?.let { outlineAlpha(it) } ?: 0f },
                    cc.surround.toArgb(), cc.fence.toArgb(), lineWidth,
                )
                return g.paint
            }
            val picture: DrawScope.(SlicePicture) -> Unit = { im ->
                val bmp = im.bitmap
                if (bmp == null) {
                    gpu?.let { g -> drawContext.canvas.nativeCanvas.drawRect(0f, 0f, w, h, gpuPaint(im, g)) }
                } else {
                    // The renderer puts its first and last pixels' centres on the graph's sides, so
                    // the bitmap reaches half a pixel past each.
                    val px = w / (bmp.width - 1); val py = h / (bmp.height - 1)
                    im.region(size)?.let { region ->
                        clipPath(region) {
                            drawImage(
                                bmp,
                                dstOffset = IntOffset((-px / 2).roundToInt(), (-py / 2).roundToInt()),
                                dstSize = IntSize((px * bmp.width).roundToInt(), (py * bmp.height).roundToInt()),
                                filterQuality = FilterQuality.Low,
                            )
                        }
                    }
                    im.lines(size).forEachIndexed { i, line ->
                        drawPath(line, cc.fence.copy(alpha = outlineAlpha(im.key.outlines[i])), style = Stroke(lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
            // A GPU graph on its own fills the rounded shape itself: a convex path the GPU smooths
            // as it draws, where a clip would be rasterised on the CPU every frame.
            if (old == null && now != null && now.onGpu && gpu != null) {
                drawContext.canvas.nativeCanvas.drawPath(clip.asAndroidPath(), gpuPaint(now, gpu))
            } else clipPath(clip) {
                drawRect(cc.surround)
                old?.let { picture(it) }
                now?.let { im ->
                    if (old == null) picture(im) else {
                        drawContext.canvas.saveLayer(whole, Paint().apply { alpha = f })
                        picture(im)
                        drawContext.canvas.restore()
                    }
                }
            }
            fun spot(k: SliceKey): Offset {
                val (u, v) = Slices.position(k.slice, k.space, colour, k.span, fallbackHue)
                return Offset((u * w).toFloat(), (v * h).toFloat())
            }
            val target = spot(key)
            val moved = if (old != null) lerp(spot(old.key), target, f) else target
            val t = travel.value
            val at = if (t >= 1f) moved else Offset(from.x + (moved.x - from.x) * t, from.y + (moved.y - from.y) * t)
            // A colour past the graph's sides (more chroma than it spans) has its thumb's centre on
            // that side, clipped to the graph: half a thumb, so it reads as "beyond", not "here".
            val pinned = at.x < 0f || at.x > w || at.y < 0f || at.y > h
            val on = Offset(at.x.coerceIn(0f, w), at.y.coerceIn(0f, h))
            // The two lines through the colour: where it is across, and where it is up.
            clipPath(clip) {
                val hair = cc.fence.copy(alpha = 0.3f)
                drawLine(hair, Offset(on.x, 0f), Offset(on.x, h), 1.dp.toPx())
                drawLine(hair, Offset(0f, on.y), Offset(w, on.y), 1.dp.toPx())
            }
            handoff?.thumb = on
            // A switch from or to another kind of area carries the thumb itself.
            if (handoff?.carrying == true) return@Canvas
            val r = 11.dp.toPx() * ring
            val thumb: DrawScope.() -> Unit = { roundThumb(on, thumbFill, r) }
            if (pinned) clipPath(clip, block = thumb) else thumb()
            colourBubble(on, thumbFill, ((ring - 1f) / 0.18f).coerceIn(0f, 1f), cc.checkerA)
        }
    }
}
