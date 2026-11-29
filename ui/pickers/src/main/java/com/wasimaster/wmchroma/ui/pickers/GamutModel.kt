package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Slices
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Words for the model's accessibility actions, from the app's resources. */
data class ModelWords(
    val name: String,
    val turnLeft: String,
    val turnRight: String,
    val zoomIn: String,
    val zoomOut: String,
    /** The action that undoes a zoom: "Show the whole model". */
    val whole: String,
)

/** The model's size in its own units: hue wide, lightness deep, the most chroma of the span high. */
private const val MODEL_WIDE = 1.6f
private const val MODEL_DEEP = 1f
private const val MODEL_HIGH = 0.7f

/** Half the floor's diagonal: as far as any of the model reaches from its middle, however it is turned. */
private const val MODEL_REACH = 0.9434f

/** How finely the hills are meshed: every three degrees of hue, every fortieth of lightness. */
private const val MODEL_COLS = 121
private const val MODEL_ROWS = 41

/** How far in a pinch goes. */
private const val MODEL_MAX_ZOOM = 5f

/** How far a point of the hills may stand above a sight line and not count as hiding what is behind it. */
private const val SIGHT_SLACK = 0.012f

/**
 * Where a point of the model lands on screen, seen from [yaw] round and [pitch] above level (both
 * in degrees), with no perspective: far things are as large as near ones, so heights can be
 * compared across the model. [point] leaves its answer in [x], [y] and [depth], which grows
 * towards the eye.
 *
 * At [zoom] 1 the model just fits at this tilt, whichever way it is turned, so turning it never
 * changes its size; [pan] moves it, in pixels.
 */
private class ModelCamera(yaw: Float, pitch: Float, w: Float, h: Float, zoom: Float, pan: Offset) {
    private val ca = cos(Math.toRadians(yaw.toDouble())).toFloat()
    private val sa = sin(Math.toRadians(yaw.toDouble())).toFloat()
    private val cp = cos(Math.toRadians(pitch.toDouble())).toFloat()
    private val sp = sin(Math.toRadians(pitch.toDouble())).toFloat()

    // On screen the floor reaches [MODEL_REACH] either side, and as far up and down as the tilt
    // shows of it; the hills stand that much higher again.
    private val fit = min(w / (2 * MODEL_REACH * 1.03f), h / ((2 * MODEL_REACH * sp + MODEL_HIGH * cp) * 1.06f))
    private val scale = fit * zoom
    private val cx = w / 2 + pan.x

    // The floor's middle sits below the view's, by half of what the hills add above it.
    private val cy = h / 2 + fit * MODEL_HIGH * cp / 2 * zoom + pan.y

    /** The way to the eye from anywhere on the model, as parts of the model's width, height and depth per step. */
    val eyeHue = cp * sa / MODEL_WIDE
    val eyeChroma = sp / MODEL_HIGH
    val eyeLightness = cp * ca / MODEL_DEEP

    var x = 0f
    var y = 0f
    var depth = 0f

    /** A point [hue] of the way across, [lightness] of the way deep (white nearest at first) and [chroma] of the span high. */
    fun point(hue: Float, lightness: Float, chroma: Float) {
        val mx = (hue - 0.5f) * MODEL_WIDE
        val mz = (lightness - 0.5f) * MODEL_DEEP
        val my = chroma * MODEL_HIGH
        val rx = mx * ca - mz * sa
        val rz = mx * sa + mz * ca
        x = cx + rx * scale
        y = cy + (rz * sp - my * cp) * scale
        depth = rz * cp + my * sp
    }
}

/** The hills' height at ([hue], [lightness]), each 0 to 1, read between the four crossings round it. */
private fun Slices.Terrain.heightAt(hue: Float, lightness: Float): Float {
    val x = hue.coerceIn(0f, 1f) * (cols - 1)
    val y = lightness.coerceIn(0f, 1f) * (rows - 1)
    val i = x.toInt().coerceIn(0, cols - 2)
    val j = y.toInt().coerceIn(0, rows - 2)
    val fx = x - i
    val fy = y - j
    val a = height[j * cols + i]
    val b = height[j * cols + i + 1]
    val c = height[(j + 1) * cols + i]
    val d = height[(j + 1) * cols + i + 1]
    return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy
}

/**
 * The hills as triangles for the canvas, which has no depth of its own: every frame the
 * triangles are put in order from the furthest to the nearest and drawn so, the near ones over
 * the far. The arrays are made once and filled again each frame.
 */
private class ModelMesh(val terrain: Slices.Terrain) {
    private val cols = terrain.cols
    private val count = terrain.cols * terrain.rows
    private val triangles = (terrain.cols - 1) * (terrain.rows - 1) * 2
    val xy = FloatArray(count * 2)
    private val depth = FloatArray(count)

    // Some versions of the canvas have wanted a colour for every coordinate, not every point: twice as many.
    val colours = IntArray(count * 2).also { terrain.argb.copyInto(it) }
    private val order = LongArray(triangles)
    val indices = ShortArray(triangles * 3)

    /** The highest the hills go, as a part of the span. */
    val top = terrain.height.max()

    /** The first corner of the square that triangle [k] is half of. */
    private fun corner(k: Int): Int {
        val square = k / 2
        return (square / (cols - 1)) * cols + square % (cols - 1)
    }

    fun project(camera: ModelCamera) {
        for (j in 0 until terrain.rows) for (i in 0 until cols) {
            val at = j * cols + i
            camera.point(i.toFloat() / (cols - 1), j.toFloat() / (terrain.rows - 1), terrain.height[at])
            xy[at * 2] = camera.x
            xy[at * 2 + 1] = camera.y
            depth[at] = camera.depth
        }
        for (k in 0 until triangles) {
            val a = corner(k)
            val d = if (k % 2 == 0) depth[a] + depth[a + 1] + depth[a + cols] else depth[a + 1] + depth[a + cols + 1] + depth[a + cols]
            // A positive float's bits sort as the float does, so one sort of longs orders the triangles.
            order[k] = (java.lang.Float.floatToIntBits(d + 64f).toLong() shl 32) or k.toLong()
        }
        order.sort()
        for (s in 0 until triangles) {
            val k = (order[s] and 0xFFFFFFFFL).toInt()
            val a = corner(k)
            val o = s * 3
            if (k % 2 == 0) {
                indices[o] = a.toShort(); indices[o + 1] = (a + 1).toShort(); indices[o + 2] = (a + cols).toShort()
            } else {
                indices[o] = (a + 1).toShort(); indices[o + 1] = (a + cols + 1).toShort(); indices[o + 2] = (a + cols).toShort()
            }
        }
    }

    /**
     * True when the hills stand between the point and the eye. The sight line is walked from the
     * point towards the eye, half a square of the mesh at a time, until it is over the hills'
     * top or past the floor's side; a hill standing above it on the way hides the point.
     */
    fun hidden(hue: Float, lightness: Float, chroma: Float, camera: ModelCamera): Boolean {
        val squares = max(abs(camera.eyeHue) * (cols - 1), abs(camera.eyeLightness) * (terrain.rows - 1))
        // Seen from straight above, nothing is behind anything.
        if (squares < 1e-4f) return false
        val k = 0.5f / squares
        var u = hue
        var v = lightness
        var y = chroma
        repeat(2 * (cols + terrain.rows)) {
            u += camera.eyeHue * k
            v += camera.eyeLightness * k
            y += camera.eyeChroma * k
            if (u < 0f || u > 1f || v < 0f || v > 1f || y > top) return false
            if (terrain.heightAt(u, v) > y + SIGHT_SLACK) return true
        }
        return false
    }
}

/** A picture to draw the hills into where the screen's canvas cannot draw triangles; made again only when its size changes. */
private class SoftPicture {
    private var bitmap: android.graphics.Bitmap? = null

    fun of(w: Int, h: Int): android.graphics.Bitmap {
        bitmap?.let { if (it.width == w && it.height == h) return it }
        return android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { bitmap = it }
    }
}

/**
 * The three graphs' cuts as lines lying on the hills, as the model would show if it were sliced
 * where the colour is: along the colour's hue from black to white, along its lightness through
 * every hue, and level round the hills at its chroma. Each stroke is its points one after
 * another, three numbers a point: hue, lightness and chroma as parts of the model.
 */
private fun cutLines(t: Slices.Terrain, hue: Float, lightness: Float, chroma: Float): List<FloatArray> {
    val out = ArrayList<FloatArray>()
    // Along the hue: the profile the Lightness graph shows.
    val deep = 160
    out.add(FloatArray((deep + 1) * 3).also { p ->
        for (j in 0..deep) {
            val v = j.toFloat() / deep
            p[j * 3] = hue; p[j * 3 + 1] = v; p[j * 3 + 2] = t.heightAt(hue, v)
        }
    })
    // Along the lightness: the skyline the Chroma graph shows.
    val wide = 360
    out.add(FloatArray((wide + 1) * 3).also { p ->
        for (i in 0..wide) {
            val u = i.toFloat() / wide
            p[i * 3] = u; p[i * 3 + 1] = lightness; p[i * 3 + 2] = t.heightAt(u, lightness)
        }
    })
    // Level at the chroma: the outline the Hue graph shows. In each column, the darkest and the
    // lightest place the hills reach that high. A run of columns that do gives two strokes, its
    // dark side and its light side, the first turning in to meet the second where the run ends
    // inside the model.
    if (chroma > 0.004f) {
        val steps = (t.rows - 1) * 4
        val low = FloatArray(wide + 1)
        val high = FloatArray(wide + 1)
        for (i in 0..wide) {
            val u = i.toFloat() / wide
            var first = -1
            var last = -1
            for (j in 0..steps) if (t.heightAt(u, j.toFloat() / steps) >= chroma) { if (first < 0) first = j; last = j }
            if (first < 0) { low[i] = Float.NaN; high[i] = Float.NaN; continue }
            low[i] = crossing(t, u, (first - 1).coerceAtLeast(0).toFloat() / steps, first.toFloat() / steps, chroma)
            high[i] = crossing(t, u, (last + 1).coerceAtMost(steps).toFloat() / steps, last.toFloat() / steps, chroma)
        }
        var i = 0
        while (i <= wide) {
            if (low[i].isNaN()) { i++; continue }
            var j = i
            while (j + 1 <= wide && !low[j + 1].isNaN()) j++
            val n = j - i + 1
            val lead = if (i > 0) 1 else 0
            val tail = if (j < wide) 1 else 0
            val dark = FloatArray((n + lead + tail) * 3)
            val light = FloatArray(n * 3)
            if (lead == 1) { dark[0] = i.toFloat() / wide; dark[1] = high[i]; dark[2] = chroma }
            for (k in 0 until n) {
                val u = (i + k).toFloat() / wide
                val o = (k + lead) * 3
                dark[o] = u; dark[o + 1] = low[i + k]; dark[o + 2] = chroma
                light[k * 3] = u; light[k * 3 + 1] = high[i + k]; light[k * 3 + 2] = chroma
            }
            if (tail == 1) { val o = (n + lead) * 3; dark[o] = j.toFloat() / wide; dark[o + 1] = high[j]; dark[o + 2] = chroma }
            out.add(dark)
            out.add(light)
            i = j + 1
        }
    }
    return out
}

/** Where, between lightness [outside] (under [chroma]) and [inside] (at or over it), the hills at [hue] are just [chroma] high. */
private fun crossing(t: Slices.Terrain, hue: Float, outside: Float, inside: Float, chroma: Float): Float {
    val a = t.heightAt(hue, outside)
    val b = t.heightAt(hue, inside)
    if (a >= chroma || b - a < 1e-6f) return inside
    return outside + (inside - outside) * ((chroma - a) / (b - a)).coerceIn(0f, 1f)
}

/**
 * The gamut as a model to turn: hue across, lightness deep, and standing on that floor the most
 * chroma the screen shows at each hue and lightness, in its own colours. It is the three graphs
 * in one: each of them is a flat cut through these hills, and the cuts are drawn on the hills as
 * lines, faint where a hill stands in front of them. A pin stands where [colour] is.
 *
 * A drag that sets out sideways turns the model and tilts it; one that sets out up or down is
 * left to the page, which scrolls. Two fingers zoom in, up to five times, and move it; a chip in
 * the corner shows how far in and goes back to the whole. With focus, Left and Right turn it;
 * TalkBack has turning and zooming as actions. The model only shows: nothing is picked on it.
 */
@Composable
fun GamutModel(
    space: Space,
    colour: Colour,
    fallbackHue: Double,
    words: ModelWords,
    modifier: Modifier = Modifier,
    span: Double = Slices.span(space, false),
    useP3: Boolean = true,
) {
    val display = LocalGamut.current
    val gamut = if (useP3 && display == Gamut.DISPLAY_P3) Gamut.DISPLAY_P3 else Gamut.SRGB
    val cc = LocalChromaColors.current
    val haptics = rememberHaptics()
    val sp = Slices.spaceOf(space)
    var yaw by rememberSaveable { mutableFloatStateOf(-28f) }
    var pitch by rememberSaveable { mutableFloatStateOf(34f) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var panX by rememberSaveable { mutableFloatStateOf(0f) }
    var panY by rememberSaveable { mutableFloatStateOf(0f) }
    var viewPx by remember { mutableStateOf(IntSize.Zero) }

    /** Zooms to [to] and keeps the model's middle within reach: no further off than the zoom has pushed its sides. */
    fun zoomTo(to: Float, pan: Offset = Offset.Zero) {
        zoom = to.coerceIn(1f, MODEL_MAX_ZOOM)
        val roomX = (zoom - 1f) * viewPx.width / 2
        val roomY = (zoom - 1f) * viewPx.height / 2
        panX = (panX + pan.x).coerceIn(-roomX, roomX)
        panY = (panY + pan.y).coerceIn(-roomY, roomY)
    }
    // A few thousand searches for the most chroma: off the main thread, the last model staying up meanwhile.
    val terrain by produceState<Slices.Terrain?>(null, sp, gamut, span) {
        value = withContext(Dispatchers.Default) { runCatching { Slices.terrain(sp, gamut, span, MODEL_COLS, MODEL_ROWS) }.getOrNull() }
    }
    val mesh = remember(terrain) { terrain?.let { ModelMesh(it) } }
    // Where the colour is on the model, as parts of its width, depth and height.
    val k = Slices.lch(colour, sp, fallbackHue)
    val atHue = (k[2] / 360).toFloat().coerceIn(0f, 1f)
    val atLightness = (k[0] / Slices.lightnessMax(sp)).toFloat().coerceIn(0f, 1f)
    val atChroma = (k[1] / span).toFloat().coerceIn(0f, 1.2f)
    val cuts = remember(terrain, atHue, atLightness, atChroma) { terrain?.let { cutLines(it, atHue, atLightness, atChroma) }.orEmpty() }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val soft = remember { SoftPicture() }
    val softPaint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }
    val pinFill = colour.shown()
    val shape = SquircleShape(20.dp)
    val keys = remember { MutableInteractionSource() }
    val focused by keys.collectIsFocusedAsState()
    Box(
        modifier
            .onSizeChanged { viewPx = it }
            .semantics {
                contentDescription = words.name
                customActions = listOf(
                    CustomAccessibilityAction(words.turnLeft) { yaw -= 30f; true },
                    CustomAccessibilityAction(words.turnRight) { yaw += 30f; true },
                ) + (if (zoom < MODEL_MAX_ZOOM) listOf(CustomAccessibilityAction(words.zoomIn) { zoomTo(zoom * 1.5f); true }) else emptyList()) +
                    (if (zoom > 1f) listOf(
                        CustomAccessibilityAction(words.zoomOut) { zoomTo(zoom / 1.5f); true },
                        CustomAccessibilityAction(words.whole) { zoomTo(1f); true },
                    ) else emptyList())
            }
            .onKeyEvent { e ->
                val turn = when (e.key) {
                    Key.DirectionLeft -> -10f
                    Key.DirectionRight -> 10f
                    else -> return@onKeyEvent false
                }
                if (e.type == KeyEventType.KeyDown) yaw += turn
                true
            }
            .focusable(interactionSource = keys)
            .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clip(shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    // One finger: nothing yet, then turning, or left to the page (which scrolls).
                    var turning = false
                    var passed = false
                    var moved = Offset.Zero
                    while (true) {
                        val ev = awaitPointerEvent()
                        val fingers = ev.changes.filter { it.pressed }
                        if (fingers.isEmpty()) break
                        if (fingers.size >= 2) {
                            // Two fingers are the model's whatever one was doing before.
                            passed = false
                            turning = false
                            zoomTo(zoom * ev.calculateZoom(), ev.calculatePan())
                            ev.changes.forEach { it.consume() }
                            continue
                        }
                        if (passed) continue
                        val finger = fingers.first()
                        val d = finger.positionChange()
                        if (!turning) {
                            // Already taken by the page, or setting out up or down: it is the page's.
                            if (finger.isConsumed) { passed = true; continue }
                            moved += d
                            if (hypot(moved.x, moved.y) < viewConfiguration.touchSlop) continue
                            if (abs(moved.y) > abs(moved.x)) { passed = true; continue }
                            turning = true
                        }
                        // The width of the model under the finger is about half a turn.
                        yaw = (yaw + d.x / size.width * 180f) % 360f
                        pitch = (pitch + d.y / size.height * 90f).coerceIn(12f, 80f)
                        finger.consume()
                    }
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(cc.surround)
            val camera = ModelCamera(yaw, pitch, size.width, size.height, zoom, Offset(panX, panY))
            fun at(hue: Float, lightness: Float, chroma: Float): Offset {
                camera.point(hue, lightness, chroma)
                return Offset(camera.x, camera.y)
            }
            // The floor the hills stand on.
            val floor = Path().apply {
                val a = at(0f, 0f, 0f); val b = at(1f, 0f, 0f); val c = at(1f, 1f, 0f); val d = at(0f, 1f, 0f)
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
            }
            drawPath(floor, cc.fence.copy(alpha = 0.08f))
            drawPath(floor, cc.fence.copy(alpha = 0.35f), style = Stroke(1.dp.toPx()))
            mesh?.let { m ->
                m.project(camera)
                val native = drawContext.canvas.nativeCanvas
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    native.drawVertices(
                        android.graphics.Canvas.VertexMode.TRIANGLES, m.xy.size, m.xy, 0, null, 0, m.colours, 0, m.indices, 0, m.indices.size, paint,
                    )
                } else {
                    // Before Android 10 the screen's own canvas leaves triangles out: they are drawn
                    // into a picture at half size, which a turning model hides, and the picture is drawn.
                    val bitmap = soft.of((size.width / 2).toInt().coerceAtLeast(1), (size.height / 2).toInt().coerceAtLeast(1))
                    bitmap.eraseColor(0)
                    val c = android.graphics.Canvas(bitmap)
                    c.scale(bitmap.width / size.width, bitmap.height / size.height)
                    c.drawVertices(
                        android.graphics.Canvas.VertexMode.TRIANGLES, m.xy.size, m.xy, 0, null, 0, m.colours, 0, m.indices, 0, m.indices.size, paint,
                    )
                    native.drawBitmap(bitmap, null, android.graphics.RectF(0f, 0f, size.width, size.height), softPaint)
                }
                // The cuts, in two passes: what a hill hides, faintly, and what is in view over it.
                val seen = Path()
                val behind = Path()
                for (stroke in cuts) {
                    var wasHidden = false
                    var px = 0f
                    var py = 0f
                    for (i in 0 until stroke.size / 3) {
                        val u = stroke[i * 3]; val v = stroke[i * 3 + 1]; val c = stroke[i * 3 + 2]
                        val isHidden = m.hidden(u, v, c, camera)
                        camera.point(u, v, c)
                        // A piece between two points takes after the point it ends on.
                        if (i > 0) {
                            val into = if (isHidden) behind else seen
                            if (i == 1 || isHidden != wasHidden) into.moveTo(px, py)
                            into.lineTo(camera.x, camera.y)
                        }
                        wasHidden = isHidden
                        px = camera.x
                        py = camera.y
                    }
                }
                val line = Stroke(1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(behind, cc.fence.copy(alpha = 0.2f), style = line)
                drawPath(seen, cc.fence.copy(alpha = 0.9f), style = line)
            }
            // The colour's pin: a stem from its hue and lightness on the floor up to its chroma.
            val foot = at(atHue, atLightness, 0f)
            val head = at(atHue, atLightness, atChroma)
            drawLine(Color.Black.copy(alpha = 0.45f), foot, head, 3.dp.toPx())
            drawLine(Color.White, foot, head, 1.5.dp.toPx())
            roundThumb(head, pinFill, 7.dp.toPx())
        }
        if (zoom > 1.02f) {
            val zoomText = "%.1f×".format(zoom)
            Text(
                zoomText,
                Modifier.align(Alignment.TopEnd).minimumInteractiveComponentSize().padding(4.dp).clip(CircleShape).background(cc.surround.copy(alpha = 0.85f))
                    .clickable(role = Role.Button, onClickLabel = words.whole) { panX = 0f; panY = 0f; zoomTo(1f); haptics.click() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = cc.fence,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
