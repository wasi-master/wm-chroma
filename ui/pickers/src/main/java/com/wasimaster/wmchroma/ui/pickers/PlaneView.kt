package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.PlaneRenderer
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlinx.coroutines.launch

/** Words for the plane's accessibility actions, from the app's resources. */
data class PlaneWords(val name: String, val lighter: String, val darker: String, val moreVivid: String, val lessVivid: String)

private data class PlaneKey(val plane: Plane, val hue: Double, val gamut: Gamut, val w: Int, val h: Int, val span: Double, val deep: Boolean)

/**
 * The 2-D picker. The picture is rendered on a background thread at a fraction of the view's
 * pixels and scaled with bilinear filtering (a plane is smooth, so nothing is lost); the gamut
 * edges are vector paths drawn over it, so they stay sharp.
 *
 * On the chroma planes the thumb cannot leave what the screen can show: it slides along the
 * edge, with a low tick as it meets it. Where the screen is Display P3, the sRGB edge is a
 * dashed line inside, and crossing it ticks too.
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
    // The chroma axis reaches just past the widest colour this hue has on this screen, so the gamut fills the plane.
    val span = remember(plane, hue, renderGamut) { PlaneRenderer.span(plane, hue, renderGamut) }
    val deep = LocalDeepColour.current
    val image by rememberRendered(PlaneKey(plane, hue, renderGamut, rw, rh, span, deep)) { k ->
        when {
            k.w <= 0 || k.h <= 0 -> null
            k.deep -> FloatArray(k.w * k.h * 4).also { PlaneRenderer.renderLinear(k.plane, k.hue, k.w, k.h, k.gamut, it, k.span) }.let { linearToBitmap(it, k.w, k.h) }
            else -> ByteArray(k.w * k.h * 4).also { PlaneRenderer.render(k.plane, k.hue, k.w, k.h, k.gamut, it, k.span) }.let { rgbaToBitmap(it, k.w, k.h, k.gamut) }
        }
    }
    val rows = 64
    val srgbEdge = remember(plane, hue, span) { PlaneRenderer.fence(hue, Gamut.SRGB, rows, plane, span) }
    val wideEdge = remember(plane, hue, renderGamut, span) { if (renderGamut == Gamut.SRGB) null else PlaneRenderer.fence(hue, renderGamut, rows, plane, span) }
    val currentSpan by rememberUpdatedState(span)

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
        val u = (x / w).toDouble().coerceIn(0.0, 1.0)
        val v = (y / h).toDouble().coerceIn(0.0, 1.0)
        val raw = plane.colourAt(u, v, currentHue, currentColour.alpha, currentSpan)
        if (plane != Plane.OKLCH && plane != Plane.LCH) return raw
        val ok = raw.to(plane.space)
        val l = ok.c1
        val (edge, srgb) = if (plane == Plane.OKLCH) {
            GamutEdge.maxChroma(l, currentHue, renderGamut) to GamutEdge.maxChroma(l, currentHue, Gamut.SRGB)
        } else {
            val e = (if (renderGamut == Gamut.SRGB) srgbEdge else wideEdge!!)[((v * (rows - 1)).toInt()).coerceIn(0, rows - 1)] * currentSpan
            e to srgbEdge[((v * (rows - 1)).toInt()).coerceIn(0, rows - 1)] * currentSpan
        }
        val atEdge = ok.c2 >= edge
        val outsideSrgb = minOf(ok.c2, edge) > srgb + 1e-6
        // state[0]: at the edge last time; state[1]: outside sRGB last time.
        if (atEdge != state[0] || (renderGamut != Gamut.SRGB && outsideSrgb != state[1])) haptics.fence()
        state[0] = atEdge; state[1] = outsideSrgb
        return Colour(plane.space, l, minOf(ok.c2, edge), currentHue, currentColour.alpha)
    }

    val shape = SquircleShape(20.dp)
    Box(
        modifier
            .onSizeChanged { viewPx = it }
            .semantics {
                contentDescription = words.name
                stateDescription = describe(colour)
                customActions = listOf(
                    CustomAccessibilityAction(words.lighter) { nudge(colour, plane, span, 0.05, 0.0, onCommit); true },
                    CustomAccessibilityAction(words.darker) { nudge(colour, plane, span, -0.05, 0.0, onCommit); true },
                    CustomAccessibilityAction(words.moreVivid) { nudge(colour, plane, span, 0.0, 0.05, onCommit); true },
                    CustomAccessibilityAction(words.lessVivid) { nudge(colour, plane, span, 0.0, -0.05, onCommit); true },
                )
            }
            .pointerInput(plane) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val state = booleanArrayOf(false, false)
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    pressed = true
                    val (u0, v0) = plane.position(currentColour, currentSpan)
                    from = Offset((u0 * w).toFloat(), (v0 * h).toFloat())
                    var c = pick(down.position.x, down.position.y, w, h, state)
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
                            c = pick(p.position.x, p.position.y, w, h, state)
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
            // Only the picture is clipped to the rounded shape; the thumb is drawn after, whole,
            // so it stays visible in the corners.
            val clip = Path().apply { addOutline(shape.createOutline(this@Canvas.size, layoutDirection, this@Canvas)) }
            clipPath(clip) {
            drawRect(cc.surround)
            image?.let { drawImage(it, dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()), filterQuality = FilterQuality.Low) }
            if (showFence && (plane == Plane.OKLCH || plane == Plane.LCH)) {
                fun edgePath(e: DoubleArray): Path = Path().apply {
                    for (i in e.indices) {
                        val px = (e[i] * this@Canvas.size.width).toFloat()
                        val py = (i.toFloat() / (e.size - 1)) * this@Canvas.size.height
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                }
                val dash = if (wideEdge != null) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())) else null
                drawPath(edgePath(srgbEdge), cc.fence.copy(alpha = 0.75f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash))
            }
            }
            val (u, v) = plane.position(colour, span)
            val target = Offset((u * this.size.width).toFloat(), (v * this.size.height).toFloat())
            val t = travel.value
            val at = if (t >= 1f) target else Offset(from.x + (target.x - from.x) * t, from.y + (target.y - from.y) * t)
            val r = 11.dp.toPx() * ring
            drawCircle(fill, r, at)
            drawCircle(Color.White, r, at, style = Stroke(3.dp.toPx()))
            drawCircle(Color.Black.copy(alpha = 0.45f), r + 1.5.dp.toPx(), at, style = Stroke(1.dp.toPx()))
        }
    }
}

/** Moves [c] by [dl] of lightness and [dc] of the plane's chroma axis (both as fractions), for TalkBack. */
private fun nudge(c: Colour, plane: Plane, span: Double, dl: Double, dc: Double, done: (Colour) -> Unit) {
    val (u, v) = plane.position(c, span)
    val h = c.to(plane.space).let { s -> if (plane == Plane.OKLCH || plane == Plane.LCH) s.c3 else s.c1 }
    done(plane.colourAt((u + dc).coerceIn(0.0, 1.0), (v - dl).coerceIn(0.0, 1.0), if (h.isNaN()) 0.0 else h, c.alpha, span))
}

/** The hue of [c] on [plane], or [fallback] where it has none. */
fun hueOn(plane: Plane, c: Colour, fallback: Double): Double {
    val s = c.to(plane.space)
    val h = if (plane.space.hueIndex >= 0) s[plane.space.hueIndex] else Double.NaN
    return if (h.isNaN()) fallback else h
}

/** True when [c] reads as having no hue in [space]. */
fun isAchromatic(c: Colour, space: Space = Space.OKLCH): Boolean = c.to(space).let { s -> s.space.hueIndex >= 0 && s[s.space.hueIndex].isNaN() }
