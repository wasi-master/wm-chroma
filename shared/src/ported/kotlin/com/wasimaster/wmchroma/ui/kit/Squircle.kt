// Copied from ui/kit/src/main/java/com/wasimaster/wmchroma/ui/kit/Squircle.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.kit

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

// A continuous corner: curvature eases in along the edge rather than starting at once, which
// is why it reads as one object where a circular corner reads as a box with its corners cut.
// These ratios are the well known cubic fit to a superellipse corner.
private const val A = 1.528665f
private const val B = 1.088492f
private const val C = 0.868407f
private const val D = 0.631493f
private const val E = 0.074911f
private const val F = 0.169060f
private const val G = 0.372824f

/**
 * The person's corner size as a scale on the corners the app is drawn with: 1 at the default
 * 16 dp, 0 for square corners. Snapshot state, so a shape made during composition is made again
 * when it changes; [ChromaTheme] keeps it in step with the setting.
 */
object Corners {
    const val DEFAULT = 16

    var scale by mutableFloatStateOf(1f)
        internal set

    /** [radius] as drawn at the person's corner size. */
    fun of(radius: Dp): Dp = radius * scale

    /**
     * A button's shape: Material's full pill at the default corner size, which its own buttons
     * keep whatever the theme's shapes say, squarer as the corners shrink, square at 0.
     */
    val pill: Shape get() = RoundedCornerShape(percent = (50 * scale).roundToInt().coerceIn(0, 50))
}

/**
 * A continuous corner of [radius] as designed at the default corner size, drawn at the person's
 * (see [Corners]). [scaled] false keeps it as given, for pictures of other things, such as the
 * sample apps on the Playground or a phone's own frame.
 */
class SquircleShape(radius: Dp, scaled: Boolean = true) : Shape {
    internal val radius: Dp = if (scaled) Corners.of(radius) else radius

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(squirclePath(size, with(density) { radius.toPx() }))

    override fun equals(other: Any?) = other is SquircleShape && other.radius == radius

    override fun hashCode() = radius.hashCode()

    override fun toString() = "SquircleShape($radius)"
}

/**
 * Continuous corners of their own sizes, given from the start edge so they turn round with the
 * layout: one end of a pair rounded as one, square where it meets the other. [scaled] as for
 * [SquircleShape].
 */
class CornerSquircle(topStart: Dp, topEnd: Dp, bottomEnd: Dp, bottomStart: Dp, scaled: Boolean = true) : Shape {
    private val corners = listOf(topStart, topEnd, bottomEnd, bottomStart).map { if (scaled) Corners.of(it) else it }

    /** The corners in pixels, clockwise from the top left as drawn in [layoutDirection]. */
    internal fun radii(layoutDirection: LayoutDirection, density: Density): FloatArray {
        val (ts, te, be, bs) = corners.map { with(density) { it.toPx() } }
        return if (layoutDirection == LayoutDirection.Ltr) floatArrayOf(ts, te, be, bs) else floatArrayOf(te, ts, bs, be)
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = radii(layoutDirection, density)
        return Outline.Generic(squirclePath(size, r[0], r[1], r[2], r[3]))
    }

    override fun equals(other: Any?) = other is CornerSquircle && other.corners == corners

    override fun hashCode() = corners.hashCode()

    override fun toString() = "CornerSquircle($corners)"
}

/**
 * The corner radii, in pixels and clockwise from the top left, that [shape] has at [size]; null
 * for a shape not made of corners. A circular corner is given as a continuous one of the same
 * radius, near enough for something in flight.
 */
fun cornerRadii(shape: Shape, size: Size, layoutDirection: LayoutDirection, density: Density): FloatArray? = when (shape) {
    is SquircleShape -> with(density) { shape.radius.toPx() }.let { floatArrayOf(it, it, it, it) }
    is CornerSquircle -> shape.radii(layoutDirection, density)
    is androidx.compose.foundation.shape.CornerBasedShape -> {
        val ts = shape.topStart.toPx(size, density)
        val te = shape.topEnd.toPx(size, density)
        val be = shape.bottomEnd.toPx(size, density)
        val bs = shape.bottomStart.toPx(size, density)
        if (layoutDirection == LayoutDirection.Ltr) floatArrayOf(ts, te, be, bs) else floatArrayOf(te, ts, bs, be)
    }
    else -> if (shape == androidx.compose.ui.graphics.RectangleShape) FloatArray(4) else null
}

fun squirclePath(size: Size, requested: Float): Path = squirclePath(size, requested, requested, requested, requested)

/** A continuous-cornered rectangle with each corner its own, clockwise from the top left. */
fun squirclePath(size: Size, topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float): Path {
    val w = size.width
    val h = size.height
    val most = minOf(w, h) / 2f / A
    fun fit(r: Float) = minOf(r, most).coerceAtLeast(0f)
    val tl = fit(topLeft)
    val tr = fit(topRight)
    val br = fit(bottomRight)
    val bl = fit(bottomLeft)
    return Path().apply {
        moveTo(A * tl, 0f)
        lineTo(w - A * tr, 0f)
        cubicTo(w - B * tr, 0f, w - C * tr, 0f, w - D * tr, E * tr)
        cubicTo(w - G * tr, F * tr, w - F * tr, G * tr, w - E * tr, D * tr)
        cubicTo(w, C * tr, w, B * tr, w, A * tr)
        lineTo(w, h - A * br)
        cubicTo(w, h - B * br, w, h - C * br, w - E * br, h - D * br)
        cubicTo(w - F * br, h - G * br, w - G * br, h - F * br, w - D * br, h - E * br)
        cubicTo(w - C * br, h, w - B * br, h, w - A * br, h)
        lineTo(A * bl, h)
        cubicTo(B * bl, h, C * bl, h, D * bl, h - E * bl)
        cubicTo(G * bl, h - F * bl, F * bl, h - G * bl, E * bl, h - D * bl)
        cubicTo(0f, h - C * bl, 0f, h - B * bl, 0f, h - A * bl)
        lineTo(0f, A * tl)
        cubicTo(0f, B * tl, 0f, C * tl, E * tl, D * tl)
        cubicTo(F * tl, G * tl, G * tl, F * tl, D * tl, E * tl)
        cubicTo(C * tl, 0f, B * tl, 0f, A * tl, 0f)
        close()
    }
}
