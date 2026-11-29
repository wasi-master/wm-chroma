package com.wasimaster.wmchroma.engine.image

import com.materialkolor.hct.Hct
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.HctEdge
import com.wasimaster.wmchroma.engine.Okhsl
import com.wasimaster.wmchroma.engine.Okhsv
import com.wasimaster.wmchroma.engine.platform.cores
import com.wasimaster.wmchroma.engine.platform.forBands
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.cos
import kotlin.math.sin

/**
 * The plane renderer's inner loop, made for speed: everything that holds along a row or a column
 * is worked out once, each pixel is a handful of multiplies and cubes with no objects made, the
 * transfer curves are tables, and the rows are shared out over the cores.
 *
 * Each plane reaches linear light through a basis of its own: OKLab's cone responses cubed for
 * OKLCH, Okhsv and Okhsl, D50 XYZ for CIE LCH, linear sRGB for the sRGB cylinders and HCT. One matrix
 * per gamut takes a basis to that gamut's linear light.
 */
internal object Fast {
    /** 3×3 row-major product a·b. */
    private fun mat(a: DoubleArray, b: DoubleArray) = DoubleArray(9) { i ->
        val r = i / 3; val c = i % 3
        a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
    }

    private fun xyzTo(g: Gamut) = when (g) {
        Gamut.SRGB -> Convert.XYZ_TO_LIN_SRGB
        Gamut.DISPLAY_P3 -> Convert.XYZ_TO_LIN_P3
        Gamut.REC2020 -> Convert.XYZ_TO_LIN_2020
    }

    private val gamuts = Gamut.entries
    /** Cubed OKLab cone responses to each gamut's linear light. */
    val LMS: Array<DoubleArray> = Array(gamuts.size) { mat(xyzTo(gamuts[it]), Convert.LMS_TO_XYZ) }
    /** D50 XYZ to each gamut's linear light. */
    val D50: Array<DoubleArray> = Array(gamuts.size) { mat(xyzTo(gamuts[it]), Convert.D50_TO_D65) }
    /** Linear sRGB to each gamut's linear light. */
    val SRGB: Array<DoubleArray> = Array(gamuts.size) { mat(xyzTo(gamuts[it]), Convert.LIN_SRGB_TO_XYZ) }

    // ---- transfer curves ----
    private const val DECODE_STEPS = 4096
    /** sRGB's curve, encoded to linear, at [DECODE_STEPS] + 1 even steps; read with straight-line steps between. */
    private val decode = DoubleArray(DECODE_STEPS + 2) { Convert.srgbToLinear(minOf(it, DECODE_STEPS).toDouble() / DECODE_STEPS) }
    /** The 256 8-bit sRGB levels in linear light. */
    val decode8 = DoubleArray(256) { Convert.srgbToLinear(it / 255.0) }

    /** sRGB-encoded [v] (0 to 1) in linear light, within a few parts in ten million. */
    fun toLinear(v: Double): Double {
        if (v <= 0.0) return 0.0
        if (v >= 1.0) return 1.0
        val f = v * DECODE_STEPS
        val i = f.toInt()
        val t = f - i
        return decode[i] + (decode[i + 1] - decode[i]) * t
    }

    /**
     * Where each 8-bit level starts in linear light: level b + 1 begins at [edges][b]. With
     * [start] to jump close, this finds the byte that rounding the encoded value would give,
     * exactly, without a power per channel.
     */
    private val edges = DoubleArray(255) { Convert.srgbToLinear((it + 0.5) / 255) }
    private const val START_STEPS = 4096
    private val start = IntArray(START_STEPS + 1) { i ->
        val v = i.toDouble() / START_STEPS
        var b = 0
        while (b < 255 && v >= edges[b]) b++
        b
    }

    /** Linear [v] to its 8-bit sRGB level, rounded as [Convert.linearToSrgb] then × 255 would round it. */
    fun srgbByte(v: Double): Int {
        if (!(v > 0.0)) return 0
        if (v >= 1.0) return 255
        var b = start[(v * START_STEPS).toInt()]
        while (b < 255 && v >= edges[b]) b++
        return b
    }

    /** Linear [v] in [g]'s encoding, as an 8-bit level. */
    fun byte(v: Double, g: Gamut): Int =
        if (g == Gamut.REC2020) (Convert.linearToRec2020(v.coerceIn(0.0, 1.0)) * 255 + 0.5).toInt().coerceIn(0, 255) else srgbByte(v)

    /** A float as IEEE half-precision bits, rounded to nearest even, as `android.util.Half.toHalf` does. */
    fun half(f: Float): Short {
        val bits = f.toRawBits()
        val sign = (bits ushr 16) and 0x8000
        val exp = (bits ushr 23) and 0xFF
        val mant = bits and 0x7FFFFF
        if (exp == 0xFF) return (sign or 0x7C00 or (if (mant != 0) 0x200 else 0)).toShort()
        val e = exp - 127 + 15
        if (e >= 0x1F) return (sign or 0x7C00).toShort()
        if (e <= 0) {
            if (e < -10) return sign.toShort()
            val m = mant or 0x800000
            val shift = 14 - e
            var h = m ushr shift
            val rem = m and ((1 shl shift) - 1)
            val halfway = 1 shl (shift - 1)
            if (rem > halfway || (rem == halfway && (h and 1) != 0)) h++
            return (sign or h).toShort()
        }
        var h = (e shl 10) or (mant ushr 13)
        val rem = mant and 0x1FFF
        if (rem > 0x1000 || (rem == 0x1000 && (h and 1) != 0)) h++
        return (sign or h).toShort()
    }

    const val HALF_ONE: Short = 0x3C00

    /**
     * Runs [band] over [rows] rows, split into bands across the cores; small jobs stay on the
     * calling thread, where handing out the work would cost more than it saves.
     */
    inline fun rows(rows: Int, pixels: Int, crossinline band: (from: Int, to: Int) -> Unit) {
        if (cores <= 1 || pixels < 8192 || rows < 8) { band(0, rows); return }
        val n = minOf(rows, cores * 2)
        forBands(n) { b -> band(rows * b / n, rows * (b + 1) / n) }
    }

    /** The largest OKLCH chroma at lightness [l] with hue vector ([cosH], [sinH]) that [g] shows. */
    fun okMaxChroma(l: Double, cosH: Double, sinH: Double, g: Gamut, limit: Double): Double {
        if (l <= 0.0 || l >= 1.0) return 0.0
        val k = Convert.OKLAB_TO_LMS
        val m = LMS[g.ordinal]
        val b0 = l * k[0]; val b1 = l * k[3]; val b2 = l * k[6]
        val s0 = k[1] * cosH + k[2] * sinH; val s1 = k[4] * cosH + k[5] * sinH; val s2 = k[7] * cosH + k[8] * sinH
        var lo = 0.0; var hi = limit
        repeat(24) {
            val c = (lo + hi) / 2
            val x = b0 + c * s0; val y = b1 + c * s1; val z = b2 + c * s2
            if (inUnit(m, x * x * x, y * y * y, z * z * z, 1e-7)) lo = c else hi = c
        }
        return lo
    }

    /** The largest CIE LCH chroma at lightness [l] (0 to 100) with hue vector ([cosH], [sinH]) that [g] shows. */
    fun lchMaxChroma(l: Double, cosH: Double, sinH: Double, g: Gamut, limit: Double, eps: Double): Double {
        if (l <= 0.0 || l >= 100.0) return 0.0
        val m = D50[g.ordinal]
        val f1 = (l + 16) / 116
        val y = (if (l > Convert.KAPPA * Convert.EPS_LAB) f1 * f1 * f1 else l / Convert.KAPPA) * Convert.D50_WHITE[1]
        val ca = cosH / 500; val cb = sinH / 200
        var lo = 0.0; var hi = limit
        repeat(24) {
            val c = (lo + hi) / 2
            val x = labInv(f1 + c * ca) * Convert.D50_WHITE[0]
            val z = labInv(f1 - c * cb) * Convert.D50_WHITE[2]
            if (inUnit(m, x, y, z, eps)) lo = c else hi = c
        }
        return lo
    }

    fun labInv(f: Double): Double {
        val f3 = f * f * f
        return if (f3 > Convert.EPS_LAB) f3 else (116 * f - 16) / Convert.KAPPA
    }

    private fun inUnit(m: DoubleArray, a: Double, b: Double, c: Double, eps: Double): Boolean {
        val r = m[0] * a + m[1] * b + m[2] * c
        if (r < -eps || r > 1 + eps) return false
        val g = m[3] * a + m[4] * b + m[5] * c
        if (g < -eps || g > 1 + eps) return false
        val bl = m[6] * a + m[7] * b + m[8] * c
        return bl >= -eps && bl <= 1 + eps
    }
}

/** What a render writes: 8-bit RGBA in the target's encoding, linear extended-sRGB floats, or those as halves. */
internal enum class Output { BYTES, FLOATS, HALVES }

/**
 * One band of a plane's rows: [render] fills rows [from] until [to] of the picture. Made once per
 * band, so its scratch space is its own and bands run side by side.
 */
internal class PlaneSampler(
    private val plane: Plane,
    private val hue: Double,
    private val w: Int,
    private val h: Int,
    private val target: Gamut,
    private val span: Double,
    private val u0: Double,
    private val v0: Double,
    private val part: Double,
    private val bleed: Boolean,
    /** Per column, shared by every band: u, and for Okhsv and Okhsl their column constants. */
    private val cols: Columns,
) {
    /** What holds down each column, worked out once per render. */
    class Columns(plane: Plane, hue: Double, w: Int, u0: Double, part: Double) {
        val u = DoubleArray(w) { x -> u0 + part * (if (w == 1) 0.0 else x.toDouble() / (w - 1)) }
        val lv: DoubleArray?
        val cv: DoubleArray?
        val scale: DoubleArray?

        /** For Okhsl, whose fixed coordinate is the lightness and whose columns are hues. */
        val okhsl: Okhsl.Columns? = if (plane == Plane.OKHSL) Okhsl.Columns(hue, u) else null

        init {
            if (plane == Plane.OKHSV) {
                lv = DoubleArray(w); cv = DoubleArray(w); scale = DoubleArray(w)
                Okhsv.columns(hue, u, lv, cv, scale)
            } else {
                lv = null; cv = null; scale = null
            }
        }
    }

    private val rad = toRadians(if (hue.isNaN()) 0.0 else hue)
    private val cosH = cos(rad)
    private val sinH = sin(rad)
    private val toTarget = when (plane) {
        Plane.OKLCH, Plane.OKHSV, Plane.OKHSL -> Fast.LMS[target.ordinal]
        Plane.LCH -> Fast.D50[target.ordinal]
        else -> Fast.SRGB[target.ordinal]
    }
    private val toSrgb = when (plane) {
        Plane.OKLCH, Plane.OKHSV, Plane.OKHSL -> Fast.LMS[Gamut.SRGB.ordinal]
        Plane.LCH -> Fast.D50[Gamut.SRGB.ordinal]
        else -> null
    }
    // OKLab's cone responses before the cube: lightness × k + chroma × s, for this hue.
    private val k = Convert.OKLAB_TO_LMS
    private val s0 = k[1] * cosH + k[2] * sinH
    private val s1 = k[4] * cosH + k[5] * sinH
    private val s2 = k[7] * cosH + k[8] * sinH
    private val hctHue = if (hue.isNaN()) 0.0 else hue
    private val enc = DoubleArray(3)
    private val ok = DoubleArray(2)

    fun render(from: Int, to: Int, output: Output, bytes: ByteArray?, floats: FloatArray?, halves: ShortArray?) {
        val sameGamut = target == Gamut.SRGB
        for (y in from until to) {
            val v = v0 + part * (if (h == 1) 0.0 else y.toDouble() / (h - 1))
            // What holds along the row.
            val hctEdge = if (plane == Plane.HCT) HctEdge.maxChroma(hue, (1 - v) * 100) else 0.0
            val uMax = if (bleed && plane.hasEdge) {
                when (plane) {
                    Plane.OKLCH -> Fast.okMaxChroma(1 - v, cosH, sinH, target, 0.5)
                    Plane.LCH -> Fast.lchMaxChroma(100 * (1 - v), cosH, sinH, target, plane.maxChroma, 1e-9)
                    else -> hctEdge
                } / span
            } else Double.MAX_VALUE
            val okL = 1 - v
            val b0 = okL * k[0]; val b1 = okL * k[3]; val b2 = okL * k[6]
            val labL = 100 * (1 - v)
            val f1 = (labL + 16) / 116
            val labY = (if (labL > Convert.KAPPA * Convert.EPS_LAB) f1 * f1 * f1 else labL / Convert.KAPPA) * Convert.D50_WHITE[1]
            val ca = cosH / 500; val cb = sinH / 200
            val tone = (1 - v) * 100
            val value = 1 - v
            for (x in 0 until w) {
                val u = minOf(uMax, cols.u[x])
                // The pixel in its plane's basis (p, q, r), and whether the target can show it.
                val p: Double; val q: Double; val r: Double
                var inside = true
                var basisIsSrgb = false
                when (plane) {
                    Plane.OKLCH -> {
                        val c = u * span
                        val l1 = b0 + c * s0; val m1 = b1 + c * s1; val n1 = b2 + c * s2
                        p = l1 * l1 * l1; q = m1 * m1 * m1; r = n1 * n1 * n1
                    }
                    Plane.OKHSV -> {
                        Okhsv.value(value, cols.lv!![x], cols.cv!![x], cols.scale!![x], ok)
                        val l = ok[0]; val c = ok[1]
                        val l1 = l * k[0] + c * s0; val m1 = l * k[3] + c * s1; val n1 = l * k[6] + c * s2
                        p = l1 * l1 * l1; q = m1 * m1 * m1; r = n1 * n1 * n1
                    }
                    Plane.OKHSL -> {
                        val col = cols.okhsl!!
                        val l = col.lightness
                        val c = col.chroma(x, value)
                        val a = c * col.cosH[x]; val b = c * col.sinH[x]
                        val l1 = l * k[0] + a * k[1] + b * k[2]
                        val m1 = l * k[3] + a * k[4] + b * k[5]
                        val n1 = l * k[6] + a * k[7] + b * k[8]
                        p = l1 * l1 * l1; q = m1 * m1 * m1; r = n1 * n1 * n1
                    }
                    Plane.LCH -> {
                        val c = u * span
                        p = Fast.labInv(f1 + c * ca) * Convert.D50_WHITE[0]
                        q = labY
                        r = Fast.labInv(f1 - c * cb) * Convert.D50_WHITE[2]
                    }
                    Plane.HCT -> {
                        val c = u * span
                        val argb = Hct.from(hctHue, c, tone).toInt()
                        p = Fast.decode8[(argb shr 16) and 0xFF]; q = Fast.decode8[(argb shr 8) and 0xFF]; r = Fast.decode8[argb and 0xFF]
                        basisIsSrgb = true
                        // HCT always lands in sRGB, at the nearest chroma it has; past the edge that is not the colour asked for.
                        inside = c <= hctEdge + HctEdge.SLACK
                    }
                    else -> {
                        when (plane) {
                            Plane.HSV -> hsv(hue, u, value, enc)
                            Plane.HSL -> hsl(hue, u, value, enc)
                            else -> hsl(u * 360, hue, value, enc)
                        }
                        p = Fast.toLinear(enc[0]); q = Fast.toLinear(enc[1]); r = Fast.toLinear(enc[2])
                        basisIsSrgb = true
                    }
                }
                // Into the target's linear light.
                val m = toTarget
                val tr: Double; val tg: Double; val tb: Double
                if (basisIsSrgb && sameGamut) { tr = p; tg = q; tb = r } else {
                    tr = m[0] * p + m[1] * q + m[2] * r
                    tg = m[3] * p + m[4] * q + m[5] * r
                    tb = m[6] * p + m[7] * q + m[8] * r
                }
                if (plane == Plane.OKLCH || plane == Plane.LCH) {
                    val e = 1e-6
                    inside = tr >= -e && tr <= 1 + e && tg >= -e && tg <= 1 + e && tb >= -e && tb <= 1 + e
                }
                val i = (y * w + x) * 4
                if (!inside && !bleed) {
                    when (output) {
                        Output.BYTES -> { bytes!![i] = 0; bytes[i + 1] = 0; bytes[i + 2] = 0; bytes[i + 3] = 0 }
                        Output.FLOATS -> { floats!![i] = 0f; floats[i + 1] = 0f; floats[i + 2] = 0f; floats[i + 3] = 0f }
                        Output.HALVES -> { halves!![i] = 0; halves[i + 1] = 0; halves[i + 2] = 0; halves[i + 3] = 0 }
                    }
                    continue
                }
                if (output == Output.BYTES) {
                    val out = bytes!!
                    out[i] = Fast.byte(tr, target).toByte(); out[i + 1] = Fast.byte(tg, target).toByte(); out[i + 2] = Fast.byte(tb, target).toByte(); out[i + 3] = -1
                    continue
                }
                // Linear extended sRGB, for a half-float bitmap.
                val sr: Double; val sg: Double; val sb: Double
                val ms = toSrgb
                if (basisIsSrgb) { sr = p; sg = q; sb = r } else if (sameGamut) { sr = tr; sg = tg; sb = tb } else {
                    sr = ms!![0] * p + ms[1] * q + ms[2] * r
                    sg = ms[3] * p + ms[4] * q + ms[5] * r
                    sb = ms[6] * p + ms[7] * q + ms[8] * r
                }
                if (output == Output.FLOATS) {
                    val out = floats!!
                    out[i] = sr.toFloat(); out[i + 1] = sg.toFloat(); out[i + 2] = sb.toFloat(); out[i + 3] = 1f
                } else {
                    val out = halves!!
                    out[i] = Fast.half(sr.toFloat()); out[i + 1] = Fast.half(sg.toFloat()); out[i + 2] = Fast.half(sb.toFloat()); out[i + 3] = Fast.HALF_ONE
                }
            }
        }
    }

    private companion object {
        /** [Convert.hslToSrgb] without its loop's objects. */
        fun hsl(h0: Double, s: Double, l: Double, out: DoubleArray) {
            val h = (if (h0.isNaN()) 0.0 else ((h0 % 360) + 360) % 360) / 30
            val a = s * minOf(l, 1 - l)
            out[0] = l - a * maxOf(-1.0, minOf(minOf(((0 + h) % 12) - 3, 9 - ((0 + h) % 12)), 1.0))
            out[1] = l - a * maxOf(-1.0, minOf(minOf(((8 + h) % 12) - 3, 9 - ((8 + h) % 12)), 1.0))
            out[2] = l - a * maxOf(-1.0, minOf(minOf(((4 + h) % 12) - 3, 9 - ((4 + h) % 12)), 1.0))
        }

        /** [Convert.hsvToSrgb], through [hsl]. */
        fun hsv(h: Double, s: Double, v: Double, out: DoubleArray) {
            val l = v * (1 - s / 2)
            val sl = if (l == 0.0 || l == 1.0) 0.0 else (v - l) / minOf(l, 1 - l)
            hsl(h, sl, l, out)
        }
    }
}

/** Renders a whole plane (or part of one) into [bytes], [floats] or [halves], its rows spread over the cores. */
internal fun renderFast(
    plane: Plane, hue: Double, w: Int, h: Int, target: Gamut, span: Double,
    u0: Double, v0: Double, part: Double, bleed: Boolean,
    output: Output, bytes: ByteArray? = null, floats: FloatArray? = null, halves: ShortArray? = null,
) {
    val cols = PlaneSampler.Columns(plane, hue, w, u0, part)
    // HCT's solver costs far more per pixel than the rest, so it is worth spreading even when small.
    Fast.rows(h, if (plane == Plane.HCT) w * h * 8 else w * h) { from, to ->
        PlaneSampler(plane, hue, w, h, target, span, u0, v0, part, bleed, cols).render(from, to, output, bytes, floats, halves)
    }
}

/**
 * The matrices a GPU needs to draw a plane as [PlaneRenderer] does, as column-major floats (what
 * a shader's float3x3 takes). The basis is the plane's own: cubed OKLab cone responses for OKLCH,
 * Okhsv and Okhsl, D50 XYZ for CIE LCH.
 */
class PlaneShaderMatrices(plane: Plane, target: Gamut) {
    private fun cols(m: DoubleArray) = FloatArray(9) { i -> m[(i % 3) * 3 + i / 3].toFloat() }
    private fun mat(a: DoubleArray, b: DoubleArray) = DoubleArray(9) { i ->
        val r = i / 3; val c = i % 3
        a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c]
    }
    private val basis = if (plane == Plane.LCH) Fast.D50 else Fast.LMS

    /** Basis to the target gamut's linear light. */
    val toTarget: FloatArray = cols(basis[target.ordinal])
    /** Basis to linear sRGB. */
    val basisToSrgb: FloatArray = cols(basis[Gamut.SRGB.ordinal])
    /** The target's linear light to linear sRGB. */
    val targetToSrgb: FloatArray = cols(
        mat(
            Convert.XYZ_TO_LIN_SRGB,
            when (target) {
                Gamut.SRGB -> Convert.LIN_SRGB_TO_XYZ
                Gamut.DISPLAY_P3 -> Convert.LIN_P3_TO_XYZ
                Gamut.REC2020 -> Convert.LIN_2020_TO_XYZ
            },
        ),
    )
    /** OKLab to OKLab's cone responses, before the cube. */
    val labToLms: FloatArray = cols(Convert.OKLAB_TO_LMS)
    /** Cubed cone responses to linear sRGB. */
    val lmsToSrgb: FloatArray = cols(Fast.LMS[Gamut.SRGB.ordinal])
}
