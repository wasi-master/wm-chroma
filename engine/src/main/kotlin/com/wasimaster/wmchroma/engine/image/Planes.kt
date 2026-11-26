package com.wasimaster.wmchroma.engine.image

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.HctEdge
import com.wasimaster.wmchroma.engine.Okhsv
import com.wasimaster.wmchroma.engine.Space
import kotlin.math.roundToInt

/**
 * The 2-D surfaces a picker drags over. Each maps (u, v), both 0 to 1 with v = 0 at the top, to
 * a colour at a fixed third coordinate: the hue for the squares and chroma planes, the
 * saturation for the spectrum.
 */
enum class Plane(val id: String, val space: Space) {
    /** Chroma across, lightness down, at one OKLCH hue. Lightness holds as hue turns. */
    OKLCH("oklch", Space.OKLCH),

    /** The classic square: saturation across, value down. */
    HSV("hsv", Space.HSV),

    HSL("hsl", Space.HSL),

    /**
     * The square again, in Okhsv: saturation across, value down, at one OKLCH hue. All of sRGB at
     * that hue and nothing else, with the hue holding as it is seen from corner to corner.
     */
    OKHSV("okhsv", Space.OKLCH),

    /** Chroma across, lightness down, at one CIE LCH hue. */
    LCH("lch", Space.LCH),

    /**
     * Chroma across, tone down, at one HCT hue: Material's own space, where tone is the lightness
     * its contrast rules count in. HCT is made from sRGB, so the plane holds sRGB only.
     */
    HCT("hct", Space.HCT),

    /** Every hue across, light to dark down, at one HSL saturation: the whole range at a glance. */
    SPECTRUM("spectrum", Space.HSL),
    ;

    /** True when the coordinate held fixed is the hue (every plane but the spectrum). */
    val fixesHue: Boolean get() = this != SPECTRUM

    /** The coordinate this plane holds fixed for [c]: its hue, or for the spectrum its saturation. */
    fun fixedOf(c: Colour, fallbackHue: Double): Double {
        val s = c.to(space)
        if (this == SPECTRUM) return s.c2.coerceIn(0.0, 1.0)
        val h = s[space.hueIndex]
        return if (h.isNaN()) fallbackHue else h
    }

    /** The largest chroma the plane spans, so P3's reds fit with a margin. */
    val maxChroma: Double get() = when (this) {
        OKLCH -> 0.37
        LCH, HCT -> 150.0
        else -> 1.0
    }

    /** True for the planes with chroma across, whose right side runs past what a screen can show. */
    val hasEdge: Boolean get() = this == OKLCH || this == LCH || this == HCT

    /** The chroma at the right edge: [maxChroma] unless a picker zooms to the gamut it shows. */
    fun colourAt(u: Double, v: Double, hue: Double, alpha: Double = 1.0, span: Double = maxChroma): Colour = when (this) {
        OKLCH -> Colour(Space.OKLCH, 1 - v, u * span, hue, alpha)
        LCH -> Colour(Space.LCH, (1 - v) * 100, u * span, hue, alpha)
        HSV -> Colour(Space.HSV, hue, u, 1 - v, alpha)
        HSL -> Colour(Space.HSL, hue, u, 1 - v, alpha)
        OKHSV -> Okhsv.toOklch(hue, u, 1 - v, alpha)
        HCT -> Colour(Space.HCT, hue, u * span, (1 - v) * 100, alpha)
        SPECTRUM -> Colour(Space.HSL, u * 360, hue, 1 - v, alpha)
    }

    /** Where [c] sits on this plane, as (u, v); the hue is the caller's to read. */
    fun position(c: Colour, span: Double = maxChroma): Pair<Double, Double> =
        rawPosition(c, span).let { (u, v) -> u.coerceIn(0.0, 1.0) to v.coerceIn(0.0, 1.0) }

    /**
     * As [position], but not held to the plane: a colour the sliders took past it (more chroma
     * than the span, an Okhsv saturation over 1 for a colour outside sRGB) lands past 0 or 1.
     */
    fun rawPosition(c: Colour, span: Double = maxChroma): Pair<Double, Double> {
        val s = c.to(space)
        return when (this) {
            OKLCH -> s.c2 / span to 1 - s.c1
            LCH -> s.c2 / span to 1 - s.c1 / 100
            HSV, HSL -> s.c2 to 1 - s.c3
            OKHSV -> Okhsv.of(s).let { (sat, value) -> sat to 1 - value }
            HCT -> s.c2 / span to 1 - s.c3 / 100
            SPECTRUM -> (if (s.c1.isNaN()) 0.0 else s.c1) / 360 to 1 - s.c3
        }
    }

    /** True when [c] lies past this plane's sides, so a thumb for it can only sit on the side. */
    fun isOutside(c: Colour, span: Double = maxChroma): Boolean {
        val (u, v) = rawPosition(c, span)
        // Okhsv's fitted edge strays by a hair, so a colour on sRGB's edge can read a little over 1.
        val slack = 0.004
        return u < -slack || u > 1 + slack || v < -slack || v > 1 + slack
    }

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: HSV
    }
}

/**
 * Renders planes and slider tracks into RGBA bytes encoded for [Gamut]'s space (sRGB's curve for
 * sRGB and Display P3 alike), ready for a bitmap that carries that colour space. A pixel the
 * gamut cannot show is left transparent, so the page's neutral grey shows through and the
 * picker's edge is the gamut's edge.
 *
 * A plane can be rendered in part, for a picker that is zoomed in: `u0` and `v0` are the part's
 * top-left corner on the plane and `part` its size, 1 being the whole plane.
 *
 * With `bleed`, a pixel past the edge is drawn in the colour at the edge of its row instead of
 * left transparent. A picker that paints the outside over the picture as a smooth path wants
 * this: scaled up, the pixels at the edge then blend into colour, not into nothing.
 */
object PlaneRenderer {
    fun render(
        plane: Plane, hue: Double, w: Int, h: Int, target: Gamut, out: ByteArray, span: Double = plane.maxChroma,
        u0: Double = 0.0, v0: Double = 0.0, part: Double = 1.0, bleed: Boolean = false,
    ) {
        require(out.size >= w * h * 4)
        val lin = DoubleArray(3)
        val o = DoubleArray(3)
        for (y in 0 until h) {
            val v = v0 + part * (if (h == 1) 0.0 else y.toDouble() / (h - 1))
            val hctEdge = if (plane == Plane.HCT) HctEdge.maxChroma(hue, (1 - v) * 100) else 0.0
            val uMax = if (bleed && plane.hasEdge) edgeChroma(plane, hue, v, target) / span else Double.MAX_VALUE
            for (x in 0 until w) {
                val u = minOf(uMax, u0 + part * (if (w == 1) 0.0 else x.toDouble() / (w - 1)))
                val i = (y * w + x) * 4
                val inside = when (plane) {
                    Plane.OKLCH -> {
                        Convert.oklchToLinear(1 - v, u * span, hue, target, lin)
                        GamutEdge.inUnit(lin, 1e-6)
                    }
                    Plane.LCH -> {
                        Convert.lchToLinear((1 - v) * 100, u * span, hue, target, lin)
                        GamutEdge.inUnit(lin, 1e-6)
                    }
                    else -> {
                        val c = plane.colourAt(u, v, hue, span = span).to(target.space)
                        lin[0] = Convert.srgbToLinear(c.c1); lin[1] = Convert.srgbToLinear(c.c2); lin[2] = Convert.srgbToLinear(c.c3)
                        when (plane) {
                            // Okhsv's square is sRGB by its making; its fitted edge strays by a hair, which the encoding clips.
                            Plane.OKHSV -> true
                            // HCT always lands in sRGB, at the nearest chroma it has; past the edge that is not the colour asked for.
                            Plane.HCT -> u * span <= hctEdge + HctEdge.SLACK
                            else -> c.c1 in -1e-6..1 + 1e-6 && c.c2 in -1e-6..1 + 1e-6 && c.c3 in -1e-6..1 + 1e-6
                        }
                    }
                }
                if (!inside && !bleed) {
                    out[i] = 0; out[i + 1] = 0; out[i + 2] = 0; out[i + 3] = 0
                    continue
                }
                encode(lin, target, o)
                out[i] = o[0].byte(); out[i + 1] = o[1].byte(); out[i + 2] = o[2].byte(); out[i + 3] = 0xFF.toByte()
            }
        }
    }

    /**
     * One slider's track: [channel] of [base]'s space swept from its minimum to its maximum
     * across [w] pixels. Colours the gamut cannot show are drawn mapped into it, and [inside]
     * (if given) says which pixels were real.
     */
    fun track(base: Colour, channel: Int, w: Int, target: Gamut, out: ByteArray, inside: BooleanArray? = null) {
        val ch = base.space.channels[channel]
        val o = DoubleArray(3)
        val lin = DoubleArray(3)
        for (x in 0 until w) {
            val t = if (w == 1) 0.0 else x.toDouble() / (w - 1)
            val c = base.with(channel, ch.min + t * (ch.max - ch.min)).copy(alpha = 1.0)
            val ok = c.reachable(target)
            inside?.set(x, ok)
            val m = if (ok) c.to(target.space) else c.mapped(target)
            lin[0] = Convert.srgbToLinear(m.c1.coerceIn(0.0, 1.0)); lin[1] = Convert.srgbToLinear(m.c2.coerceIn(0.0, 1.0)); lin[2] = Convert.srgbToLinear(m.c3.coerceIn(0.0, 1.0))
            encode(lin, target, o)
            val i = x * 4
            out[i] = o[0].byte(); out[i + 1] = o[1].byte(); out[i + 2] = o[2].byte(); out[i + 3] = 0xFF.toByte()
        }
    }

    /**
     * As [render], but as linear-light extended sRGB floats, RGBA, for a half-float bitmap: no
     * 8-bit steps, so a deep panel can show the plane's smooth ramps smoothly. Display P3 colours
     * come out with sRGB components above 1 or below 0, which the half-float bitmap keeps.
     */
    fun renderLinear(
        plane: Plane, hue: Double, w: Int, h: Int, target: Gamut, out: FloatArray, span: Double = plane.maxChroma,
        u0: Double = 0.0, v0: Double = 0.0, part: Double = 1.0, bleed: Boolean = false,
    ) {
        require(out.size >= w * h * 4)
        val lin = DoubleArray(3)
        val inT = DoubleArray(3)
        for (y in 0 until h) {
            val v = v0 + part * (if (h == 1) 0.0 else y.toDouble() / (h - 1))
            val hctEdge = if (plane == Plane.HCT) HctEdge.maxChroma(hue, (1 - v) * 100) else 0.0
            val uMax = if (bleed && plane.hasEdge) edgeChroma(plane, hue, v, target) / span else Double.MAX_VALUE
            for (x in 0 until w) {
                val u = minOf(uMax, u0 + part * (if (w == 1) 0.0 else x.toDouble() / (w - 1)))
                val i = (y * w + x) * 4
                val inside = when (plane) {
                    Plane.OKLCH -> {
                        Convert.oklchToLinear(1 - v, u * span, hue, target, inT)
                        Convert.oklchToLinear(1 - v, u * span, hue, Gamut.SRGB, lin)
                        GamutEdge.inUnit(inT, 1e-6)
                    }
                    Plane.HSV, Plane.HSL, Plane.SPECTRUM, Plane.OKHSV, Plane.HCT -> {
                        val c = plane.colourAt(u, v, hue, span = span).to(Space.SRGB)
                        lin[0] = Convert.srgbToLinear(c.c1); lin[1] = Convert.srgbToLinear(c.c2); lin[2] = Convert.srgbToLinear(c.c3)
                        plane != Plane.HCT || u * span <= hctEdge + HctEdge.SLACK
                    }
                    Plane.LCH -> {
                        Convert.lchToLinear((1 - v) * 100, u * span, hue, target, inT)
                        Convert.lchToLinear((1 - v) * 100, u * span, hue, Gamut.SRGB, lin)
                        GamutEdge.inUnit(inT, 1e-6)
                    }
                }
                if (!inside && !bleed) {
                    out[i] = 0f; out[i + 1] = 0f; out[i + 2] = 0f; out[i + 3] = 0f
                    continue
                }
                out[i] = lin[0].toFloat(); out[i + 1] = lin[1].toFloat(); out[i + 2] = lin[2].toFloat(); out[i + 3] = 1f
            }
        }
    }

    /** As [track], but linear-light extended sRGB floats, RGBA, for a half-float bitmap. */
    fun trackLinear(base: Colour, channel: Int, w: Int, target: Gamut, out: FloatArray) {
        val ch = base.space.channels[channel]
        for (x in 0 until w) {
            val t = if (w == 1) 0.0 else x.toDouble() / (w - 1)
            val c = base.with(channel, ch.min + t * (ch.max - ch.min)).copy(alpha = 1.0)
            val m = (if (c.reachable(target)) c else c.mapped(target)).to(Space.SRGB_LINEAR)
            val i = x * 4
            out[i] = m.c1.toFloat(); out[i + 1] = m.c2.toFloat(); out[i + 2] = m.c3.toFloat(); out[i + 3] = 1f
        }
    }

    /**
     * For each of [w] positions along [channel]'s track, as [track] sweeps it, whether the colour
     * there is one [g] can show. Where it is not, the track draws a stand-in, and a slider hatches it.
     */
    fun trackInside(base: Colour, channel: Int, w: Int, g: Gamut, out: BooleanArray) {
        val ch = base.space.channels[channel]
        for (x in 0 until w) {
            val t = if (w == 1) 0.0 else x.toDouble() / (w - 1)
            out[x] = base.with(channel, ch.min + t * (ch.max - ch.min)).reachable(g)
        }
    }

    /**
     * The most chroma [plane] has at row [v] (0 at the top) and [hue] that [g] can show, in the
     * plane's own chroma: OKLCH's, CIE LCH's or HCT's. HCT is made from sRGB, so its edge is sRGB's
     * whatever [g] is. A plane without an edge gets its [Plane.maxChroma].
     */
    fun edgeChroma(plane: Plane, hue: Double, v: Double, g: Gamut): Double = when (plane) {
        Plane.OKLCH -> GamutEdge.maxChroma(1 - v, hue, g)
        Plane.LCH -> {
            val l = 100.0 * (1 - v)
            if (l <= 0.0 || l >= 100.0) 0.0 else {
                val lin = DoubleArray(3)
                var lo = 0.0; var hi = plane.maxChroma
                repeat(24) {
                    val mid = (lo + hi) / 2
                    Convert.lchToLinear(l, mid, hue, g, lin)
                    if (GamutEdge.inUnit(lin, 1e-9)) lo = mid else hi = mid
                }
                lo
            }
        }
        Plane.HCT -> HctEdge.maxChroma(hue, (1 - v) * 100)
        else -> plane.maxChroma
    }

    /**
     * The edge of [g] on [plane] at [hue], as u (0 to 1 across [span]) for each of [rows] rows
     * spread evenly from v = [v0] to v = [v0] + [part]; the whole plane, top to bottom, by default.
     */
    fun fence(
        hue: Double, g: Gamut, rows: Int, plane: Plane = Plane.OKLCH, span: Double = plane.maxChroma,
        v0: Double = 0.0, part: Double = 1.0,
    ): DoubleArray {
        val out = DoubleArray(rows)
        // HSV and HSL are sRGB itself: the whole square is inside sRGB.
        if (!plane.hasEdge) return out.also { it.fill(1.0) }
        for (i in 0 until rows) {
            val v = v0 + part * (if (rows == 1) 0.0 else i.toDouble() / (rows - 1))
            out[i] = edgeChroma(plane, hue, v, g) / span
        }
        return out
    }

    /** The chroma span that just holds [g] at [hue], with a margin, so the gamut fills a plane's width. */
    fun span(plane: Plane, hue: Double, g: Gamut): Double {
        if (!plane.hasEdge) return plane.maxChroma
        val e = fence(hue, g, 33, plane)
        return (e.max() * plane.maxChroma * 1.08).coerceIn(plane.maxChroma * 0.2, plane.maxChroma)
    }

    private fun encode(lin: DoubleArray, target: Gamut, out: DoubleArray) {
        for (k in 0..2) {
            val v = lin[k].coerceIn(0.0, 1.0)
            out[k] = if (target == Gamut.REC2020) Convert.linearToRec2020(v) else Convert.linearToSrgb(v)
        }
    }

    private fun Double.byte(): Byte = (this.coerceIn(0.0, 1.0) * 255).roundToInt().toByte()
}
