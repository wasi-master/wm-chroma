package com.wasimaster.wmchroma.engine

import com.materialkolor.hct.Hct
import com.wasimaster.wmchroma.engine.platform.toDegrees
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.withSign

/**
 * Every conversion goes through CIE XYZ under D65, with the matrices and transfer functions of
 * CSS Color 4 (the rational forms, so a round trip is exact to the last bits a double holds).
 * Lab and LCH are D50, reached by Bradford adaptation, as CSS defines them.
 */
internal object Convert {
    // ---- matrices, CSS Color 4 ----
    val LIN_SRGB_TO_XYZ = doubleArrayOf(
        506752.0 / 1228815, 87881.0 / 245763, 12673.0 / 70218,
        87098.0 / 409605, 175762.0 / 245763, 12673.0 / 175545,
        7918.0 / 409605, 87881.0 / 737289, 1001167.0 / 1053270,
    )
    val XYZ_TO_LIN_SRGB = doubleArrayOf(
        12831.0 / 3959, -329.0 / 214, -1974.0 / 3959,
        -851781.0 / 878810, 1648619.0 / 878810, 36519.0 / 878810,
        705.0 / 12673, -2585.0 / 12673, 705.0 / 667,
    )
    val LIN_P3_TO_XYZ = doubleArrayOf(
        608311.0 / 1250200, 189793.0 / 714400, 198249.0 / 1000160,
        35783.0 / 156275, 247089.0 / 357200, 198249.0 / 2500400,
        0.0, 32229.0 / 714400, 5220557.0 / 5000800,
    )
    val XYZ_TO_LIN_P3 = doubleArrayOf(
        446124.0 / 178915, -333277.0 / 357830, -72051.0 / 178915,
        -14852.0 / 17905, 63121.0 / 35810, 423.0 / 17905,
        11844.0 / 330415, -50337.0 / 660830, 316169.0 / 330415,
    )
    val LIN_2020_TO_XYZ = doubleArrayOf(
        63426534.0 / 99577255, 20160776.0 / 139408157, 47086771.0 / 278816314,
        26158966.0 / 99577255, 472592308.0 / 697040785, 8267143.0 / 139408157,
        0.0, 19567812.0 / 697040785, 295819943.0 / 278816314,
    )
    val XYZ_TO_LIN_2020 = doubleArrayOf(
        30757411.0 / 17917100, -6372589.0 / 17917100, -4539589.0 / 17917100,
        -19765991.0 / 29648200, 47925759.0 / 29648200, 467509.0 / 29648200,
        792561.0 / 44930125, -1921689.0 / 44930125, 42328811.0 / 44930125,
    )
    val D65_TO_D50 = doubleArrayOf(
        1.0479297925449969, 0.022946870601609652, -0.05019226628920524,
        0.02962780877005599, 0.9904344267538799, -0.017073799063418826,
        -0.009243040646204504, 0.015055191490298152, 0.7518742814281371,
    )
    val D50_TO_D65 = doubleArrayOf(
        0.955473421488075, -0.02309845494876471, 0.06325924320057072,
        -0.0283697093338637, 1.0099953980813041, 0.021041441191917323,
        0.012314014864481998, -0.020507649298898964, 1.330365926242124,
    )
    val XYZ_TO_LMS = doubleArrayOf(
        0.8190224379967030, 0.3619062600528904, -0.1288737815209879,
        0.0329836539323885, 0.9292868615863434, 0.0361446663506424,
        0.0481771893596242, 0.2642395317527308, 0.6335478284694309,
    )
    val LMS_TO_OKLAB = doubleArrayOf(
        0.2104542683093140, 0.7936177747023054, -0.0040720430116193,
        1.9779985324311684, -2.4285922420485799, 0.4505937096174110,
        0.0259040424655478, 0.7827717124575296, -0.8086757549230774,
    )
    val OKLAB_TO_LMS = doubleArrayOf(
        1.0, 0.3963377773761749, 0.2158037573099136,
        1.0, -0.1055613458156586, -0.0638541728258133,
        1.0, -0.0894841775298119, -1.2914855480194092,
    )
    val LMS_TO_XYZ = doubleArrayOf(
        1.2268798758459243, -0.5578149944602171, 0.2813910456659647,
        -0.0405757452148008, 1.1122868032803170, -0.0717110580655164,
        -0.0763729366746601, -0.4214933324022432, 1.5869240198367816,
    )
    val D50_WHITE = doubleArrayOf(0.3457 / 0.3585, 1.0, (1.0 - 0.3457 - 0.3585) / 0.3585)

    /** Below this chroma an OKLCH hue is powerless. */
    const val OK_ACHROMATIC = 4e-6
    const val LCH_ACHROMATIC = 4e-4
    internal const val EPS_LAB = 216.0 / 24389.0
    internal const val KAPPA = 24389.0 / 27.0

    fun mul(m: DoubleArray, a: Double, b: Double, c: Double, out: DoubleArray) {
        val x = m[0] * a + m[1] * b + m[2] * c
        val y = m[3] * a + m[4] * b + m[5] * c
        val z = m[6] * a + m[7] * b + m[8] * c
        out[0] = x; out[1] = y; out[2] = z
    }

    // ---- transfer functions ----
    fun srgbToLinear(v: Double): Double {
        val a = abs(v)
        return if (a <= 0.04045) v / 12.92 else ((a + 0.055) / 1.055).pow(2.4).withSign(v)
    }

    fun linearToSrgb(v: Double): Double {
        val a = abs(v)
        return if (a > 0.0031308) (1.055 * a.pow(1 / 2.4) - 0.055).withSign(v) else 12.92 * v
    }

    private const val R2020_A = 1.09929682680944
    private const val R2020_B = 0.018053968510807

    fun rec2020ToLinear(v: Double): Double {
        val a = abs(v)
        return if (a < R2020_B * 4.5) v / 4.5 else ((a + R2020_A - 1) / R2020_A).pow(1 / 0.45).withSign(v)
    }

    fun linearToRec2020(v: Double): Double {
        val a = abs(v)
        return if (a > R2020_B) (R2020_A * a.pow(0.45) - (R2020_A - 1)).withSign(v) else 4.5 * v
    }

    // ---- to and from XYZ D65 ----
    fun toXyz(c: Colour, out: DoubleArray) {
        val (a, b, d) = Triple(c.c1, c.c2, c.c3)
        when (c.space) {
            Space.XYZ_D65 -> { out[0] = a; out[1] = b; out[2] = d }
            Space.SRGB -> mul(LIN_SRGB_TO_XYZ, srgbToLinear(a), srgbToLinear(b), srgbToLinear(d), out)
            Space.SRGB_LINEAR -> mul(LIN_SRGB_TO_XYZ, a, b, d, out)
            Space.DISPLAY_P3 -> mul(LIN_P3_TO_XYZ, srgbToLinear(a), srgbToLinear(b), srgbToLinear(d), out)
            Space.REC2020 -> mul(LIN_2020_TO_XYZ, rec2020ToLinear(a), rec2020ToLinear(b), rec2020ToLinear(d), out)
            Space.HSL -> { hslToSrgb(a, b, d, out); mul(LIN_SRGB_TO_XYZ, srgbToLinear(out[0]), srgbToLinear(out[1]), srgbToLinear(out[2]), out) }
            Space.HSV -> { hsvToSrgb(a, b, d, out); mul(LIN_SRGB_TO_XYZ, srgbToLinear(out[0]), srgbToLinear(out[1]), srgbToLinear(out[2]), out) }
            Space.HWB -> { hwbToSrgb(a, b, d, out); mul(LIN_SRGB_TO_XYZ, srgbToLinear(out[0]), srgbToLinear(out[1]), srgbToLinear(out[2]), out) }
            Space.XYZ_D50 -> mul(D50_TO_D65, a, b, d, out)
            Space.LAB -> { labToXyzD50(a, b, d, out); mul(D50_TO_D65, out[0], out[1], out[2], out) }
            Space.LCH -> {
                val h = if (d.isNaN()) 0.0 else toRadians(d)
                labToXyzD50(a, b * cos(h), b * sin(h), out); mul(D50_TO_D65, out[0], out[1], out[2], out)
            }
            Space.OKLAB -> oklabToXyz(a, b, d, out)
            Space.OKLCH -> {
                val h = if (d.isNaN()) 0.0 else toRadians(d)
                oklabToXyz(a, b * cos(h), b * sin(h), out)
            }
            Space.HCT -> {
                val argb = Hct.from(if (a.isNaN()) 0.0 else a, b, d).toInt()
                val s = Colour.fromArgb(argb)
                mul(LIN_SRGB_TO_XYZ, srgbToLinear(s.c1), srgbToLinear(s.c2), srgbToLinear(s.c3), out)
            }
        }
    }

    fun fromXyz(x: Double, y: Double, z: Double, target: Space, alpha: Double): Colour {
        val o = DoubleArray(3)
        return when (target) {
            Space.XYZ_D65 -> Colour(target, x, y, z, alpha)
            Space.SRGB -> { mul(XYZ_TO_LIN_SRGB, x, y, z, o); Colour(target, linearToSrgb(o[0]), linearToSrgb(o[1]), linearToSrgb(o[2]), alpha) }
            Space.SRGB_LINEAR -> { mul(XYZ_TO_LIN_SRGB, x, y, z, o); Colour(target, o[0], o[1], o[2], alpha) }
            Space.DISPLAY_P3 -> { mul(XYZ_TO_LIN_P3, x, y, z, o); Colour(target, linearToSrgb(o[0]), linearToSrgb(o[1]), linearToSrgb(o[2]), alpha) }
            Space.REC2020 -> { mul(XYZ_TO_LIN_2020, x, y, z, o); Colour(target, linearToRec2020(o[0]), linearToRec2020(o[1]), linearToRec2020(o[2]), alpha) }
            Space.HSL, Space.HSV, Space.HWB -> {
                mul(XYZ_TO_LIN_SRGB, x, y, z, o)
                val r = linearToSrgb(o[0]); val g = linearToSrgb(o[1]); val b = linearToSrgb(o[2])
                when (target) {
                    Space.HSL -> srgbToHsl(r, g, b, o)
                    Space.HSV -> srgbToHsv(r, g, b, o)
                    else -> srgbToHwb(r, g, b, o)
                }
                Colour(target, o[0], o[1], o[2], alpha)
            }
            Space.XYZ_D50 -> { mul(D65_TO_D50, x, y, z, o); Colour(target, o[0], o[1], o[2], alpha) }
            Space.LAB -> { mul(D65_TO_D50, x, y, z, o); xyzD50ToLab(o[0], o[1], o[2], o); Colour(target, o[0], o[1], o[2], alpha) }
            Space.LCH -> {
                mul(D65_TO_D50, x, y, z, o); xyzD50ToLab(o[0], o[1], o[2], o)
                polar(o[0], o[1], o[2], LCH_ACHROMATIC, target, alpha)
            }
            Space.OKLAB -> { xyzToOklab(x, y, z, o); Colour(target, o[0], o[1], o[2], alpha) }
            Space.OKLCH -> { xyzToOklab(x, y, z, o); polar(o[0], o[1], o[2], OK_ACHROMATIC, target, alpha) }
            Space.HCT -> {
                mul(XYZ_TO_LIN_SRGB, x, y, z, o)
                val argb = Colour.argbOf(linearToSrgb(o[0]), linearToSrgb(o[1]), linearToSrgb(o[2]))
                val h = Hct.fromInt(argb)
                Colour(target, if (h.chroma < 1e-3) Double.NaN else h.hue, h.chroma, h.tone, alpha)
            }
        }
    }

    private fun polar(l: Double, a: Double, b: Double, achromatic: Double, target: Space, alpha: Double): Colour {
        val c = sqrt(a * a + b * b)
        val h = if (c < achromatic) Double.NaN else normHue(toDegrees(atan2(b, a)))
        return Colour(target, l, c, h, alpha)
    }

    fun convert(c: Colour, target: Space): Colour {
        // Hue-preserving shortcuts, so a hue survives between the cylinders of one family.
        when {
            c.space == Space.OKLCH && target == Space.OKLAB -> {
                val h = if (c.c3.isNaN()) 0.0 else toRadians(c.c3)
                return Colour(target, c.c1, c.c2 * cos(h), c.c2 * sin(h), c.alpha)
            }
            c.space == Space.OKLAB && target == Space.OKLCH -> return polar(c.c1, c.c2, c.c3, OK_ACHROMATIC, target, c.alpha)
            c.space == Space.LCH && target == Space.LAB -> {
                val h = if (c.c3.isNaN()) 0.0 else toRadians(c.c3)
                return Colour(target, c.c1, c.c2 * cos(h), c.c2 * sin(h), c.alpha)
            }
            c.space == Space.LAB && target == Space.LCH -> return polar(c.c1, c.c2, c.c3, LCH_ACHROMATIC, target, c.alpha)
            c.space in SRGB_FAMILY && target in SRGB_FAMILY -> return srgbFamily(c, target)
        }
        val o = DoubleArray(3)
        toXyz(c, o)
        return fromXyz(o[0], o[1], o[2], target, c.alpha)
    }

    private val SRGB_FAMILY = setOf(Space.SRGB, Space.HSL, Space.HSV, Space.HWB)

    /** Between sRGB and its cylinders directly, so hue and saturation pass through exactly. */
    private fun srgbFamily(c: Colour, target: Space): Colour {
        val o = DoubleArray(3)
        // HSL and HSV are each other's closest relatives; going through RGB would lose the hue of a grey.
        if (c.space == Space.HSV && target == Space.HSL) {
            val l = c.c3 * (1 - c.c2 / 2)
            val s = if (l == 0.0 || l == 1.0) 0.0 else (c.c3 - l) / min(l, 1 - l)
            return Colour(target, c.c1, s, l, c.alpha)
        }
        if (c.space == Space.HSL && target == Space.HSV) {
            val v = c.c3 + c.c2 * min(c.c3, 1 - c.c3)
            val s = if (v == 0.0) 0.0 else 2 * (1 - c.c3 / v)
            return Colour(target, c.c1, s, v, c.alpha)
        }
        if (c.space == Space.HSV && target == Space.HWB) return Colour(target, c.c1, (1 - c.c2) * c.c3, 1 - c.c3, c.alpha)
        if (c.space == Space.HWB && target == Space.HSV) {
            val w = c.c2; val b = c.c3
            return if (w + b >= 1) Colour(target, c.c1, 0.0, w / (w + b), c.alpha) else Colour(target, c.c1, 1 - w / (1 - b), 1 - b, c.alpha)
        }
        when (c.space) {
            Space.SRGB -> { o[0] = c.c1; o[1] = c.c2; o[2] = c.c3 }
            Space.HSL -> hslToSrgb(c.c1, c.c2, c.c3, o)
            Space.HSV -> hsvToSrgb(c.c1, c.c2, c.c3, o)
            else -> hwbToSrgb(c.c1, c.c2, c.c3, o)
        }
        if (target == Space.SRGB) return Colour(target, o[0], o[1], o[2], c.alpha)
        val r = o[0]; val g = o[1]; val b = o[2]
        when (target) {
            Space.HSL -> srgbToHsl(r, g, b, o)
            Space.HSV -> srgbToHsv(r, g, b, o)
            else -> srgbToHwb(r, g, b, o)
        }
        return Colour(target, o[0], o[1], o[2], c.alpha)
    }

    // ---- cylinders of sRGB ----
    fun srgbToHsl(r: Double, g: Double, b: Double, out: DoubleArray) {
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
        val l = (mx + mn) / 2
        val d = mx - mn
        var h = Double.NaN
        var s = 0.0
        if (abs(d) > 1e-12) {
            s = if (l == 0.0 || l == 1.0) 0.0 else (mx - l) / min(l, 1 - l)
            h = when (mx) {
                r -> (g - b) / d + (if (g < b) 6 else 0)
                g -> (b - r) / d + 2
                else -> (r - g) / d + 4
            } * 60
            if (s < 0) { h += 180; s = abs(s) }
            h = normHue(h)
        }
        out[0] = h; out[1] = s; out[2] = l
    }

    fun hslToSrgb(h0: Double, s: Double, l: Double, out: DoubleArray) {
        val h = if (h0.isNaN()) 0.0 else normHue(h0)
        val a = s * min(l, 1 - l)
        for ((i, n) in intArrayOf(0, 8, 4).withIndex()) {
            val k = (n + h / 30) % 12
            out[i] = l - a * max(-1.0, min(min(k - 3, 9 - k), 1.0))
        }
    }

    fun srgbToHsv(r: Double, g: Double, b: Double, out: DoubleArray) {
        srgbToHsl(r, g, b, out)
        val l = out[2]; val s = out[1]
        val v = l + s * min(l, 1 - l)
        out[1] = if (v == 0.0) 0.0 else 2 * (1 - l / v)
        out[2] = v
    }

    fun hsvToSrgb(h: Double, s: Double, v: Double, out: DoubleArray) {
        val l = v * (1 - s / 2)
        val sl = if (l == 0.0 || l == 1.0) 0.0 else (v - l) / min(l, 1 - l)
        hslToSrgb(h, sl, l, out)
    }

    fun srgbToHwb(r: Double, g: Double, b: Double, out: DoubleArray) {
        srgbToHsv(r, g, b, out)
        val s = out[1]; val v = out[2]
        out[1] = (1 - s) * v
        out[2] = 1 - v
    }

    fun hwbToSrgb(h: Double, w: Double, b: Double, out: DoubleArray) {
        if (w + b >= 1) {
            val grey = w / (w + b)
            out[0] = grey; out[1] = grey; out[2] = grey
            return
        }
        hsvToSrgb(h, 1 - w / (1 - b), 1 - b, out)
    }

    // ---- Lab ----
    fun xyzD50ToLab(x: Double, y: Double, z: Double, out: DoubleArray) {
        fun f(v: Double) = if (v > EPS_LAB) cbrt(v) else (KAPPA * v + 16) / 116
        val f0 = f(x / D50_WHITE[0]); val f1 = f(y / D50_WHITE[1]); val f2 = f(z / D50_WHITE[2])
        out[0] = 116 * f1 - 16
        out[1] = 500 * (f0 - f1)
        out[2] = 200 * (f1 - f2)
    }

    fun labToXyzD50(l: Double, a: Double, b: Double, out: DoubleArray) {
        val f1 = (l + 16) / 116
        val f0 = a / 500 + f1
        val f2 = f1 - b / 200
        val x = if (f0 * f0 * f0 > EPS_LAB) f0 * f0 * f0 else (116 * f0 - 16) / KAPPA
        val y = if (l > KAPPA * EPS_LAB) ((l + 16) / 116).pow(3) else l / KAPPA
        val z = if (f2 * f2 * f2 > EPS_LAB) f2 * f2 * f2 else (116 * f2 - 16) / KAPPA
        out[0] = x * D50_WHITE[0]; out[1] = y * D50_WHITE[1]; out[2] = z * D50_WHITE[2]
    }

    // ---- OKLab ----
    fun xyzToOklab(x: Double, y: Double, z: Double, out: DoubleArray) {
        mul(XYZ_TO_LMS, x, y, z, out)
        mul(LMS_TO_OKLAB, cbrt(out[0]), cbrt(out[1]), cbrt(out[2]), out)
    }

    fun oklabToXyz(l: Double, a: Double, b: Double, out: DoubleArray) {
        mul(OKLAB_TO_LMS, l, a, b, out)
        val l1 = out[0]; val m1 = out[1]; val s1 = out[2]
        mul(LMS_TO_XYZ, l1 * l1 * l1, m1 * m1 * m1, s1 * s1 * s1, out)
    }

    /**
     * OKLCH straight to the linear light of [gamut], with no objects: the plane renderer calls
     * this once per pixel.
     */
    fun oklchToLinear(l: Double, c: Double, hDeg: Double, gamut: Gamut, out: DoubleArray) {
        val h = toRadians(hDeg)
        oklabToXyz(l, c * cos(h), c * sin(h), out)
        val m = when (gamut) {
            Gamut.SRGB -> XYZ_TO_LIN_SRGB
            Gamut.DISPLAY_P3 -> XYZ_TO_LIN_P3
            Gamut.REC2020 -> XYZ_TO_LIN_2020
        }
        mul(m, out[0], out[1], out[2], out)
    }

    /** As [oklchToLinear], from CIE LCH (D50): no [Colour] made, for renderers that do this per pixel. */
    fun lchToLinear(l: Double, c: Double, hDeg: Double, gamut: Gamut, out: DoubleArray) {
        val h = toRadians(hDeg)
        labToXyzD50(l, c * cos(h), c * sin(h), out)
        mul(D50_TO_D65, out[0], out[1], out[2], out)
        val m = when (gamut) {
            Gamut.SRGB -> XYZ_TO_LIN_SRGB
            Gamut.DISPLAY_P3 -> XYZ_TO_LIN_P3
            Gamut.REC2020 -> XYZ_TO_LIN_2020
        }
        mul(m, out[0], out[1], out[2], out)
    }
}
