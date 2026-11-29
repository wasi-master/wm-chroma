package com.wasimaster.wmchroma.engine.image

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.HctEdge
import com.wasimaster.wmchroma.engine.Okhsl
import com.wasimaster.wmchroma.engine.Okhsv
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * The 2-D surfaces a picker drags over. Each maps (u, v), both 0 to 1 with v = 0 at the top, to
 * a colour at a fixed third coordinate: the hue for the squares and chroma planes, the
 * saturation for the spectrum, the lightness for Okhsl.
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

    /**
     * Every hue across, saturation up, at one Okhsl lightness: all of sRGB that looks that light,
     * and nothing else. A grey on it keeps the hue it was picked at, so the thumb stays put.
     */
    OKHSL("okhsl", Space.OKLCH),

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

    /** True when the coordinate held fixed is the hue (every plane but the spectrum and Okhsl). */
    val fixesHue: Boolean get() = this != SPECTRUM && this != OKHSL

    /** The coordinate this plane holds fixed for [c]: its hue, the spectrum's saturation or Okhsl's lightness. */
    fun fixedOf(c: Colour, fallbackHue: Double): Double {
        // Read back from a colour, the last bit can change; rounded, the plane stays the same picture.
        if (this == OKHSL) return round(Okhsl.lightness(c) * 1e12) / 1e12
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
        // The plane's own hue, kept on a grey, and 360 kept apart from 0: they are opposite sides.
        OKHSL -> Okhsl.toOklch(u * 360, 1 - v, hue, alpha).let { if (u <= 0.0 || u >= 1.0 || it.c3.isNaN()) it.copy(c3 = u * 360) else it }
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
            OKHSL -> (if (s.c3.isNaN()) 0.0 else if (s.c3 in 0.0..360.0) s.c3 else normHue(s.c3)) / 360 to 1 - Okhsl.of(s).first
            HCT -> s.c2 / span to 1 - s.c3 / 100
            SPECTRUM -> (if (s.c1.isNaN()) 0.0 else s.c1) / 360 to 1 - s.c3
        }
    }

    /** True when [c] lies past this plane's sides, so a thumb for it can only sit on the side. */
    fun isOutside(c: Colour, span: Double = maxChroma): Boolean {
        // Okhsl holds exactly sRGB. Its fitted edge strays furthest at blue, so sRGB itself is asked.
        if (this == OKHSL) return !c.inGamut(Gamut.SRGB, 1e-4)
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
        renderFast(plane, hue, w, h, target, span, u0, v0, part, bleed, Output.BYTES, bytes = out)
    }

    /**
     * One slider's track: [channel] of [base]'s space swept from its minimum to its maximum
     * across [w] pixels. Colours the gamut cannot show are drawn mapped into it, and [inside]
     * (if given) says which pixels were real.
     */
    fun track(base: Colour, channel: Int, w: Int, target: Gamut, out: ByteArray, inside: BooleanArray? = null) {
        val ch = base.space.channels[channel]
        track(w, target, out, inside) { t -> base.with(channel, ch.min + t * (ch.max - ch.min)).copy(alpha = 1.0) }
    }

    /** As [track], for a coordinate no space has: [colourAt] gives the colour from 0 at the start to 1 at the end. */
    fun track(w: Int, target: Gamut, out: ByteArray, inside: BooleanArray? = null, colourAt: (Double) -> Colour) {
        val o = DoubleArray(3)
        val lin = DoubleArray(3)
        for (x in 0 until w) {
            val c = colourAt(if (w == 1) 0.0 else x.toDouble() / (w - 1))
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
        renderFast(plane, hue, w, h, target, span, u0, v0, part, bleed, Output.FLOATS, floats = out)
    }

    /**
     * As [renderLinear], but straight into half-float bits, RGBA, ready to copy into an
     * `RGBA_F16` bitmap: no float picture made first and no second pass to convert it.
     */
    fun renderHalf(
        plane: Plane, hue: Double, w: Int, h: Int, target: Gamut, out: ShortArray, span: Double = plane.maxChroma,
        u0: Double = 0.0, v0: Double = 0.0, part: Double = 1.0, bleed: Boolean = false,
    ) {
        require(out.size >= w * h * 4)
        renderFast(plane, hue, w, h, target, span, u0, v0, part, bleed, Output.HALVES, halves = out)
    }

    /** As [track], but linear-light extended sRGB floats, RGBA, for a half-float bitmap. */
    fun trackLinear(base: Colour, channel: Int, w: Int, target: Gamut, out: FloatArray) {
        val ch = base.space.channels[channel]
        trackLinear(w, target, out) { t -> base.with(channel, ch.min + t * (ch.max - ch.min)).copy(alpha = 1.0) }
    }

    /** As [trackLinear], for a coordinate no space has, as the [track] that takes colours. */
    fun trackLinear(w: Int, target: Gamut, out: FloatArray, colourAt: (Double) -> Colour) {
        for (x in 0 until w) {
            val c = colourAt(if (w == 1) 0.0 else x.toDouble() / (w - 1))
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
            val r = toRadians(hue)
            Fast.lchMaxChroma(100.0 * (1 - v), kotlin.math.cos(r), kotlin.math.sin(r), g, plane.maxChroma, 1e-9)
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
        // HSV, HSL and their kin are sRGB itself: the whole square is inside sRGB.
        if (!plane.hasEdge) return out.also { it.fill(1.0) }
        // HCT's edge is a solve per row, worth spreading over the cores; the others are a few microseconds in all.
        Fast.rows(rows, if (plane == Plane.HCT) rows * 400 else rows) { from, to ->
            for (i in from until to) {
                val v = v0 + part * (if (rows == 1) 0.0 else i.toDouble() / (rows - 1))
                out[i] = edgeChroma(plane, hue, v, g) / span
            }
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
