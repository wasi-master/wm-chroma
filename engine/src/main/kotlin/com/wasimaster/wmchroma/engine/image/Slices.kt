package com.wasimaster.wmchroma.engine.image

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.cos
import kotlin.math.sin

/**
 * The three flat cuts through an LCH space, each holding one coordinate still and spreading the
 * other two over a graph. Together they are the gamut seen from its three sides: stack every
 * [HUE] cut and the gamut is a range of hills, and the other two are cuts through those hills
 * level and upright.
 *
 * A cut maps (u, v), both 0 to 1 with v = 0 at the top, to a colour. The coordinates are indexed
 * as the spaces order them: lightness 0, chroma 1, hue 2.
 */
enum class Slice(val id: String, val across: Int, val up: Int, val fixed: Int) {
    /** Lightness across, chroma up, at one hue: the peak a hue's colours make. */
    HUE("lc", 0, 1, 2),

    /** Hue across, chroma up, at one lightness: how vivid each hue can be when this light. */
    LIGHTNESS("hc", 2, 1, 0),

    /** Hue across, lightness up, at one chroma: which hues can be this vivid, and how light. */
    CHROMA("hl", 2, 0, 1),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: HUE
    }
}

/**
 * The cuts' sums: the colour at a point, the point of a colour, where a gamut ends on a cut, and
 * a picture of one for a phone whose GPU cannot draw it. All for OKLCH or CIE LCH; any other
 * space is read as OKLCH.
 */
object Slices {
    /** How far in linear light a colour may be past a gamut and still count as on its edge. */
    private const val EPS = 1e-7

    /** Chroma no gamut here reaches, where the search for the most chroma starts. */
    private const val OK_LIMIT = 0.6
    private const val LCH_LIMIT = 300.0

    /** The space the graphs are in: CIE LCH when asked for, otherwise OKLCH. */
    fun spaceOf(space: Space): Space = if (space == Space.LCH) Space.LCH else Space.OKLCH

    /** Lightness at white: 1 in OKLCH, 100 in CIE LCH. */
    fun lightnessMax(space: Space): Double = if (space == Space.LCH) 100.0 else 1.0

    /**
     * The chroma the graphs run to: enough for Display P3 with a little over, or for Rec. 2020
     * when its outline is shown. The same for every cut, so they line up with one another.
     */
    fun span(space: Space, rec2020: Boolean): Double = when {
        space == Space.LCH -> if (rec2020) 200.0 else 150.0
        else -> if (rec2020) 0.47 else 0.37
    }

    /** The range of coordinate [i] (lightness, chroma, hue) on a graph. */
    private fun size(space: Space, i: Int, span: Double): Double = when (i) {
        0 -> lightnessMax(space)
        1 -> span
        else -> 360.0
    }

    /** The colour at ([u], [v]) of [slice], whose third coordinate is [fixed]. */
    fun colourAt(slice: Slice, space: Space, u: Double, v: Double, fixed: Double, span: Double, alpha: Double = 1.0): Colour {
        val k = DoubleArray(3)
        k[slice.across] = u * size(space, slice.across, span)
        k[slice.up] = (1 - v) * size(space, slice.up, span)
        k[slice.fixed] = fixed
        return Colour(spaceOf(space), k[0], k[1], k[2], alpha)
    }

    /** [c] as lightness, chroma and hue in [space], a grey taking [fallbackHue]. */
    fun lch(c: Colour, space: Space, fallbackHue: Double): DoubleArray {
        val s = c.to(spaceOf(space))
        val h = (if (s.c3.isNaN()) fallbackHue else s.c3).let { if (it.isNaN()) 0.0 else it }
        // A hue of 360 stays at the graph's right side, where a slider at its end left it.
        return doubleArrayOf(s.c1, s.c2, if (h in 0.0..360.0) h else normHue(h))
    }

    /** The coordinate [slice] holds still for [c]. */
    fun fixedOf(slice: Slice, space: Space, c: Colour, fallbackHue: Double): Double = lch(c, space, fallbackHue)[slice.fixed]

    /**
     * Where [c] sits on [slice], as (u, v). Not held to the graph: a colour with more chroma than
     * [span] lands above the top.
     */
    fun position(slice: Slice, space: Space, c: Colour, span: Double, fallbackHue: Double): Pair<Double, Double> {
        val k = lch(c, space, fallbackHue)
        return k[slice.across] / size(space, slice.across, span) to 1 - k[slice.up] / size(space, slice.up, span)
    }

    /** The most chroma [g] shows at lightness [l] (in [space]'s own units) and the hue whose vector is ([cosH], [sinH]). */
    fun maxChroma(space: Space, l: Double, cosH: Double, sinH: Double, g: Gamut): Double =
        if (space == Space.LCH) Fast.lchMaxChroma(l, cosH, sinH, g, LCH_LIMIT, 1e-9) else Fast.okMaxChroma(l, cosH, sinH, g, OK_LIMIT)

    fun maxChroma(space: Space, l: Double, hue: Double, g: Gamut): Double {
        val r = toRadians(hue)
        return maxChroma(space, l, cos(r), sin(r), g)
    }

    /** The colour (l, c, hue vector) in [g]'s linear light, into [out]. */
    private fun linear(space: Space, l: Double, c: Double, cosH: Double, sinH: Double, g: Gamut, out: DoubleArray) {
        val p: Double; val q: Double; val r: Double
        val m: DoubleArray
        if (space == Space.LCH) {
            val f1 = (l + 16) / 116
            p = Fast.labInv(f1 + c * cosH / 500) * Convert.D50_WHITE[0]
            q = (if (l > Convert.KAPPA * Convert.EPS_LAB) f1 * f1 * f1 else l / Convert.KAPPA) * Convert.D50_WHITE[1]
            r = Fast.labInv(f1 - c * sinH / 200) * Convert.D50_WHITE[2]
            m = Fast.D50[g.ordinal]
        } else {
            val k = Convert.OKLAB_TO_LMS
            val a = c * cosH; val b = c * sinH
            val x = l * k[0] + a * k[1] + b * k[2]
            val y = l * k[3] + a * k[4] + b * k[5]
            val z = l * k[6] + a * k[7] + b * k[8]
            p = x * x * x; q = y * y * y; r = z * z * z
            m = Fast.LMS[g.ordinal]
        }
        out[0] = m[0] * p + m[1] * q + m[2] * r
        out[1] = m[3] * p + m[4] * q + m[5] * r
        out[2] = m[6] * p + m[7] * q + m[8] * r
    }

    /** How far past [g] the colour is, in linear light: nil or less inside it, by its nearest margin. */
    private fun excess(space: Space, l: Double, c: Double, cosH: Double, sinH: Double, g: Gamut, scratch: DoubleArray): Double {
        linear(space, l, c, cosH, sinH, g, scratch)
        var e = -1.0
        for (i in 0..2) {
            val v = scratch[i]
            e = maxOf(e, -v, v - 1)
        }
        return e
    }

    /** Lightnesses tried, evenly from black to white, before the ends of the stretch are searched for. */
    private const val RANGE_STEPS = 24

    /**
     * The stretch of lightness, in [space]'s own units, that [g] shows at chroma [c] and the hue
     * whose vector is ([cosH], [sinH]): its low and high ends into [out]. False when the hue is
     * never that vivid in [g].
     *
     * A hue's colours make one peak, so the lightnesses that reach a chroma are one stretch.
     * Lightness is tried at even steps; where a step lands inside the gamut, the ends are
     * searched for between the inside steps and their outside neighbours. A stretch narrower
     * than a step lies between two of them, where the colour comes nearest the gamut, so each
     * such dip is searched, the lightest first. Not simply the deepest: near black every
     * channel is small, and a dark colour far outside the gamut is past it by less, in linear
     * light, than a light one that is nearly in.
     */
    fun lightnessRange(space: Space, c: Double, cosH: Double, sinH: Double, g: Gamut, out: DoubleArray): Boolean {
        val top = lightnessMax(space)
        if (c <= 0.0) { out[0] = 0.0; out[1] = top; return true }
        val t = DoubleArray(3)
        val n = RANGE_STEPS
        val e = DoubleArray(n + 1) { excess(space, top * it / n, c, cosH, sinH, g, t) }
        var high = n
        while (high >= 0 && e[high] > EPS) high--
        if (high >= 0) {
            var low = high
            while (low > 0 && e[low - 1] <= EPS) low--
            out[0] = if (low == 0) 0.0 else gamutEnd(space, c, cosH, sinH, g, top * low / n, top * (low - 1) / n, t)
            out[1] = if (high == n) top else gamutEnd(space, c, cosH, sinH, g, top * high / n, top * (high + 1) / n, t)
            return true
        }
        for (i in n - 1 downTo 1) {
            if (e[i] > e[i - 1] || e[i] > e[i + 1]) continue
            var lo = top * (i - 1) / n
            var hi = top * (i + 1) / n
            repeat(12) {
                val a = lo + (hi - lo) / 3
                val b = hi - (hi - lo) / 3
                if (excess(space, a, c, cosH, sinH, g, t) < excess(space, b, c, cosH, sinH, g, t)) hi = b else lo = a
            }
            val mid = (lo + hi) / 2
            if (excess(space, mid, c, cosH, sinH, g, t) > EPS) continue
            out[0] = gamutEnd(space, c, cosH, sinH, g, mid, top * (i - 1) / n, t)
            out[1] = gamutEnd(space, c, cosH, sinH, g, mid, top * (i + 1) / n, t)
            return true
        }
        return false
    }

    /** Where [g] ends between lightness [inside], which it shows at this chroma and hue, and [outside], which it does not: the last it shows. */
    private fun gamutEnd(space: Space, c: Double, cosH: Double, sinH: Double, g: Gamut, inside: Double, outside: Double, scratch: DoubleArray): Double {
        var a = inside
        var b = outside
        repeat(18) {
            val m = (a + b) / 2
            if (excess(space, m, c, cosH, sinH, g, scratch) <= EPS) a = m else b = m
        }
        return a
    }

    /**
     * Where a gamut ends on a cut: for each column, spread evenly across, the v of its upper
     * limit in [top] and of its lower limit in [bottom]. A column the gamut has nothing in holds
     * NaN in both. Only the [Slice.CHROMA] cut has a lower limit of its own or empty columns;
     * on the others the gamut stands on the graph's floor.
     */
    class Edge(val top: DoubleArray, val bottom: DoubleArray) {
        val columns: Int get() = top.size
    }

    /** The edge of [g] on [slice] at [fixed], in [columns] columns. */
    fun edge(slice: Slice, space: Space, fixed: Double, g: Gamut, span: Double, columns: Int): Edge {
        val top = DoubleArray(columns)
        val bottom = DoubleArray(columns)
        val lMax = lightnessMax(space)
        val fixedRad = toRadians(fixed)
        Fast.rows(columns, columns * 64) { from, to ->
            val range = DoubleArray(2)
            for (i in from until to) {
                val u = if (columns == 1) 0.0 else i.toDouble() / (columns - 1)
                when (slice) {
                    Slice.HUE -> {
                        top[i] = 1 - maxChroma(space, u * lMax, cos(fixedRad), sin(fixedRad), g) / span
                        bottom[i] = 1.0
                    }
                    Slice.LIGHTNESS -> {
                        val r = toRadians(u * 360)
                        top[i] = 1 - maxChroma(space, fixed, cos(r), sin(r), g) / span
                        bottom[i] = 1.0
                    }
                    Slice.CHROMA -> {
                        val r = toRadians(u * 360)
                        if (lightnessRange(space, fixed, cos(r), sin(r), g, range)) {
                            top[i] = 1 - range[1] / lMax
                            bottom[i] = 1 - range[0] / lMax
                        } else {
                            top[i] = Double.NaN
                            bottom[i] = Double.NaN
                        }
                    }
                }
            }
        }
        return Edge(top, bottom)
    }

    /**
     * The colour a finger at ([u], [v]) picks on [slice]: the one there, or where [g] cannot show
     * that, the nearest it can straight up or down. A finger stays inside what the screen shows,
     * as on the planes, and slides along the edge.
     *
     * On the [Slice.CHROMA] cut a hue may have nothing this vivid at any lightness; the finger
     * then picks at the nearest hue across that has. Where no hue has (the chroma came from a
     * wider gamut than the screen's), the chroma gives way.
     */
    fun pick(slice: Slice, space: Space, u: Double, v: Double, fixed: Double, g: Gamut, span: Double, alpha: Double = 1.0): Colour {
        val sp = spaceOf(space)
        val lMax = lightnessMax(sp)
        val cu = u.coerceIn(0.0, 1.0)
        val cv = v.coerceIn(0.0, 1.0)
        return when (slice) {
            Slice.HUE -> {
                val l = cu * lMax
                Colour(sp, l, minOf((1 - cv) * span, maxChroma(sp, l, fixed, g)), fixed, alpha)
            }
            Slice.LIGHTNESS -> {
                val h = cu * 360
                Colour(sp, fixed, minOf((1 - cv) * span, maxChroma(sp, fixed, h, g)), h, alpha)
            }
            Slice.CHROMA -> {
                val l = (1 - cv) * lMax
                val range = DoubleArray(2)
                // The nearest hue across with something to pick, a degree at a time.
                for (k in 0..360) {
                    for (side in intArrayOf(1, -1)) {
                        if (k == 0 && side < 0) continue
                        val at = cu + side * k / 360.0
                        if (at < 0.0 || at > 1.0) continue
                        val r = toRadians(at * 360)
                        if (lightnessRange(sp, fixed, cos(r), sin(r), g, range)) {
                            return Colour(sp, l.coerceIn(range[0], range[1]), fixed, at * 360, alpha)
                        }
                    }
                }
                val h = cu * 360
                Colour(sp, l, minOf(fixed, maxChroma(sp, l, h, g)), h, alpha)
            }
        }
    }

    /**
     * A picture of [slice] at [fixed], [w] by [h], as RGBA bytes in [target]'s encoding. Every
     * pixel is opaque: a colour past the gamut is drawn clipped into it, for a caller that cuts
     * the picture to the gamut's [edge] itself, whose pixels at the edge then blend into colour
     * and not into nothing. The first and last pixels' centres sit on the graph's sides.
     */
    fun render(slice: Slice, space: Space, fixed: Double, w: Int, h: Int, target: Gamut, span: Double, out: ByteArray) {
        require(out.size >= w * h * 4)
        val sp = spaceOf(space)
        val lMax = lightnessMax(sp)
        val fixedRad = toRadians(fixed)
        // What holds down a column: its lightness on the hue cut, its hue's vector on the others.
        val colL = DoubleArray(w)
        val colCos = DoubleArray(w)
        val colSin = DoubleArray(w)
        for (x in 0 until w) {
            val u = if (w == 1) 0.0 else x.toDouble() / (w - 1)
            if (slice == Slice.HUE) {
                colL[x] = u * lMax; colCos[x] = cos(fixedRad); colSin[x] = sin(fixedRad)
            } else {
                val r = toRadians(u * 360)
                colL[x] = fixed; colCos[x] = cos(r); colSin[x] = sin(r)
            }
        }
        Fast.rows(h, w * h) { from, to ->
            val lin = DoubleArray(3)
            for (y in from until to) {
                val up = 1 - (if (h == 1) 0.0 else y.toDouble() / (h - 1))
                for (x in 0 until w) {
                    val l = if (slice == Slice.CHROMA) up * lMax else colL[x]
                    val c = if (slice == Slice.CHROMA) fixed else up * span
                    linear(sp, l, c, colCos[x], colSin[x], target, lin)
                    val i = (y * w + x) * 4
                    out[i] = Fast.byte(lin[0], target).toByte()
                    out[i + 1] = Fast.byte(lin[1], target).toByte()
                    out[i + 2] = Fast.byte(lin[2], target).toByte()
                    out[i + 3] = -1
                }
            }
        }
    }

    /**
     * A gamut as a range of hills: hue across in [cols] columns, lightness deep in [rows] rows
     * (black first), and at each crossing the most chroma the gamut has there, as a part of the
     * span in [height]. [argb] is each crossing's colour for a screen: the gamut's own edge, or
     * for a gamut wider than sRGB, sRGB's edge at that hue and lightness, which is the nearest a
     * plain colour gets.
     */
    class Terrain(val cols: Int, val rows: Int, val height: FloatArray, val argb: IntArray)

    fun terrain(space: Space, g: Gamut, span: Double, cols: Int, rows: Int): Terrain {
        val sp = spaceOf(space)
        val lMax = lightnessMax(sp)
        val height = FloatArray(cols * rows)
        val argb = IntArray(cols * rows)
        Fast.rows(rows, cols * rows * 64) { from, to ->
            val lin = DoubleArray(3)
            for (j in from until to) {
                val l = lMax * j / (rows - 1)
                for (i in 0 until cols) {
                    val r = toRadians(360.0 * i / (cols - 1))
                    val cosH = cos(r); val sinH = sin(r)
                    val c = maxChroma(sp, l, cosH, sinH, g)
                    val shown = if (g == Gamut.SRGB) c else minOf(c, maxChroma(sp, l, cosH, sinH, Gamut.SRGB))
                    linear(sp, l, shown, cosH, sinH, Gamut.SRGB, lin)
                    val at = j * cols + i
                    height[at] = (c / span).toFloat()
                    argb[at] = (0xFF shl 24) or (Fast.srgbByte(lin[0]) shl 16) or (Fast.srgbByte(lin[1]) shl 8) or Fast.srgbByte(lin[2])
                }
            }
        }
        return Terrain(cols, rows, height, argb)
    }
}
