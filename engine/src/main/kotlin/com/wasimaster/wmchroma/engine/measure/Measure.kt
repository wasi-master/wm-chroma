package com.wasimaster.wmchroma.engine.measure

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.deltaEOk
import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.engine.platform.toDegrees
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** How far apart two colours look. */
object Difference {
    /** CIE 1976: plain distance in Lab. */
    fun de76(a: Colour, b: Colour): Double {
        val x = a.to(Space.LAB); val y = b.to(Space.LAB)
        return sqrt((x.c1 - y.c1).pow(2) + (x.c2 - y.c2).pow(2) + (x.c3 - y.c3).pow(2))
    }

    /** CIEDE2000, as Sharma, Wu and Dalal (2005) give it, with kL = kC = kH = 1. */
    fun de2000(a: Colour, b: Colour): Double {
        val x = a.to(Space.LAB); val y = b.to(Space.LAB)
        val l1 = x.c1; val a1 = x.c2; val b1 = x.c3
        val l2 = y.c1; val a2 = y.c2; val b2 = y.c3
        val c1 = hypot(a1, b1); val c2 = hypot(a2, b2)
        val cBar = (c1 + c2) / 2
        val c7 = cBar.pow(7)
        val g = 0.5 * (1 - sqrt(c7 / (c7 + 25.0.pow(7))))
        val a1p = (1 + g) * a1; val a2p = (1 + g) * a2
        val c1p = hypot(a1p, b1); val c2p = hypot(a2p, b2)
        fun hp(bb: Double, ap: Double): Double {
            if (bb == 0.0 && ap == 0.0) return 0.0
            val h = toDegrees(atan2(bb, ap))
            return if (h < 0) h + 360 else h
        }
        val h1p = hp(b1, a1p); val h2p = hp(b2, a2p)
        val dLp = l2 - l1
        val dCp = c2p - c1p
        val dhp = when {
            c1p * c2p == 0.0 -> 0.0
            abs(h2p - h1p) <= 180 -> h2p - h1p
            h2p - h1p > 180 -> h2p - h1p - 360
            else -> h2p - h1p + 360
        }
        val dHp = 2 * sqrt(c1p * c2p) * sin(toRadians(dhp / 2))
        val lBarp = (l1 + l2) / 2
        val cBarp = (c1p + c2p) / 2
        val hBarp = when {
            c1p * c2p == 0.0 -> h1p + h2p
            abs(h1p - h2p) <= 180 -> (h1p + h2p) / 2
            h1p + h2p < 360 -> (h1p + h2p + 360) / 2
            else -> (h1p + h2p - 360) / 2
        }
        val t = 1 - 0.17 * cos(toRadians(hBarp - 30)) + 0.24 * cos(toRadians(2 * hBarp)) +
            0.32 * cos(toRadians(3 * hBarp + 6)) - 0.20 * cos(toRadians(4 * hBarp - 63))
        val dTheta = 30 * exp(-((hBarp - 275) / 25).pow(2))
        val cBarp7 = cBarp.pow(7)
        val rc = 2 * sqrt(cBarp7 / (cBarp7 + 25.0.pow(7)))
        val sl = 1 + 0.015 * (lBarp - 50).pow(2) / sqrt(20 + (lBarp - 50).pow(2))
        val sc = 1 + 0.045 * cBarp
        val sh = 1 + 0.015 * cBarp * t
        val rt = -sin(toRadians(2 * dTheta)) * rc
        return sqrt((dLp / sl).pow(2) + (dCp / sc).pow(2) + (dHp / sh).pow(2) + rt * (dCp / sc) * (dHp / sh))
    }

    /** Distance in OKLab, scaled by 100 so it reads on the same footing as the others. */
    fun deOk(a: Colour, b: Colour): Double = deltaEOk(a, b) * 100

    /** What a ΔE 2000 means to an eye, in the words the trade uses. */
    fun reading(de2000: Double): Reading = when {
        de2000 < 1.0 -> Reading.SAME
        de2000 < 2.0 -> Reading.CLOSE_LOOK
        de2000 < 3.5 -> Reading.GLANCE
        de2000 < 5.0 -> Reading.CLEAR
        else -> Reading.DIFFERENT
    }

    enum class Reading { SAME, CLOSE_LOOK, GLANCE, CLEAR, DIFFERENT }
}

/** A contrast measure and the levels that matter. */
enum class Method { WCAG, APCA }

/**
 * WCAG 2 contrast ratio and APCA lightness contrast. Translucent colours are first laid over
 * what they sit on, as a screen would show them.
 */
object Contrast {
    fun luminance(c: Colour): Double {
        val l = c.mapped(Gamut.SRGB).to(Space.SRGB_LINEAR)
        return 0.2126729 * l.c1 + 0.7151522 * l.c2 + 0.0721750 * l.c3
    }

    /** [fg] composited over the opaque [bg], in sRGB, as browsers blend. */
    fun over(fg: Colour, bg: Colour): Colour {
        if (fg.alpha >= 1.0) return fg
        val f = fg.mapped(Gamut.SRGB); val b = bg.mapped(Gamut.SRGB)
        val a = fg.alpha
        return Colour.srgb(f.c1 * a + b.c1 * (1 - a), f.c2 * a + b.c2 * (1 - a), f.c3 * a + b.c3 * (1 - a))
    }

    fun wcag(fg: Colour, bg: Colour): Double {
        val a = luminance(over(fg, bg)); val b = luminance(bg.copy(alpha = 1.0))
        val hi = maxOf(a, b); val lo = minOf(a, b)
        return (hi + 0.05) / (lo + 0.05)
    }

    /**
     * WCAG 2 levels are thresholds on the exact ratio. A ratio of 4.499 fails AA even though it
     * would print as 4.5, so the check never rounds.
     */
    fun wcagLevel(ratio: Double, large: Boolean = false): String = when {
        ratio >= (if (large) 4.5 else 7.0) -> "AAA"
        ratio >= (if (large) 3.0 else 4.5) -> "AA"
        else -> "Fail"
    }

    /** Shown to one decimal, cut rather than rounded, so a fail never displays as a pass. */
    fun wcagText(ratio: Double): String = (kotlin.math.floor(ratio * 10) / 10).let { fixed(it, 1) } + ":1"

    /**
     * APCA Lc, the 0.0.98G-4g constants published in the W3C silver draft, computed from the
     * published formula. Positive is dark text on light; negative is light on dark.
     */
    fun apca(text: Colour, bg: Colour): Double {
        fun y(c: Colour): Double {
            val s = c.mapped(Gamut.SRGB)
            val v = 0.2126729 * s.c1.coerceIn(0.0, 1.0).pow(2.4) + 0.7151522 * s.c2.coerceIn(0.0, 1.0).pow(2.4) + 0.0721750 * s.c3.coerceIn(0.0, 1.0).pow(2.4)
            return if (v < 0.022) v + (0.022 - v).pow(1.414) else v
        }
        val yt = y(over(text, bg)); val yb = y(bg.copy(alpha = 1.0))
        if (abs(yb - yt) < 0.0005) return 0.0
        return if (yb > yt) {
            val sapc = (yb.pow(0.56) - yt.pow(0.57)) * 1.14
            if (sapc < 0.1) 0.0 else (sapc - 0.027) * 100
        } else {
            val sapc = (yb.pow(0.65) - yt.pow(0.62)) * 1.14
            if (sapc > -0.1) 0.0 else (sapc + 0.027) * 100
        }
    }

    fun measure(method: Method, fg: Colour, bg: Colour): Double = when (method) {
        Method.WCAG -> wcag(fg, bg)
        Method.APCA -> abs(apca(fg, bg))
    }

    /** Which of the pair moves when contrast is fixed. */
    enum class Side { FOREGROUND, BACKGROUND }

    /**
     * The smallest change of OKLCH lightness to [side] that reaches [target], keeping its hue
     * and as much chroma as the screen allows. Null when no lightness reaches it.
     */
    fun fix(fg: Colour, bg: Colour, target: Double, method: Method = Method.WCAG, side: Side = Side.FOREGROUND): Colour? {
        val moving = if (side == Side.FOREGROUND) fg else bg
        val ok = moving.oklch
        val h = if (ok.c3.isNaN()) 0.0 else ok.c3
        // Chroma comes down to the sRGB edge at each lightness, so the hue stays exactly where it was.
        fun at(l: Double): Colour = Colour(Space.OKLCH, l, minOf(ok.c2, GamutEdge.maxChroma(l, h, Gamut.SRGB)), ok.c3, moving.alpha)
        fun score(c: Colour) = if (side == Side.FOREGROUND) measure(method, c, bg) else measure(method, fg, c.copy(alpha = 1.0))
        if (score(moving) >= target) return moving
        var best: Colour? = null
        var bestMove = Double.MAX_VALUE
        for (end in listOf(0.0, 1.0)) {
            if (score(at(end)) < target) continue
            var lo = ok.c1; var hi = end
            repeat(40) {
                val mid = (lo + hi) / 2
                if (score(at(mid)) >= target) hi = mid else lo = mid
            }
            val move = abs(hi - ok.c1)
            if (move < bestMove) { bestMove = move; best = at(hi) }
        }
        return best
    }
}
