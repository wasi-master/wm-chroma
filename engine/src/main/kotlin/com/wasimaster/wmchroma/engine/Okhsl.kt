/*
 * The method and the fitted numbers in this file and in Okhsv.kt are from ok_color.h:
 *
 * Copyright (c) 2021 Björn Ottosson
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software
 * and associated documentation files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING
 * BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.image.Fast
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Björn Ottosson's Okhsl: sRGB's whole gamut as a hue, a saturation and a lightness, like HSL,
 * but with OKLab's hue and a lightness that is even to the eye. Two colours of one Okhsl
 * lightness look equally light whatever their hue and saturation, so a rectangle of hue and
 * saturation at one lightness is all of sRGB that is that light. Saturation and lightness run
 * from 0 to 1; the hue is OKLCH's.
 *
 * After "Okhsv and Okhsl" (2021). Like [Okhsv] it is fitted to sRGB, so a colour outside sRGB has
 * a saturation past 1.
 */
object Okhsl {
    /** The saturation the two halves of the chroma curve meet at. */
    private const val MID = 0.8

    /** How far past sRGB, in linear light, a colour may be and still be let stand. */
    private const val SLACK = 1e-9

    /**
     * The chromas that shape one hue at one lightness, into [out]: how fast chroma grows from
     * grey, the chroma at [MID], and the most sRGB has. ([a], [b]) is the hue's unit vector and
     * [l] OKLab's lightness, between black and white.
     */
    private fun chromas(l: Double, a: Double, b: Double, out: DoubleArray, lin: DoubleArray) {
        val (sMax, tMax) = Okhsv.cusp(a, b, lin)
        val most = edge(l, a, b, sMax, tMax)
        // How far the gamut bulges past the triangle its most vivid colour makes.
        val k = most / min(l * sMax, (1 - l) * tMax)
        val sMid = 0.11516993 + 1 / (
            7.44778970 + 4.15901240 * b + a * (
                -2.19557347 + 1.75198401 * b + a * (
                    -2.13704948 - 10.02301043 * b + a * (-4.24894561 + 5.38770819 * b + 4.69891013 * a)
                )
            )
        )
        val tMid = 0.11239642 + 1 / (
            1.61320320 - 0.68124379 * b + a * (
                0.40370612 + 0.90148123 * b + a * (
                    -0.27087943 + 0.61223990 * b + a * (0.00299215 - 0.45399568 * b - 0.14661872 * a)
                )
            )
        )
        // Soft minimums rather than sharp ones, so the chroma changes smoothly with lightness.
        val ma = l * sMid
        val mb = (1 - l) * tMid
        val za = l * 0.4
        val zb = (1 - l) * 0.8
        out[0] = sqrt(1 / (1 / (za * za) + 1 / (zb * zb)))
        out[1] = 0.9 * k * sqrt(sqrt(1 / (1 / (ma * ma * ma * ma) + 1 / (mb * mb * mb * mb))))
        out[2] = most
    }

    /** The most chroma sRGB has at lightness [l], where its most vivid colour there has S [sMax] and T [tMax]. */
    private fun edge(l: Double, a: Double, b: Double, sMax: Double, tMax: Double): Double {
        // Below the most vivid colour the edge is a straight line to black.
        val lCusp = tMax / (sMax + tMax)
        if (l <= lCusp) return l * sMax
        // Above it, one step of Halley's method from the straight line to white, for whichever
        // channel reaches its top first.
        val t = (1 - l) * tMax
        val k = Convert.OKLAB_TO_LMS
        val m = Fast.LMS[Gamut.SRGB.ordinal]
        val kl = k[1] * a + k[2] * b
        val km = k[4] * a + k[5] * b
        val ks = k[7] * a + k[8] * b
        val x = l + t * kl
        val y = l + t * km
        val z = l + t * ks
        var step = Double.MAX_VALUE
        for (i in 0..2) {
            val wl = m[i * 3]
            val wm = m[i * 3 + 1]
            val ws = m[i * 3 + 2]
            val f = wl * x * x * x + wm * y * y * y + ws * z * z * z - 1
            val f1 = 3 * (wl * kl * x * x + wm * km * y * y + ws * ks * z * z)
            val f2 = 6 * (wl * kl * kl * x + wm * km * km * y + ws * ks * ks * z)
            val u = f1 / (f1 * f1 - 0.5 * f * f2)
            // A channel on its way down never reaches its top.
            if (u >= 0) step = min(step, -f * u)
        }
        // A hair from white the sums run out of digits: the chroma stays above nil.
        return if (step == Double.MAX_VALUE) t else max(t + step, 1e-12)
    }

    /** The chroma at saturation [s], between the chromas [zero], [mid] and [most] of [chromas]. */
    private fun chroma(s: Double, zero: Double, mid: Double, most: Double): Double {
        if (s < MID) {
            val t = s / MID
            val k1 = MID * zero
            return t * k1 / (1 - (1 - k1 / mid) * t)
        }
        val t = (s - MID) / (1 - MID)
        val k1 = (1 - MID) * mid * mid / (MID * MID * zero)
        return mid + t * k1 / (1 - (1 - k1 / (most - mid)) * t)
    }

    /** [chroma] undone. Past the most chroma there is, saturation goes on past 1 in step with it. */
    private fun saturation(c: Double, zero: Double, mid: Double, most: Double): Double {
        if (c < mid) {
            val k1 = MID * zero
            return MID * c / (k1 + (1 - k1 / mid) * c)
        }
        if (c >= most) return c / most
        val k1 = (1 - MID) * mid * mid / (MID * MID * zero)
        return MID + (1 - MID) * (c - mid) / (k1 + (1 - k1 / (most - mid)) * (c - mid))
    }

    /**
     * The colour at [hue] degrees, saturation [s] and lightness [l], in OKLCH and inside sRGB.
     * [s] and [l] are held to 0 to 1. A grey, black or white comes back with no hue.
     */
    fun toOklch(hue: Double, s: Double, l: Double, alpha: Double = 1.0): Colour {
        if (l <= 0.0) return Colour(Space.OKLCH, 0.0, 0.0, Double.NaN, alpha)
        if (l >= 1.0) return Colour(Space.OKLCH, 1.0, 0.0, Double.NaN, alpha)
        val lOk = Okhsv.toeInv(l)
        if (lOk >= 1.0) return Colour(Space.OKLCH, 1.0, 0.0, Double.NaN, alpha)
        if (s <= 0.0) return Colour(Space.OKLCH, lOk, 0.0, Double.NaN, alpha)
        val h = if (hue.isNaN()) 0.0 else toRadians(hue)
        val a = cos(h)
        val b = sin(h)
        val lin = DoubleArray(3)
        val k = DoubleArray(3)
        chromas(lOk, a, b, k, lin)
        val c = chroma(min(s, 1.0), k[0], k[1], k[2])
        // With no hue, what chroma is left would be read as red, and near white that is past sRGB.
        if (c < Convert.OK_ACHROMATIC) return Colour(Space.OKLCH, lOk, 0.0, Double.NaN, alpha)
        val made = Colour(Space.OKLCH, lOk, c, normHue(hue.takeUnless { it.isNaN() } ?: 0.0), alpha)
        if (fits(lOk, c, a, b, lin)) return made
        // The fitted edge strays past sRGB's by a hair in places: give up that hair of chroma.
        var inside = 0.0
        var outside = c
        repeat(30) {
            val m = (inside + outside) / 2
            if (fits(lOk, m, a, b, lin)) inside = m else outside = m
        }
        if (inside > 0.99 * c) return made.copy(c2 = inside)
        // At blue's own hue sRGB's side caves in by less than a screen can show, and the chroma
        // short of the cave is another colour. There the hair comes off each channel instead.
        Okhsv.linear(lOk, c * a, c * b, lin)
        return Colour(Space.SRGB_LINEAR, lin[0].coerceIn(0.0, 1.0), lin[1].coerceIn(0.0, 1.0), lin[2].coerceIn(0.0, 1.0), alpha).to(Space.OKLCH)
    }

    private fun fits(l: Double, c: Double, a: Double, b: Double, lin: DoubleArray): Boolean {
        Okhsv.linear(l, c * a, c * b, lin)
        return GamutEdge.inUnit(lin, SLACK)
    }

    /** [c]'s saturation and lightness. Its hue is its OKLCH hue. */
    fun of(c: Colour): Pair<Double, Double> {
        val lab = c.oklab
        val l = lab.c1
        if (l <= 0.0) return 0.0 to 0.0
        if (l >= 1.0) return 0.0 to 1.0
        val ch = sqrt(lab.c2 * lab.c2 + lab.c3 * lab.c3)
        if (ch < Convert.OK_ACHROMATIC) return 0.0 to Okhsv.toe(l)
        val k = DoubleArray(3)
        chromas(l, lab.c2 / ch, lab.c3 / ch, k, DoubleArray(3))
        return saturation(ch, k[0], k[1], k[2]) to Okhsv.toe(l)
    }

    /** [c]'s lightness alone, which its hue and saturation have no part in. */
    fun lightness(c: Colour): Double = Okhsv.toe(max(0.0, c.oklab.c1)).coerceIn(0.0, 1.0)

    /** OKLab's lightness for the Okhsl lightness [l]. */
    fun okLightness(l: Double): Double = Okhsv.toeInv(l.coerceIn(0.0, 1.0))

    /**
     * What holds down each column of a rectangle of hue ([u], 0 to 1 for the whole circle) and
     * saturation at the Okhsl lightness [l]: the hue's unit vector and its chromas. [chroma]
     * finishes a pixel, with [toOklch]'s sums but without its check at the very edge, which a
     * picture's clipping to the screen does as well.
     */
    internal class Columns(l: Double, u: DoubleArray) {
        val lightness = okLightness(l)
        val cosH = DoubleArray(u.size) { cos(toRadians(u[it] * 360)) }
        val sinH = DoubleArray(u.size) { sin(toRadians(u[it] * 360)) }
        private val grey = l <= 0.0 || l >= 1.0 || lightness >= 1.0
        private val zero = DoubleArray(u.size)
        private val mid = DoubleArray(u.size)
        private val most = DoubleArray(u.size)

        init {
            if (!grey) {
                val k = DoubleArray(3)
                val lin = DoubleArray(3)
                for (i in u.indices) {
                    chromas(lightness, cosH[i], sinH[i], k, lin)
                    zero[i] = k[0]; mid[i] = k[1]; most[i] = k[2]
                }
            }
        }

        /** The OKLCH chroma in column [i] at saturation [s]. */
        fun chroma(i: Int, s: Double): Double = if (grey) 0.0 else Okhsl.chroma(s.coerceIn(0.0, 1.0), zero[i], mid[i], most[i])
    }
}
