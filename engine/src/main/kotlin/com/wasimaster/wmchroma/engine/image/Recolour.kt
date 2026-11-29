package com.wasimaster.wmchroma.engine.image

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.platform.toDegrees
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * How a [Recolour.Plan] is applied, beyond the plan itself. Each control runs from its "off"
 * value, which leaves that part of the result as the plan made it.
 */
data class RecolourOptions(
    /** 0 leaves the photo as it was, 1 gives the palette's colours whole. */
    val strength: Double = 1.0,
    /** Gradient map, duotone and poster: each part keeps the photo's own lightness and takes only the palette's colour. */
    val keepLight: Boolean = false,
    /** Gradient map and duotone: from -1 (more of the palette's dark end) to 1 (more of its light end). */
    val balance: Double = 0.0,
    /** Poster: 0 for hard edges between areas, 1 for soft blends. */
    val softness: Double = 0.0,
    /** From 0 to 1: how much greys, whites and blacks keep their own colour. */
    val protectGreys: Double = 0.0,
    /** Leaves skin tones as they were, so faces look like faces. */
    val protectSkin: Boolean = false,
    /** From -1 to 1: the result's colourfulness, from grey to twice as rich. */
    val colourfulness: Double = 0.0,
    /** From -1 to 1: the result's contrast, from flat to punchy. */
    val contrast: Double = 0.0,
)

/** Ways to give a photo a palette's colours. */
enum class RecolourMode(val id: String) {
    /** Each pixel's lightness picks a colour along the palette, from its darkest to its lightest. */
    MAP("map"),

    /** The photo's own main colours each become one of the palette's, matched by lightness; texture stays. */
    SWAP("swap"),

    /** Two colours, the palette's darkest and lightest, from shadow to highlight. */
    DUOTONE("duotone"),

    /** Every pixel becomes the palette colour nearest it: flat areas, like a print. */
    POSTER("poster"),

    /**
     * A colour grade: the photo keeps its own light and most of its colour, with the palette's
     * darkest in the shadows, its most colourful in the midtones and its lightest in the highlights.
     */
    GRADE("grade");

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: MAP
    }
}

/**
 * Photos in a palette's colours, worked out in OKLab so lightness follows sight. A [Plan] is
 * made once from a picture (for the swap, its main colours are found first) and applied to
 * that picture at any size, so a small preview and the full photo come out alike.
 */
object Recolour {
    /** What to do to each pixel; [apply] runs it over a picture's ARGB pixels. */
    class Plan internal constructor(
        private val mode: RecolourMode,
        /** MAP and DUOTONE: OKLab colours along the lightness ramp, [RAMP] of them. */
        private val ramp: Array<DoubleArray>,
        /** SWAP: the photo's main colours and the palette colour each becomes. POSTER: the palette, twice. */
        private val from: Array<DoubleArray>,
        private val to: Array<DoubleArray>,
        /** SWAP: how widely each pixel listens to the main colours near it. */
        private val spread: Double,
        /** GRADE: the shadows', midtones' and highlights' colours as OKLab a and b. */
        private val grade: Array<DoubleArray> = emptyArray(),
    ) {
        /**
         * The picture in the palette. [strength] 0 leaves it as it was, 1 gives the palette's
         * colours whole; between, the two are mixed in OKLab. Opacity is kept.
         */
        fun apply(argb: IntArray, strength: Double = 1.0): IntArray = apply(argb, RecolourOptions(strength = strength))

        /** The picture in the palette, tuned by [o]. Opacity is kept. */
        fun apply(argb: IntArray, o: RecolourOptions): IntArray {
            val strength = o.strength.coerceIn(0.0, 1.0)
            // Balance bends the tone curve before it reads the ramp: above 0 the light end wins.
            val gamma = 2.0.pow(-o.balance.coerceIn(-1.0, 1.0) * 1.2)
            val soft = 1e-6 + o.softness.coerceIn(0.0, 1.0).pow(2) * 0.012
            val greys = o.protectGreys.coerceIn(0.0, 1.0)
            val rich = 1.0 + o.colourfulness.coerceIn(-1.0, 1.0)
            val punch = o.contrast.coerceIn(-1.0, 1.0)
            val out = IntArray(argb.size)
            val lab = DoubleArray(3)
            val res = DoubleArray(3)
            val w = DoubleArray(maxOf(from.size, to.size))
            for (i in argb.indices) {
                val p = argb[i]
                oklab(p, lab)
                val l0 = lab[0]
                when (mode) {
                    RecolourMode.MAP, RecolourMode.DUOTONE -> {
                        val t = l0.coerceIn(0.0, 1.0).pow(gamma) * (ramp.size - 1)
                        val j = t.toInt().coerceAtMost(ramp.size - 2)
                        val f = t - j
                        for (c in 0..2) res[c] = ramp[j][c] + (ramp[j + 1][c] - ramp[j][c]) * f
                        if (o.keepLight) res[0] = l0
                    }
                    RecolourMode.POSTER -> {
                        var nearest = Double.MAX_VALUE
                        for (c in to.indices) { w[c] = dist(lab, to[c]); if (w[c] < nearest) nearest = w[c] }
                        // Hard: the nearest alone. Soft: the near ones blended, the nearest most.
                        var sum = 0.0
                        for (c in to.indices) { w[c] = exp(-(w[c] - nearest) / soft); sum += w[c] }
                        res[0] = 0.0; res[1] = 0.0; res[2] = 0.0
                        for (c in to.indices) { val q = w[c] / sum; res[0] += q * to[c][0]; res[1] += q * to[c][1]; res[2] += q * to[c][2] }
                        if (o.keepLight) res[0] = l0
                    }
                    RecolourMode.GRADE -> {
                        // Shadows, midtones and highlights, each weighted by how much of the pixel is in it.
                        val l = l0.coerceIn(0.0, 1.0)
                        val ws = (1 - l).pow(2); val wh = l.pow(2); val wm = (1 - ws - wh).coerceAtLeast(0.0)
                        val ta = ws * grade[0][0] + wm * grade[1][0] + wh * grade[2][0]
                        val tb = ws * grade[0][1] + wm * grade[1][1] + wh * grade[2][1]
                        res[0] = l0
                        res[1] = lab[1] * 0.45 + ta * 0.75
                        res[2] = lab[2] * 0.45 + tb * 0.75
                    }
                    RecolourMode.SWAP -> {
                        // Each pixel moves with the main colours near it, weighted by closeness, and
                        // keeps how far it stood from them: shading and texture come through.
                        var sum = 0.0
                        var nearest = Double.MAX_VALUE
                        for (c in from.indices) { w[c] = dist(lab, from[c]); if (w[c] < nearest) nearest = w[c] }
                        for (c in from.indices) { w[c] = exp(-(w[c] - nearest) / spread); sum += w[c] }
                        res[0] = 0.0; res[1] = 0.0; res[2] = 0.0
                        for (c in from.indices) {
                            val q = w[c] / sum
                            res[0] += q * (to[c][0] + (lab[0] - from[c][0]))
                            res[1] += q * (to[c][1] + (lab[1] - from[c][1]) * 0.6)
                            res[2] += q * (to[c][2] + (lab[2] - from[c][2]) * 0.6)
                        }
                    }
                }
                var k = strength
                if (greys > 0) {
                    // Greyness: 1 for a grey, 0 from a little colour up.
                    val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
                    val g = 1.0 - smooth(0.015, 0.07, chroma)
                    k *= 1.0 - greys * g
                }
                if (o.protectSkin) k *= 1.0 - skin(lab)
                for (c in 0..2) res[c] = lab[c] + (res[c] - lab[c]) * k
                if (punch != 0.0) {
                    // An S-curve round the middle grey, so blacks and whites stay inside.
                    val x = res[0].coerceIn(0.0, 1.0)
                    val curved = if (punch > 0) x + punch * 0.5 * (x - 0.5) * (1 - kotlin.math.abs(2 * x - 1)) * 2 else 0.5 + (x - 0.5) * (1 + punch * 0.6)
                    res[0] = curved.coerceIn(0.0, 1.0)
                }
                if (rich != 1.0) { res[1] *= rich; res[2] *= rich }
                out[i] = (p and 0xFF000000.toInt()) or rgbOf(res)
            }
            return out
        }
    }

    const val RAMP = 64

    /** 0 below [a], 1 above [b], smooth between. */
    private fun smooth(a: Double, b: Double, x: Double): Double { val t = ((x - a) / (b - a)).coerceIn(0.0, 1.0); return t * t * (3 - 2 * t) }

    /**
     * How much a pixel looks like skin, from 0 to 1: an OKLab hue between red-orange and yellow-
     * orange, a moderate colourfulness and a mid to light lightness, the range faces of every
     * complexion fall in, with soft edges so nothing bands.
     */
    private fun skin(lab: DoubleArray): Double {
        val c = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        if (c < 0.015) return 0.0
        val h = toDegrees(atan2(lab[2], lab[1])).let { if (it < 0) it + 360 else it }
        val hue = smooth(18.0, 32.0, h) * (1 - smooth(78.0, 95.0, h))
        val chroma = smooth(0.02, 0.04, c) * (1 - smooth(0.16, 0.22, c))
        val light = smooth(0.3, 0.42, lab[0]) * (1 - smooth(0.92, 0.98, lab[0]))
        return hue * chroma * light
    }

    /**
     * A plan for [argb] ([w] by [h]) in [palette]'s colours. [reverse] runs MAP and DUOTONE the
     * other way, the palette's lightest on the photo's shadows.
     */
    fun plan(argb: IntArray, w: Int, h: Int, palette: List<Colour>, mode: RecolourMode, reverse: Boolean = false): Plan {
        val pal = palette.map { it.mapped(Gamut.SRGB).to(Space.OKLAB) }.ifEmpty { listOf(Colour.Black.to(Space.OKLAB), Colour.White.to(Space.OKLAB)) }
            .sortedBy { it.c1 }
        val stops = when (mode) {
            RecolourMode.DUOTONE -> listOf(pal.first(), pal.last())
            else -> pal
        }.map { doubleArrayOf(it.c1, it.c2, it.c3) }.let { if (reverse) it.reversed() else it }
        val ramp = Array(RAMP) { i ->
            if (stops.size == 1) stops[0].copyOf() else {
                val t = i.toDouble() / (RAMP - 1) * (stops.size - 1)
                val j = t.toInt().coerceAtMost(stops.size - 2)
                val f = t - j
                DoubleArray(3) { c -> stops[j][c] + (stops[j + 1][c] - stops[j][c]) * f }
            }
        }
        return when (mode) {
            RecolourMode.MAP, RecolourMode.DUOTONE -> Plan(mode, ramp, emptyArray(), emptyArray(), 1.0)
            RecolourMode.GRADE -> {
                // Darkest to the shadows, the most colourful of the rest to the midtones, lightest to the highlights.
                val dark = pal.first(); val light = pal.last()
                val mid = (if (pal.size > 2) pal.subList(1, pal.size - 1) else pal).maxBy { it.c2 * it.c2 + it.c3 * it.c3 }
                val order = listOf(dark, mid, light).let { if (reverse) it.reversed() else it }
                Plan(mode, ramp, emptyArray(), emptyArray(), 1.0, Array(3) { doubleArrayOf(order[it].c2, order[it].c3) })
            }
            RecolourMode.POSTER -> {
                val to = pal.map { doubleArrayOf(it.c1, it.c2, it.c3) }.toTypedArray()
                Plan(mode, ramp, to, to, 1.0)
            }
            RecolourMode.SWAP -> {
                // As many of the photo's main colours as the palette has, each matched to the
                // palette colour in the same place by lightness: the photo's darkest to the
                // palette's darkest, and so on, so the picture still reads the same.
                val n = pal.size.coerceIn(2, 8)
                val found = Quantise.palette(argb, w, h, n).map { it.colour.to(Space.OKLAB) }.sortedBy { it.c1 }
                if (found.isEmpty()) return Plan(RecolourMode.MAP, ramp, emptyArray(), emptyArray(), 1.0)
                val from = found.map { doubleArrayOf(it.c1, it.c2, it.c3) }.toTypedArray()
                val to = Array(from.size) { i ->
                    // Spread over the palette when it has more colours than the photo has main ones.
                    val at = if (from.size == 1) 0 else (i.toDouble() / (from.size - 1) * (pal.size - 1)).roundToInt()
                    val c = pal[if (reverse) pal.size - 1 - at else at]
                    doubleArrayOf(c.c1, c.c2, c.c3)
                }
                // How far apart the main colours sit sets how softly pixels move between them.
                var gap = 0.0; var pairs = 0
                for (i in from.indices) for (j in i + 1 until from.size) { gap += dist(from[i], from[j]); pairs++ }
                val spread = ((if (pairs > 0) gap / pairs else 0.02) * 0.08).coerceIn(0.0004, 0.02)
                Plan(mode, ramp, from, to, spread)
            }
        }
    }

    // ---- pixels to OKLab and back, without a Colour per pixel ----

    private val TO_LINEAR = DoubleArray(256) { Convert.srgbToLinear(it / 255.0) }

    /** Linear light to an sRGB byte, through a table fine enough that no byte is skipped. */
    private const val STEPS = 8192
    private val TO_BYTE = IntArray(STEPS + 1) { (Convert.linearToSrgb(it.toDouble() / STEPS) * 255.0).roundToInt().coerceIn(0, 255) }

    private fun dist(a: DoubleArray, b: DoubleArray): Double {
        val x = a[0] - b[0]; val y = a[1] - b[1]; val z = a[2] - b[2]
        return x * x + y * y + z * z
    }

    private fun oklab(p: Int, out: DoubleArray) {
        val r = TO_LINEAR[(p shr 16) and 0xFF]; val g = TO_LINEAR[(p shr 8) and 0xFF]; val b = TO_LINEAR[p and 0xFF]
        Convert.mul(Convert.LIN_SRGB_TO_XYZ, r, g, b, out)
        Convert.mul(Convert.XYZ_TO_LMS, out[0], out[1], out[2], out)
        Convert.mul(Convert.LMS_TO_OKLAB, cbrt(out[0]), cbrt(out[1]), cbrt(out[2]), out)
    }

    private fun byteOf(linear: Double): Int = TO_BYTE[(linear.coerceIn(0.0, 1.0) * STEPS).roundToInt()]

    /** OKLab to an sRGB pixel's colour bits, each channel clipped. Overwrites [lab]. */
    private fun rgbOf(lab: DoubleArray): Int {
        Convert.mul(Convert.OKLAB_TO_LMS, lab[0], lab[1], lab[2], lab)
        val l = lab[0] * lab[0] * lab[0]; val m = lab[1] * lab[1] * lab[1]; val s = lab[2] * lab[2] * lab[2]
        Convert.mul(Convert.LMS_TO_XYZ, l, m, s, lab)
        Convert.mul(Convert.XYZ_TO_LIN_SRGB, lab[0], lab[1], lab[2], lab)
        return (byteOf(lab[0]) shl 16) or (byteOf(lab[1]) shl 8) or byteOf(lab[2])
    }
}
