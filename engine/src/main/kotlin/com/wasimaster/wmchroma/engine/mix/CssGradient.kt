package com.wasimaster.wmchroma.engine.mix

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.engine.platform.toDegrees
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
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
 *
 * [ease] gives the gap to the next stop a curve instead. A hint can only make one colour give way
 * sooner than the other, so a gap has one or the other: while it is eased its hint is set aside,
 * kept but not used. Null is linear.
 */
data class GradientStop(val colour: Colour, val at: Double, val hint: Double? = null, val ease: Ease? = null)

/**
 * A CSS gradient as CSS Images 4 defines it: linear, radial or conic, plain or repeating, with
 * the stops, hints and interpolation space CSS Color 4 allows. [colourAt] and [positionAt]
 * follow the specification's geometry, so the picture the app draws is the one a browser draws.
 *
 * For a repeating gradient the stops are squeezed into the first [repeatSize] of the line and
 * that tile repeats, which is what a repeating CSS gradient with stops ending short of 100% does.
 *
 * CSS has no easing between stops, so a gradient with an [eased] gap is drawn and written from
 * [plain], the same picture in ordinary sRGB stops. One with none is untouched by any of that.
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

    /** Whether any gap has a curve of its own. */
    val eased: Boolean = (0 until sorted.lastIndex).any { sorted[it].ease != null && sorted[it + 1].at - sorted[it].at > 1e-9 }

    /** Whether a stop is outside sRGB. */
    private val wide get() = sorted.any { !it.colour.inGamut(Gamut.SRGB) }

    /**
     * This gradient in plain sRGB stops, with no easing, hints or other space: what an [eased]
     * gradient is drawn, saved as a picture and written as code from, so they all agree. Every
     * colour is mapped into sRGB, as the app shows it. Made when first asked for, as it takes a
     * few milliseconds: ask for it off the main thread.
     */
    val plain: CssGradient by lazy { baked(fit = true) }

    private fun baked(fit: Boolean) = copy(space = Space.SRGB, path = HuePath.SHORTER, stops = EaseBake.stops(sorted, space, path, fit, ::across))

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
        val gap = pos(k + 1) - pos(k)
        return across(k, if (gap < 1e-9) 1.0 else (x - pos(k)) / gap)
    }

    /** The colour [t] of the way from stop [k] to the next, by the gap's curve or else its hint. */
    private fun across(k: Int, t: Double): Colour {
        val a = sorted[k]; val b = sorted[k + 1]
        var u = t
        val ease = a.ease
        // A hint at h makes u = h the half-way point: u' = u^(log 0.5 / log h), as CSS specifies.
        val h = a.hint
        if (ease != null) u = ease.curve.at(t)
        else if (h != null && h > 0.0 && h < 1.0 && abs(h - 0.5) > 1e-6) u = u.pow(ln(0.5) / ln(h))
        return Mix.lerp(a.colour, b.colour, u, space, path)
    }

    /**
     * With a stop added [at] of the way along, in the colour already there. Inside an eased gap
     * the curve is cut in two at that point, so the picture stays as it was, or close to it for an
     * extreme custom curve: halves that match it exactly can need handles outside 0 to 1.
     */
    fun withStop(at: Double): CssGradient {
        val added = GradientStop(copy(repeating = false).colourAt(at), at)
        val order = stops.indices.sortedBy { stops[it].at }
        val k = (0 until order.lastIndex).lastOrNull { stops[order[it]].at <= at && at < stops[order[it + 1]].at }
        val from = if (k == null) null else order[k]
        val ease = from?.let { stops[it].ease }
        if (k == null || from == null || ease == null) return copy(stops = stops + added)
        val start = stops[from].at
        val u = (at - start) / (stops[order[k + 1]].at - start)
        // Right on the stop the whole gap is after the new one, and so is its curve.
        if (u < 1e-6) return copy(stops = stops.mapIndexed { i, s -> if (i == from) s.copy(ease = null) else s } + added.copy(ease = ease))
        val (before, after) = ease.curve.split(u)
        return copy(stops = stops.mapIndexed { i, s -> if (i == from) s.copy(ease = Ease(EaseKind.CUSTOM, before)) else s } + added.copy(ease = Ease(EaseKind.CUSTOM, after)))
    }

    /** For a repeating gradient, [t] folded back into the first tile; otherwise [t] itself. */
    private fun wrap(t: Double): Double {
        if (!repeating || sorted.size < 2) return t
        val first = pos(0); val period = pos(sorted.lastIndex) - first
        return if (period > 1e-6) first + ((t - first) % period + period) % period else t
    }

    /** How much of the line one tile of a repeating gradient takes, or null when it does not repeat. */
    val tile: Double? get() = if (!repeating || sorted.size < 2) null else (pos(sorted.lastIndex) - pos(0)).takeIf { it > 1e-6 }

    /**
     * The stops of [plain] where they fall on the line from 0 to [to], for formats that take a
     * plain list. A repeating gradient's tiles are written out one after another, cut off at both
     * ends; [to] = [tile] gives one tile to be repeated. Too many tiles to write out are sampled.
     */
    fun line(to: Double = 1.0): List<GradientStop> {
        val period = tile ?: return plain.stops
        val tileStops = plain.stops.map { it.copy(at = it.at * scale) }
        val from = tileStops.first().at
        val first = floor(-from / period).toInt()
        val last = ceil((to - from) / period).toInt()
        if ((last - first) * tileStops.size > LINE_MOST) return (0..LINE_MOST / 2).map { i -> (to * 2 * i / LINE_MOST).let { GradientStop(plain.colourAt(it), it) } }
        val out = ArrayList<GradientStop>()
        fun add(c: Colour, at: Double) {
            val before = out.lastOrNull()
            if (before == null || abs(before.at - at) > 1e-9 || before.colour != c) out += GradientStop(c, at)
        }
        for (n in first..last) for (i in 0 until tileStops.lastIndex) {
            val a = tileStops[i].at + n * period
            val b = tileStops[i + 1].at + n * period
            if (b - a < 1e-9 || b <= 1e-9 || a >= to - 1e-9) continue
            fun at(x: Double) = Mix.lerp(tileStops[i].colour, tileStops[i + 1].colour, (x - a) / (b - a), Space.SRGB)
            add(if (a < 0.0) at(0.0) else tileStops[i].colour, max(a, 0.0))
            add(if (b > to) at(to) else tileStops[i + 1].colour, min(b, to))
        }
        return out
    }

    /** Where the pixel at ([x], [y]) in a [w] by [h] box falls on the gradient line. */
    fun positionAt(x: Double, y: Double, w: Double, h: Double): Double {
        val px = cx * w; val py = cy * h
        return when (kind) {
            GradientKind.LINEAR -> {
                // The gradient line runs through the centre at the angle; its length makes the
                // corners land exactly on 0 and 1.
                val a = toRadians(angle)
                val len = abs(w * sin(a)) + abs(h * cos(a))
                val dx = x - w / 2; val dy = y - h / 2
                (dx * sin(a) - dy * cos(a)) / len + 0.5
            }
            GradientKind.RADIAL -> {
                val (rx, ry) = radii(w, h, px, py)
                hypot((x - px) / rx, (y - py) / ry)
            }
            GradientKind.CONIC -> {
                val deg = toDegrees(atan2(x - px, -(y - py)))
                (((deg - angle) % 360 + 360) % 360) / 360
            }
        }
    }

    /** How far a radial gradient reaches across and down in a [w] by [h] box. */
    fun radii(w: Double, h: Double): Pair<Double, Double> = radii(w, h, cx * w, cy * h)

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
        // Every colour of a repeating gradient is in its first tile: a longer table keeps the curve in it smooth.
        if (eased) return plain.render(w, h, (lutSize / scale).toInt())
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

    private fun f(v: Double) = fixed(v, 1).removeSuffix(".0")

    /** A stop's colour as CSS: hex while it fits sRGB, so the gradient stays "legacy"; oklch() past it. */
    private fun cssColour(c: Colour) = if (c.alpha >= 0.999 && c.inGamut(Gamut.SRGB)) Formats.Hex.write(c) else Formats.Oklch.write(c)

    private val legacy get() = sorted.all { it.colour.alpha >= 0.999 && it.colour.inGamut(Gamut.SRGB) }

    /**
     * Whether the gradient needs "in <space>": always unless it mixes in sRGB, the default for
     * hex colours. A stop outside sRGB is written as oklch(), whose default would be OKLab, so
     * then sRGB is named too.
     */
    val namesSpace: Boolean get() = if (eased) wide else space != Space.SRGB || path != HuePath.SHORTER || !legacy

    private fun head(): String = head(
        if (namesSpace) "in ${space.id}" + (if (space.hueIndex >= 0 && path != HuePath.SHORTER) " ${path.name.lowercase()} hue" else "") else "",
    )

    private fun head(interp: String): String {
        val fn = (if (repeating) "repeating-" else "") + kind.css + "-gradient("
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
    fun cssImage(): String = if (eased) easedImage(if (wide) baked(fit = false) else plain) else "${head()}, ${stopsCss()})"

    /**
     * An eased gradient as a CSS image, from its plain stops [g]. Hex carries their opacity too,
     * and browsers mix hex in sRGB with premultiplied alpha, so no space is named. A colour
     * outside sRGB is written as oklch(), whose default would be OKLab, so then sRGB is.
     */
    private fun easedImage(g: CssGradient): String {
        val fits = g.stops.map { it.colour.inGamut(Gamut.SRGB) }
        val list = g.stops.mapIndexed { i, s -> "${if (fits[i]) Formats.Hex.write(s.colour) else Formats.Oklch.write(s.colour)} ${num(s.at * scale * 100, 3)}%" }
        return "${head(if (fits.all { it }) "" else "in ${Space.SRGB.id}")}, ${list.joinToString(", ")})"
    }

    /**
     * A `background` declaration. When the gradient names a space, a line of 16 sampled hex
     * stops goes first, so browsers without CSS Color 4 interpolation still show it. An eased
     * one needs a first line only for colours outside sRGB.
     */
    fun css(property: String = "background"): String {
        if (eased) return (if (wide) "$property: ${easedImage(plain)};\n" else "") + "$property: ${cssImage()};\n"
        val main = "$property: ${cssImage()};"
        if (!namesSpace) return main + "\n"
        val plain = copy(space = Space.SRGB, path = HuePath.SHORTER, repeating = false, stops = samples(16).mapIndexed { i, c -> GradientStop(c.mapped(Gamut.SRGB), i / 15.0) })
        val fallback = if (repeating) null else "$property: ${plain.cssImage()};"
        return listOfNotNull(fallback, main).joinToString("\n") + "\n"
    }

    /** The same image as a Tailwind arbitrary value, spaces turned into underscores as Tailwind wants. */
    fun tailwind(): String = "bg-[${cssImage().replace(", ", ",").replace(' ', '_')}]"

    private companion object {
        /** The longest list [line] writes out. */
        const val LINE_MOST = 1024
    }
}
