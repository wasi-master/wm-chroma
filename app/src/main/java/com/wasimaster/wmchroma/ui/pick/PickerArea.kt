package com.wasimaster.wmchroma.ui.pick

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.squirclePath
import com.wasimaster.wmchroma.ui.pickers.AreaHandoff
import com.wasimaster.wmchroma.ui.pickers.rgbaToBitmap
import com.wasimaster.wmchroma.ui.pickers.roundThumb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The kind of area a picker shows; none for RGB, which is sliders alone. The planes share one, so
 * a switch between two of them morphs in place; the two cuts with hue across share another.
 */
private val Picker.area: String?
    get() = when {
        plane != null -> "plane"
        slice != null -> "slice"
        this == Picker.WHEEL -> "wheel"
        this == Picker.GRID -> "grid"
        else -> null
    }

/** The areas with a round thumb, which a switch between them carries from one to the other. */
private val ROUND_THUMBS = setOf("wheel", "plane", "slice")

/** One area while it is on screen: the picker it shows, which switch brought it, and what it hands on. */
private class AreaLayer(val area: String, var picker: Picker, val id: Int) {
    // A plane says when its first picture is up; the wheel and the grid draw in the frame they come.
    val handoff = AreaHandoff(ready = area != "plane")
}

/** How one switch between areas plays. */
private enum class SwitchStyle {
    /** The new area fades in over the old. */
    FADE,

    /** The wheel's circle grows into a plane's rounded square, or the square shrinks into the circle. */
    EXPAND,

    /** The wheel unrolls into the spectrum, or the spectrum rolls up into the wheel. */
    ROLL,
}

/**
 * The wheel and the spectrum hold the same colours: the wheel at full value is the spectrum's top
 * half bent round, white in the middle and the pure hues on the rim. So that switch rolls one into
 * the other. The wheel and any other plane share a centre and a frame, so the one grows into the other.
 */
private fun styleOf(out: AreaLayer?, live: AreaLayer?): SwitchStyle {
    if (out == null || live == null || out.area == live.area) return SwitchStyle.FADE
    val other = when {
        out.area == "wheel" -> live
        live.area == "wheel" -> out
        else -> return SwitchStyle.FADE
    }
    if (other.area != "plane") return SwitchStyle.FADE
    return if (other.picker == Picker.SPECTRUM) SwitchStyle.ROLL else SwitchStyle.EXPAND
}

/** The switch between areas: the one in charge, the one it is taking over from, and how far along. */
private class AreaSwitch {
    var live: AreaLayer? = null
    var leaving by mutableStateOf<AreaLayer?>(null)

    /**
     * Switches so far, the first area counting as one; [started] is the last one under way. Both
     * are read in drawing, so both are state: the layers must see a switch start.
     */
    var count by mutableIntStateOf(0)
    var started by mutableIntStateOf(0)
    val progress = Animatable(1f)

    /** Where the carried thumb sets out from, and whether one is being carried. */
    var from = Offset.Unspecified
    var carry by mutableStateOf(false)
    var style by mutableStateOf(SwitchStyle.FADE)

    /** True when the wheel is the area leaving, so the shapes run from the wheel's to the other's. */
    var fromWheel = false
}

/**
 * The picker's area, which changes kind with the chips: the wheel, a plane, the grid, or none (RGB
 * is sliders only). The new kind is made under the old, unseen, and shows only once it has its
 * picture, so no frame is ever blank; the thumb travels from its place on the old to its place on
 * the new. Between the wheel and a plane the circle grows into the square or shrinks back; between
 * the wheel and the spectrum the one rolls into the other; otherwise the new one fades in. To none,
 * the area fades as it folds up and everything under it rises into its place; from none, it
 * unfolds. Between two planes it stays one area, and the plane morphs itself.
 */
@Composable
internal fun PickerArea(picker: Picker, colour: Colour, hue: Double, modifier: Modifier, content: @Composable (Picker, AreaHandoff) -> Unit) {
    val motion = LocalMotion.current
    val kind = picker.area
    val s = remember { AreaSwitch() }
    val live = remember(kind) {
        s.count++
        // The first area simply is, from its first frame.
        if (s.count == 1) s.started = 1
        if (s.count > 1) {
            // A switch cut short before its area had much shown (or any, still waiting for its
            // picture) keeps the one still showing as the one leaving.
            val cut = s.leaving != null && (s.started != s.count - 1 || s.progress.value < 0.5f)
            if (!cut) s.leaving = s.live
            // Whatever the cut-short switch was doing stops here; the new one decides afresh.
            s.style = SwitchStyle.FADE
            s.carry = false
        }
        kind?.let { AreaLayer(it, picker, s.count) }.also { s.live = it }
    }
    live?.picker = picker
    val leaving = s.leaving
    // How much room the area takes, 0 to 1: none while RGB is chosen.
    val room = remember { Animatable(if (kind != null) 1f else 0f) }
    LaunchedEffect(kind != null) { room.animateTo(if (kind != null) 1f else 0f, motion.glide()) }
    LaunchedEffect(live) {
        val gen = s.count
        val out = s.leaving
        if (gen == 1) return@LaunchedEffect
        val h = live?.handoff
        // Never blank: the new area stays unseen until it has its picture, for a moment at most.
        if (h != null && !h.ready) withTimeoutOrNull(400) { snapshotFlow { h.ready }.first { it } }
        val style = styleOf(out, live)
        val from = out?.handoff?.thumb ?: Offset.Unspecified
        val carry = style == SwitchStyle.ROLL ||
            (out != null && live != null && out.area in ROUND_THUMBS && live.area in ROUND_THUMBS && from.isSpecified)
        s.from = from
        s.style = style
        s.fromWheel = out?.area == "wheel"
        out?.handoff?.carrying = carry
        h?.carrying = carry
        s.carry = carry
        s.started = gen
        s.progress.snapTo(0f)
        when {
            motion.still -> s.progress.snapTo(1f)
            // An unrolling travels further than a fade: it gets the time to be seen.
            style == SwitchStyle.ROLL -> s.progress.animateTo(1f, motion.tween(520))
            else -> s.progress.animateTo(1f, motion.glide())
        }
        h?.carrying = false
        s.carry = false
        s.style = SwitchStyle.FADE
        s.leaving = null
    }
    val fill = colour.shown()
    // Progress is read first, always, so whatever draws with this follows every step of it.
    val along: () -> Float = { val p = s.progress.value; if (s.started != s.count) 0f else p.coerceIn(0f, 1f) }
    // How far the shapes are from the wheel's (0) to the other area's (1).
    val shape: () -> Float = { if (s.fromWheel) along() else 1f - along() }
    val outline = remember { OutlineMorph() }
    val style = s.style
    Box(
        // The clip goes outside the fold, so it cuts at the folded height.
        Modifier
            .clipToBounds()
            .layout { m, c ->
                val placeable = m.measure(c)
                layout(placeable.width, (placeable.height * room.value.coerceIn(0f, 1f)).roundToInt()) { placeable.place(0, 0) }
            },
    ) {
        Column {
            Box(modifier) {
                for (layer in listOfNotNull(leaving, live)) key(layer.id) {
                    val isLive = layer === live
                    val isWheel = layer.area == "wheel"
                    Box(
                        Modifier.matchParentSize()
                            // Both areas show through the one outline, part way from circle to square.
                            .then(
                                if (style != SwitchStyle.EXPAND) Modifier else Modifier.drawWithContent {
                                    clipPath(outline.at(size, 20.dp.toPx(), shape())) { this@drawWithContent.drawContent() }
                                },
                            )
                            .graphicsLayer {
                                alpha = when (style) {
                                    // The roll draws both itself.
                                    SwitchStyle.ROLL -> 0f
                                    else -> if (isLive) along() else 1f - along()
                                }
                                if (style == SwitchStyle.EXPAND && isWheel) {
                                    // The wheel swells with the outline until it spans the square's width.
                                    val cover = max(size.width, size.height) / min(size.width, size.height).coerceAtLeast(1f)
                                    val k = 1f + (cover - 1f) * shape()
                                    scaleX = k
                                    scaleY = k
                                }
                            }
                            .then(if (isLive) Modifier else Modifier.inert()),
                    ) { content(layer.picker, layer.handoff) }
                }
                if (style == SwitchStyle.ROLL) {
                    RollOverlay(colour, hue, fill, shape)
                } else if (s.carry) {
                    Canvas(Modifier.matchParentSize()) {
                        val to = live?.handoff?.thumb?.takeIf { it.isSpecified } ?: s.from
                        roundThumb(lerp(s.from, to, along()), fill, 11.dp.toPx())
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** An area on its way out: seen, but neither touched nor read out. */
private fun Modifier.inert(): Modifier = this
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
    .clearAndSetSemantics { }

/** Points round the outline in a morph between the circle and the square: enough that neither shows a corner. */
private const val OUTLINE_POINTS = 256

/**
 * The area's outline part way from the wheel's circle (0) to a plane's rounded square (1). The
 * square's outline is sampled evenly along its length, and each point is matched with the point of
 * the circle in the same direction from the centre, so the outline swells out evenly all round.
 */
private class OutlineMorph {
    private var size = Size.Zero
    private var radius = 0f
    private val square = FloatArray(OUTLINE_POINTS * 2)
    private val circle = FloatArray(OUTLINE_POINTS * 2)
    private val path = Path()

    fun at(size: Size, radius: Float, e: Float): Path {
        if (size != this.size || radius != this.radius) sample(size, radius)
        path.reset()
        for (i in 0 until OUTLINE_POINTS) {
            val x = circle[2 * i] + (square[2 * i] - circle[2 * i]) * e
            val y = circle[2 * i + 1] + (square[2 * i + 1] - circle[2 * i + 1]) * e
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun sample(size: Size, radius: Float) {
        this.size = size
        this.radius = radius
        val measure = PathMeasure().apply { setPath(squirclePath(size, radius), true) }
        val length = measure.length
        val cx = size.width / 2
        val cy = size.height / 2
        val r = min(cx, cy)
        for (i in 0 until OUTLINE_POINTS) {
            val q = measure.getPosition(length * i / OUTLINE_POINTS)
            square[2 * i] = q.x
            square[2 * i + 1] = q.y
            val dx = q.x - cx
            val dy = q.y - cy
            val d = hypot(dx, dy).coerceAtLeast(1e-3f)
            circle[2 * i] = cx + dx / d * r
            circle[2 * i + 1] = cy + dy / d * r
        }
    }
}

/** Columns and rows of the mesh the roll is drawn through: the rim stays round, the hue row stays a row. */
private const val ROLL_COLS = 96
private const val ROLL_ROWS = 24

/** The pictures the roll bends: hue across, the spectrum's rows down. */
private const val ROLL_TEX_W = 180
private const val ROLL_TEX_H = 48

/**
 * The switch between the wheel and the spectrum, drawn in their place while it runs. Both are laid
 * out as one strip, hue across and the spectrum's rows down: white at the top, the pure hues across
 * the middle, black at the bottom. Bent into a ring round its white row, the strip's top half is
 * the wheel, hues running counterclockwise as the wheel's do; so the wheel unrolls, its dark half
 * opening out below the rim as it straightens. The wheel's colours turn into the spectrum's as it
 * goes, and the thumb rides on its colour. [unroll] runs from the wheel (0) to the spectrum (1).
 */
@Composable
private fun RollOverlay(colour: Colour, hue: Double, fill: Color, unroll: () -> Float) {
    val hsv = colour.to(Space.HSV)
    val hsl = colour.to(Space.HSL)
    val value = hsv.c3.coerceIn(0.0, 1.0)
    val sat = hsl.c2.coerceIn(0.0, 1.0)
    // Where the colour is on each: the wheel takes the session's hue for a grey, the spectrum hue 0.
    val wheelX = ((if (hsv.c1.isNaN()) hue else hsv.c1) / 360).toFloat()
    val stripX = ((if (hsl.c1.isNaN()) 0.0 else hsl.c1) / 360).toFloat()
    val wheelY = (hsv.c2.coerceIn(0.0, 1.0) / 2).toFloat()
    val stripY = (1 - hsl.c3.coerceIn(0.0, 1.0)).toFloat()
    // The wheel's own colours, at its value, and below the rim on to black as the spectrum goes.
    val wheel = remember(value) {
        rollPicture { x, y -> if (y <= 0.5) Colour(Space.HSV, x * 360, y * 2, value) else Colour(Space.HSV, x * 360, 1.0, value * (2 - 2 * y)) }
    }
    val strip = remember(sat) { rollPicture { x, y -> Colour(Space.HSL, x * 360, sat, 1 - y) } }
    val mesh = remember { FloatArray((ROLL_COLS + 1) * (ROLL_ROWS + 1) * 2) }
    val at = remember { FloatArray(2) }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }
    Box(Modifier.fillMaxSize().clip(SquircleShape(20.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            val u = unroll()
            // The colours hold a moment, so the wheel is seen to unroll before it turns into the spectrum.
            val blend = ((u - 0.15f) / 0.85f).coerceIn(0f, 1f)
            val w = size.width
            val h = size.height
            for (j in 0..ROLL_ROWS) for (i in 0..ROLL_COLS) {
                rollPoint(i.toFloat() / ROLL_COLS, j.toFloat() / ROLL_ROWS, u, w, h, mesh, (j * (ROLL_COLS + 1) + i) * 2)
            }
            val canvas = drawContext.canvas.nativeCanvas
            paint.alpha = 255
            canvas.drawBitmapMesh(wheel.asAndroidBitmap(), ROLL_COLS, ROLL_ROWS, mesh, 0, null, 0, paint)
            if (blend > 0f) {
                paint.alpha = (blend * 255).roundToInt()
                canvas.drawBitmapMesh(strip.asAndroidBitmap(), ROLL_COLS, ROLL_ROWS, mesh, 0, null, 0, paint)
            }
            rollPoint(wheelX + (stripX - wheelX) * blend, wheelY + (stripY - wheelY) * blend, u, w, h, at, 0)
            roundThumb(Offset(at[0], at[1]), fill, 11.dp.toPx())
        }
    }
}

/**
 * Where the strip's point ([x] the hue, 0 to 1; [y] its row, 0 white, 0.5 the pure hues, 1 black)
 * is drawn, [u] of the way from the ring (0) to the straight strip (1), in an area [w] by [h]; into
 * [out] at [i]. The ring is the wheel: red at three o'clock, hues running counterclockwise.
 *
 * The hue row bends round a circle whose length runs from the wheel's rim to the area's width; the
 * rows above it (to white) close in towards the circle's middle, the rows below open out from it.
 * The whole strip turns a quarter as it straightens, from the ring's nine o'clock to level.
 */
private fun rollPoint(x: Float, y: Float, u: Float, w: Float, h: Float, out: FloatArray, i: Int) {
    val r = min(w, h) / 2
    val cx = w / 2
    val cy = h / 2
    val bend = (2 * PI * (1 - u)).toFloat()
    val length = 2 * PI.toFloat() * r + (w - 2 * PI.toFloat() * r) * u
    val above = r + (h / 2 - r) * u
    val below = h / 2 * u
    val d = if (y < 0.5f) -(0.5f - y) * 2 * above else (y - 0.5f) * 2 * below
    val s = (x - 0.5f) * length
    // Relative to the strip's middle on its hue row, before the quarter turn.
    val lx: Float
    val ly: Float
    if (bend < 1e-3f) {
        lx = s
        ly = d
    } else {
        val radius = length / bend
        val reach = max(radius + d, 0f)
        val beta = (PI / 2).toFloat() - s / radius
        lx = reach * cos(beta)
        ly = reach * sin(beta) - radius
    }
    val phi = (PI / 2).toFloat() * (1 - u)
    val px = lx * cos(phi) - ly * sin(phi)
    val py = lx * sin(phi) + ly * cos(phi)
    // The strip's middle: on the ring at nine o'clock, so the ring's centre is the area's; level, at the centre.
    out[i] = (cx - r) + r * u + px
    out[i + 1] = cy + py
}

/** A small sRGB picture of the strip, hue across and rows down, from [colourAt] (x, y, each 0 to 1). */
private fun rollPicture(colourAt: (Double, Double) -> Colour): ImageBitmap {
    val bytes = ByteArray(ROLL_TEX_W * ROLL_TEX_H * 4)
    for (j in 0 until ROLL_TEX_H) for (i in 0 until ROLL_TEX_W) {
        // At each pixel's centre: the mesh spreads the picture's whole width and height over the strip.
        val c = colourAt((i + 0.5) / ROLL_TEX_W, (j + 0.5) / ROLL_TEX_H).to(Space.SRGB)
        val o = (j * ROLL_TEX_W + i) * 4
        bytes[o] = (c.c1.coerceIn(0.0, 1.0) * 255).roundToInt().toByte()
        bytes[o + 1] = (c.c2.coerceIn(0.0, 1.0) * 255).roundToInt().toByte()
        bytes[o + 2] = (c.c3.coerceIn(0.0, 1.0) * 255).roundToInt().toByte()
        bytes[o + 3] = 0xFF.toByte()
    }
    return rgbaToBitmap(bytes, ROLL_TEX_W, ROLL_TEX_H, Gamut.SRGB)
}
