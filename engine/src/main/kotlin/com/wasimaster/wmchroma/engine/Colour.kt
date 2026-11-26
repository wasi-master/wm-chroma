package com.wasimaster.wmchroma.engine

import kotlin.math.roundToInt

/** One coordinate of a [Space]: its name, the range a slider offers, and whether it is an angle. */
data class Channel(val id: String, val label: String, val min: Double, val max: Double, val hue: Boolean = false, val percent: Boolean = false)

/**
 * The colour spaces the app works in. Coordinates are kept the way CSS Color 4 writes them:
 * sRGB, Display P3 and Rec. 2020 from 0 to 1; HSL, HSV and HWB with hue in degrees and the rest
 * from 0 to 1; Lab and LCH with L from 0 to 100; OKLab and OKLCH with L from 0 to 1; XYZ with
 * white at Y = 1; HCT as Material defines it, tone from 0 to 100.
 *
 * CMYK is not here: it has four components and no single meaning without a printer's profile,
 * so it is only a format, written and read as an approximation.
 */
enum class Space(val id: String, val label: String, val channels: List<Channel>) {
    SRGB("srgb", "sRGB", rgb()),
    SRGB_LINEAR("srgb-linear", "Linear sRGB", rgb()),
    DISPLAY_P3("display-p3", "Display P3", rgb()),
    REC2020("rec2020", "Rec. 2020", rgb()),
    HSL("hsl", "HSL", listOf(Channel("h", "Hue", 0.0, 360.0, hue = true), Channel("s", "Saturation", 0.0, 1.0, percent = true), Channel("l", "Lightness", 0.0, 1.0, percent = true))),
    HSV("hsv", "HSV", listOf(Channel("h", "Hue", 0.0, 360.0, hue = true), Channel("s", "Saturation", 0.0, 1.0, percent = true), Channel("v", "Value", 0.0, 1.0, percent = true))),
    HWB("hwb", "HWB", listOf(Channel("h", "Hue", 0.0, 360.0, hue = true), Channel("w", "Whiteness", 0.0, 1.0, percent = true), Channel("b", "Blackness", 0.0, 1.0, percent = true))),
    XYZ_D65("xyz-d65", "XYZ D65", xyz()),
    XYZ_D50("xyz-d50", "XYZ D50", xyz()),
    LAB("lab", "CIE Lab", listOf(Channel("l", "Lightness", 0.0, 100.0), Channel("a", "a", -125.0, 125.0), Channel("b", "b", -125.0, 125.0))),
    LCH("lch", "CIE LCH", listOf(Channel("l", "Lightness", 0.0, 100.0), Channel("c", "Chroma", 0.0, 150.0), Channel("h", "Hue", 0.0, 360.0, hue = true))),
    OKLAB("oklab", "OKLab", listOf(Channel("l", "Lightness", 0.0, 1.0, percent = true), Channel("a", "a", -0.4, 0.4), Channel("b", "b", -0.4, 0.4))),
    OKLCH("oklch", "OKLCH", listOf(Channel("l", "Lightness", 0.0, 1.0, percent = true), Channel("c", "Chroma", 0.0, 0.37), Channel("h", "Hue", 0.0, 360.0, hue = true))),
    HCT("hct", "HCT", listOf(Channel("h", "Hue", 0.0, 360.0, hue = true), Channel("c", "Chroma", 0.0, 150.0), Channel("t", "Tone", 0.0, 100.0))),
    ;

    /** The index of the hue coordinate, or -1 when the space has none. */
    val hueIndex: Int = channels.indexOfFirst { it.hue }

    companion object {
        fun of(id: String): Space? = entries.firstOrNull { it.id == id }
    }
}

private fun rgb() = listOf(Channel("r", "Red", 0.0, 1.0), Channel("g", "Green", 0.0, 1.0), Channel("b", "Blue", 0.0, 1.0))
private fun xyz() = listOf(Channel("x", "X", 0.0, 1.0), Channel("y", "Y", 0.0, 1.0), Channel("z", "Z", 0.0, 1.1))

/** The RGB volumes a colour can be checked against and mapped into. */
enum class Gamut(val space: Space, val label: String) {
    SRGB(Space.SRGB, "sRGB"),
    DISPLAY_P3(Space.DISPLAY_P3, "Display P3"),
    REC2020(Space.REC2020, "Rec. 2020"),
}

/**
 * A colour, kept in the space it was made in. A hue of [Double.NaN] means the hue is powerless,
 * as CSS's `none`: a grey has no hue, and the editor keeps whatever hue it last had instead of
 * inventing one.
 *
 * Conversions are unclamped, so a colour outside sRGB stays outside it until something asks
 * for a value that has to fit ([toArgb], [mapped]).
 */
data class Colour(val space: Space, val c1: Double, val c2: Double, val c3: Double, val alpha: Double = 1.0) {

    operator fun get(i: Int): Double = when (i) {
        0 -> c1
        1 -> c2
        2 -> c3
        else -> alpha
    }

    fun with(i: Int, v: Double): Colour = when (i) {
        0 -> copy(c1 = v)
        1 -> copy(c2 = v)
        2 -> copy(c3 = v)
        else -> copy(alpha = v)
    }

    /** The same colour in [target], unclamped. */
    fun to(target: Space): Colour = if (target == space) this else Convert.convert(this, target)

    val oklab: Colour get() = to(Space.OKLAB)
    val oklch: Colour get() = to(Space.OKLCH)

    fun inGamut(g: Gamut = Gamut.SRGB, eps: Double = 1e-5): Boolean {
        if (space == Space.HCT) return true
        val c = to(g.space)
        return c.c1 in -eps..1 + eps && c.c2 in -eps..1 + eps && c.c3 in -eps..1 + eps
    }

    /**
     * True when [g] can show this colour as it is asked for. As [inGamut], except for HCT: an HCT
     * colour always lands in sRGB, at the nearest chroma it has, so it is reachable only when that
     * chroma is the one asked for, whatever [g] is.
     */
    fun reachable(g: Gamut = Gamut.SRGB): Boolean =
        if (space == Space.HCT) c2 <= HctEdge.maxChroma(if (c1.isNaN()) 0.0 else c1, c3) + HctEdge.SLACK else inGamut(g, 1e-6)

    /** The nearest colour inside [g] by CSS Color 4's chroma reduction, in [g]'s space. */
    fun mapped(g: Gamut = Gamut.SRGB): Colour = GamutMap.map(this, g)

    /** 8-bit sRGB with alpha, mapped into sRGB first. */
    fun toArgb(): Int {
        val s = mapped(Gamut.SRGB)
        return argbOf(s.c1, s.c2, s.c3, alpha)
    }

    /** 8-bit sRGB by plain clipping, as a browser draws an out-of-gamut hex. */
    fun clippedArgb(): Int {
        val s = to(Space.SRGB)
        return argbOf(s.c1, s.c2, s.c3, alpha)
    }

    /** True when every coordinate is a number (a powerless hue counts). */
    val isValid: Boolean get() = listOf(c1, c2, c3).withIndex().all { (i, v) -> !v.isInfinite() && (!v.isNaN() || i == space.hueIndex) } && alpha in 0.0..1.0

    companion object {
        fun srgb(r: Double, g: Double, b: Double, alpha: Double = 1.0) = Colour(Space.SRGB, r, g, b, alpha)
        fun oklch(l: Double, c: Double, h: Double, alpha: Double = 1.0) = Colour(Space.OKLCH, l, c, h, alpha)

        fun fromArgb(argb: Int): Colour = Colour(
            Space.SRGB,
            ((argb shr 16) and 0xFF) / 255.0,
            ((argb shr 8) and 0xFF) / 255.0,
            (argb and 0xFF) / 255.0,
            ((argb ushr 24) and 0xFF) / 255.0,
        )

        fun argbOf(r: Double, g: Double, b: Double, a: Double = 1.0): Int {
            fun ch(v: Double) = (v.coerceIn(0.0, 1.0) * 255.0).roundToInt()
            return (ch(a) shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
        }

        val White = srgb(1.0, 1.0, 1.0)
        val Black = srgb(0.0, 0.0, 0.0)
    }
}

/** The hue of a hue space, with [fallback] where the hue is powerless. */
fun Colour.hueOr(fallback: Double = 0.0): Double {
    val i = space.hueIndex
    if (i < 0) return fallback
    val h = this[i]
    return if (h.isNaN()) fallback else h
}

/** Hue in [0, 360). */
fun normHue(h: Double): Double {
    if (h.isNaN()) return h
    val r = h % 360.0
    return if (r < 0) r + 360.0 else r
}
