package com.wasimaster.wmchroma.engine.mix

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class GradientKind(val css: String) { LINEAR("linear"), RADIAL("radial"), CONIC("conic") }

enum class RadialShape(val css: String) { CIRCLE("circle"), ELLIPSE("ellipse") }

enum class RadialSize(val css: String) {
    CLOSEST_SIDE("closest-side"), CLOSEST_CORNER("closest-corner"), FARTHEST_SIDE("farthest-side"), FARTHEST_CORNER("farthest-corner")
}

/**
 * One colour stop: where it sits, from 0 to 1 along the gradient, and an optional colour hint,
 * the point between this stop and the next where the two are mixed half and half, as a share
 * of the gap (CSS's transition hint). Null means the middle, CSS's default.
 */
data class GradientStop(val colour: Colour, val at: Double, val hint: Double? = null)

/**
 * A CSS gradient as CSS Images 4 defines it: linear, radial or conic, plain or repeating, with
 * the stops, hints and interpolation space CSS Color 4 allows. [colourAt] and [positionAt]
 * follow the specification's geometry, so the picture the app draws is the one a browser draws.
 *
 * For a repeating gradient the stops are squeezed into the first [repeatSize] of the line and
 * that tile repeats, which is what a repeating CSS gradient with stops ending short of 100% does.
 */
data class CssGradient(
    val stops: List<GradientStop>,
    val kind: GradientKind = GradientKind.LINEAR,
    val repeating: Boolean = false,
    val repeatSize: Double = 0.25,
    /** Degrees, CSS's way: 0 points up, 90 to the right. For conic, where the circle starts. */
    val angle: Double = 90.0,
    val shape: RadialShape = RadialShape.ELLIPSE,
    val size: RadialSize = RadialSize.FARTHEST_CORNER,
    /** The centre of a radial or conic gradient, as shares of the width and height. */
    val cx: Double = 0.5,
    val cy: Double = 0.5,
    /** Where the colours are mixed. sRGB is what browsers use for hex and rgb() colours. */
    val space: Space = Space.SRGB,
    val path: HuePath = HuePath.SHORTER,
) {
    private val sorted = stops.sortedBy { it.at }
    private val scale = if (repeating) repeatSize.coerceIn(0.02, 1.0) else 1.0

    /** Where each stop sits on the gradient line once repeating has squeezed it. */
    private fun pos(i: Int) = sorted[i].at * scale

    /** The colour at [t] along the gradient line, 0 at its start and 1 at its end. */
    fun colourAt(t: Double): Colour {
        require(sorted.isNotEmpty())
        if (sorted.size == 1) return sorted[0].colour
        val x = wrap(t)
        if (x <= pos(0)) return sorted[0].colour
        if (x >= pos(sorted.lastIndex)) return sorted.last().colour
        val k = (0 until sorted.lastIndex).last { pos(it) <= x }
        val a = sorted[k]; val b = sorted[k + 1]
        val gap = pos(k + 1) - pos(k)
        var u = if (gap < 1e-9) 1.0 else (x - pos(k)) / gap
        // A hint at h makes u = h the half-way point: u' = u^(log 0.5 / log h), as CSS specifies.
        val h = a.hint
        if (h != null && h > 0.0 && h < 1.0 && abs(h - 0.5) > 1e-6) u = u.pow(ln(0.5) / ln(h))
        return Mix.lerp(a.colour, b.colour, u, space, path)
    }

    /** For a repeating gradient, [t] folded back into the first tile; otherwise [t] itself. */
    private fun wrap(t: Double): Double {
        if (!repeating || sorted.size < 2) return t
        val first = pos(0); val period = pos(sorted.lastIndex) - first
        return if (period > 1e-6) first + ((t - first) % period + period) % period else t
    }

    /** Where the pixel at ([x], [y]) in a [w] by [h] box falls on the gradient line. */
    fun positionAt(x: Double, y: Double, w: Double, h: Double): Double {
        val px = cx * w; val py = cy * h
        return when (kind) {
            GradientKind.LINEAR -> {
                // The gradient line runs through the centre at the angle; its length makes the
                // corners land exactly on 0 and 1.
                val a = Math.toRadians(angle)
                val len = abs(w * sin(a)) + abs(h * cos(a))
                val dx = x - w / 2; val dy = y - h / 2
                (dx * sin(a) - dy * cos(a)) / len + 0.5
            }
            GradientKind.RADIAL -> {
                val (rx, ry) = radii(w, h, px, py)
                hypot((x - px) / rx, (y - py) / ry)
            }
            GradientKind.CONIC -> {
                val deg = Math.toDegrees(atan2(x - px, -(y - py)))
                (((deg - angle) % 360 + 360) % 360) / 360
            }
        }
    }

    /** The ending shape's radii, by CSS's sizing keywords. */
    private fun radii(w: Double, h: Double, px: Double, py: Double): Pair<Double, Double> {
        val sx = listOf(px, w - px).map { abs(it) }
        val sy = listOf(py, h - py).map { abs(it) }
        val corners = listOf(hypot(px, py), hypot(w - px, py), hypot(px, h - py), hypot(w - px, h - py))
        val e = 1e-6
        return when (shape) {
            RadialShape.CIRCLE -> {
                val r = when (size) {
                    RadialSize.CLOSEST_SIDE -> min(sx.min(), sy.min())
                    RadialSize.FARTHEST_SIDE -> max(sx.max(), sy.max())
                    RadialSize.CLOSEST_CORNER -> corners.min()
                    RadialSize.FARTHEST_CORNER -> corners.max()
                }.coerceAtLeast(e)
                r to r
            }
            RadialShape.ELLIPSE -> when (size) {
                RadialSize.CLOSEST_SIDE -> sx.min().coerceAtLeast(e) to sy.min().coerceAtLeast(e)
                RadialSize.FARTHEST_SIDE -> sx.max().coerceAtLeast(e) to sy.max().coerceAtLeast(e)
                // Through the corner, with the aspect the matching side keyword would give.
                RadialSize.CLOSEST_CORNER -> through(sx.min(), sy.min())
                RadialSize.FARTHEST_CORNER -> through(sx.max(), sy.max())
            }
        }
    }

    private fun through(sx: Double, sy: Double): Pair<Double, Double> {
        val k = sqrt(2.0)
        return (sx * k).coerceAtLeast(1e-6) to (sy * k).coerceAtLeast(1e-6)
    }

    /** The gradient drawn into a [w] by [h] box, row by row, as sRGB ARGB pixels. */
    fun render(w: Int, h: Int, lutSize: Int = 1024): IntArray {
        val lut = IntArray(lutSize) { colourAt(it / (lutSize - 1.0)).toArgb() }
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val t = wrap(positionAt(x + 0.5, y + 0.5, w.toDouble(), h.toDouble())).coerceIn(0.0, 1.0)
            out[y * w + x] = lut[(t * (lutSize - 1) + 0.5).toInt()]
        }
        return out
    }

    /** [n] colours evenly along the line from 0 to 1, for formats that only take plain stops. */
    fun samples(n: Int): List<Colour> = (0 until n).map { colourAt(if (n == 1) 0.0 else it / (n - 1.0)) }

    // ---- CSS ----

    private fun f(v: Double) = "%.1f".format(Locale.ROOT, v).removeSuffix(".0")

    /** A stop's colour as CSS: hex while it fits sRGB, so the gradient stays "legacy"; oklch() past it. */
    private fun cssColour(c: Colour) = if (c.alpha >= 0.999 && c.inGamut(Gamut.SRGB)) Formats.Hex.write(c) else Formats.Oklch.write(c)

    private val legacy get() = sorted.all { it.colour.alpha >= 0.999 && it.colour.inGamut(Gamut.SRGB) }

    /**
     * Whether the gradient needs "in <space>": always unless it mixes in sRGB, the default for
     * hex colours. A stop outside sRGB is written as oklch(), whose default would be OKLab, so
     * then sRGB is named too.
     */
    val namesSpace: Boolean get() = space != Space.SRGB || path != HuePath.SHORTER || !legacy

    private fun head(): String {
        val fn = (if (repeating) "repeating-" else "") + kind.css + "-gradient("
        val interp = if (namesSpace) "in ${space.id}" + (if (space.hueIndex >= 0 && path != HuePath.SHORTER) " ${path.name.lowercase(Locale.ROOT)} hue" else "") else ""
        val geometry = when (kind) {
            GradientKind.LINEAR -> "${f(angle)}deg"
            GradientKind.RADIAL -> "${shape.css} ${size.css} at ${f(cx * 100)}% ${f(cy * 100)}%"
            GradientKind.CONIC -> "from ${f(angle)}deg at ${f(cx * 100)}% ${f(cy * 100)}%"
        }
        return fn + listOf(geometry, interp).filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun stopsCss(): String = buildList {
        sorted.forEachIndexed { i, s ->
            add("${cssColour(s.colour)} ${f(pos(i) * 100)}%")
            val h = s.hint
            if (h != null && i < sorted.lastIndex && abs(h - 0.5) > 1e-6) add("${f((pos(i) + h * (pos(i + 1) - pos(i))) * 100)}%")
        }
    }.joinToString(", ")

    /** The gradient as a CSS image, such as `linear-gradient(90deg, #ff0000 0%, #0000ff 100%)`. */
    fun cssImage(): String = "${head()}, ${stopsCss()})"

    /**
     * A `background` declaration. When the gradient names a space, a line of 16 sampled hex
     * stops goes first, so browsers without CSS Color 4 interpolation still show it.
     */
    fun css(property: String = "background"): String {
        val main = "$property: ${cssImage()};"
        if (!namesSpace) return main + "\n"
        val plain = copy(space = Space.SRGB, path = HuePath.SHORTER, repeating = false, stops = samples(16).mapIndexed { i, c -> GradientStop(c.mapped(Gamut.SRGB), i / 15.0) })
        val fallback = if (repeating) null else "$property: ${plain.cssImage()};"
        return listOfNotNull(fallback, main).joinToString("\n") + "\n"
    }

    /** The same image as a Tailwind arbitrary value, spaces turned into underscores as Tailwind wants. */
    fun tailwind(): String = "bg-[${cssImage().replace(", ", ",").replace(' ', '_')}]"
}
