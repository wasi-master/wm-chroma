package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Björn Ottosson's Okhsv: sRGB's whole gamut as a hue, a saturation and a value, like HSV, but
 * with OKLab's hue, so a square of it holds one hue as it is seen, and its right edge is the
 * most vivid colour sRGB has there. Saturation and value run from 0 to 1; the hue is OKLCH's.
 *
 * After "Okhsv and Okhsl" (2021), which is MIT licensed. The numbers in [maxSaturation] are his
 * fit to sRGB's edge, so this is sRGB's alone: a colour outside sRGB lands past 1. [Okhsl] is
 * the other half of the same work and shares the sums here; his licence is in full in its file.
 */
object Okhsv {
    private const val K1 = 0.206
    private const val K2 = 0.03
    private const val K3 = (1 + K1) / (1 + K2)
    private const val S0 = 0.5

    /** OKLab lightness to the lightness a person would call even, close to CIE L. */
    internal fun toe(x: Double) = 0.5 * (K3 * x - K1 + sqrt((K3 * x - K1) * (K3 * x - K1) + 4 * K2 * K3 * x))
    internal fun toeInv(x: Double) = (x * x + K1 * x) / (K3 * (x + K2))

    /** The largest chroma over lightness sRGB reaches along the unit hue vector (a, b). */
    private fun maxSaturation(a: Double, b: Double): Double {
        val k0: Double; val k1: Double; val k2: Double; val k3: Double; val k4: Double
        val wl: Double; val wm: Double; val ws: Double
        if (-1.88170328 * a - 0.80936493 * b > 1) {
            // Red is the channel that reaches zero first.
            k0 = 1.19086277; k1 = 1.76576728; k2 = 0.59662641; k3 = 0.75515197; k4 = 0.56771245
            wl = 4.0767416621; wm = -3.3077115913; ws = 0.2309699292
        } else if (1.81444104 * a - 1.19445276 * b > 1) {
            // Green.
            k0 = 0.73956515; k1 = -0.45954404; k2 = 0.08285427; k3 = 0.12541070; k4 = 0.14503204
            wl = -1.2684380046; wm = 2.6097574011; ws = -0.3413193965
        } else {
            // Blue.
            k0 = 1.35733652; k1 = -0.00915799; k2 = -1.15130210; k3 = -0.50559606; k4 = 0.00692167
            wl = -0.0041960863; wm = -0.7034186147; ws = 1.7076147010
        }
        var s = k0 + k1 * a + k2 * b + k3 * a * a + k4 * a * b
        // One step of Halley's method from the fitted guess.
        val kl = 0.3963377774 * a + 0.2158037573 * b
        val km = -0.1055613458 * a - 0.0638541728 * b
        val ks = -0.0894841775 * a - 1.2914855480 * b
        val l = 1 + s * kl; val m = 1 + s * km; val n = 1 + s * ks
        val f = wl * l * l * l + wm * m * m * m + ws * n * n * n
        val f1 = wl * 3 * kl * l * l + wm * 3 * km * m * m + ws * 3 * ks * n * n
        val f2 = wl * 6 * kl * kl * l + wm * 6 * km * km * m + ws * 6 * ks * ks * n
        s -= f * f1 / (f1 * f1 - 0.5 * f * f2)
        return s
    }

    /** The most vivid sRGB colour at this hue, as chroma over lightness (S) and over 1 − lightness (T). */
    internal fun cusp(a: Double, b: Double, lin: DoubleArray): Pair<Double, Double> {
        val sCusp = maxSaturation(a, b)
        linear(1.0, sCusp * a, sCusp * b, lin)
        val l = cbrt(1 / max(lin[0], max(lin[1], lin[2])))
        val c = l * sCusp
        return c / l to c / (1 - l)
    }

    internal fun linear(l: Double, a: Double, b: Double, out: DoubleArray) {
        Convert.oklabToXyz(l, a, b, out)
        Convert.mul(Convert.XYZ_TO_LIN_SRGB, out[0], out[1], out[2], out)
    }

    /** The colour at [hue] degrees, saturation [s] and value [v], in OKLCH. */
    fun toOklch(hue: Double, s: Double, v: Double, alpha: Double = 1.0): Colour {
        val h = if (hue.isNaN()) 0.0 else toRadians(hue)
        val a = cos(h); val b = sin(h)
        val lin = DoubleArray(3)
        val (sMax, tMax) = cusp(a, b, lin)
        val k = 1 - S0 / sMax
        // Lightness and chroma at full value, as if the gamut were a triangle.
        val lv = 1 - s * S0 / (S0 + tMax - tMax * k * s)
        val cv = s * tMax * S0 / (S0 + tMax - tMax * k * s)
        var l = v * lv
        var c = v * cv
        // Then the toe, and the curve of the gamut's top.
        val lvt = toeInv(lv)
        val cvt = cv * lvt / lv
        val lNew = toeInv(l)
        c = if (l > 0) c * lNew / l else 0.0
        l = lNew
        linear(lvt, a * cvt, b * cvt, lin)
        val scale = cbrt(1 / max(max(lin[0], lin[1]), max(lin[2], 0.0)))
        l *= scale
        c *= scale
        return Colour(Space.OKLCH, l, c, if (c < Convert.OK_ACHROMATIC) Double.NaN else normHue(hue), alpha)
    }

    /** The most vivid sRGB colour at [hue], as Okhsv's S and T: what a shader drawing the square needs from the CPU. */
    fun cusp(hue: Double): Pair<Double, Double> {
        val h = if (hue.isNaN()) 0.0 else toRadians(hue)
        return cusp(cos(h), sin(h), DoubleArray(3))
    }

    /**
     * The part of [toOklch] that depends on the saturation alone, for a renderer that walks a
     * square at one [hue]: for each saturation in [s], the lightness and chroma at full value
     * ([lv], [cv]) and the scale that lifts them to sRGB's top ([scale]). [value] finishes one.
     */
    internal fun columns(hue: Double, s: DoubleArray, lv: DoubleArray, cv: DoubleArray, scale: DoubleArray) {
        val h = if (hue.isNaN()) 0.0 else toRadians(hue)
        val a = cos(h); val b = sin(h)
        val lin = DoubleArray(3)
        val (sMax, tMax) = cusp(a, b, lin)
        val k = 1 - S0 / sMax
        for (i in s.indices) {
            val si = s[i]
            val l = 1 - si * S0 / (S0 + tMax - tMax * k * si)
            val c = si * tMax * S0 / (S0 + tMax - tMax * k * si)
            val lvt = toeInv(l)
            val cvt = c * lvt / l
            linear(lvt, a * cvt, b * cvt, lin)
            lv[i] = l; cv[i] = c
            scale[i] = cbrt(1 / max(max(lin[0], lin[1]), max(lin[2], 0.0)))
        }
    }

    /**
     * The OKLCH lightness and chroma at [value] for a column made by [columns], into [out] (0 and
     * 1); the hue is the column's. The same sums as [toOklch], in the same order.
     */
    internal fun value(value: Double, lv: Double, cv: Double, scale: Double, out: DoubleArray) {
        val l = value * lv
        val lNew = toeInv(l)
        val c = if (l > 0) value * cv * lNew / l else 0.0
        out[0] = lNew * scale; out[1] = c * scale
    }

    /** [c]'s saturation and value. Its hue is its OKLCH hue. */
    fun of(c: Colour): Pair<Double, Double> {
        val lab = c.oklab
        var l = lab.c1
        var ch = sqrt(lab.c2 * lab.c2 + lab.c3 * lab.c3)
        if (l <= 0.0) return 0.0 to 0.0
        if (ch < Convert.OK_ACHROMATIC) return 0.0 to toe(l).coerceIn(0.0, 1.0)
        val a = lab.c2 / ch; val b = lab.c3 / ch
        val lin = DoubleArray(3)
        val (sMax, tMax) = cusp(a, b, lin)
        val k = 1 - S0 / sMax
        val t = tMax / (ch + l * tMax)
        val lv = t * l
        val cv = t * ch
        val lvt = toeInv(lv)
        val cvt = cv * lvt / lv
        linear(lvt, a * cvt, b * cvt, lin)
        val scale = cbrt(1 / max(max(lin[0], lin[1]), max(lin[2], 0.0)))
        l /= scale
        ch /= scale
        l = toe(l)
        val v = l / lv
        val s = (S0 + tMax) * cv / (tMax * S0 + tMax * k * cv)
        return s to v
    }
}
