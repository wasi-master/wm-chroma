package com.wasimaster.wmchroma.engine.mix

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.platform.Heap
import kotlin.math.abs
import kotlin.math.max

/**
 * Turns gaps of any shape (eased, hinted, or mixed in another space) into plain sRGB stops that
 * look the same. No format has a curve between two stops, and only CSS has hints and spaces, so
 * this is the one list that CSS, Compose, SVG and the app's own drawing can all be given.
 *
 * A stop goes where the plain blend is furthest from the real one, again and again, until no
 * place is off by more than [SEEN] or [MOST] stops have been added. Being spent on the worst
 * place first, the cap costs the least it can when it is reached.
 *
 * CSS and Compose mix premultiplied alpha; SVG mixes colour and opacity apart. The list is
 * checked both ways, so it looks the same in all of them.
 */
internal object EaseBake {
    /** A level and a half of 8-bit colour: under what an eye finds in a smooth blend. */
    const val SEEN = 1.5 / 255

    /** The most stops added to one gradient, over its own. */
    const val MOST = 96

    /** Stretches shorter than this share of the line are left alone: about a pixel on a phone. */
    private const val SHORT = 0.001

    /** How many places are checked along each stretch: the middle, where an S-curve is right, and three either side, where it is not. */
    private const val PROBES = 7

    /** How close to a transparent stop its gap's colour is read. */
    private const val EDGE = 1e-4

    /** A stretch of gap [gap] from [u0] to [u1], and the place along it ([at], where the colour should be [there]) that a plain blend gets most wrong. */
    private class Piece(val gap: Int, val u0: Double, val a: Colour, val u1: Double, val b: Colour, val worst: Double, val at: Double, val there: Colour)

    /**
     * The stops that look like [sorted], whose colour [u] of the way along gap k is [mix] (k, u).
     * With [fit] every colour is mapped into sRGB, as the app shows it; without, colours outside
     * sRGB stay outside it.
     */
    fun stops(sorted: List<GradientStop>, space: Space, path: HuePath, fit: Boolean, mix: (gap: Int, u: Double) -> Colour): List<GradientStop> {
        fun rgb(c: Colour) = if (fit) c.mapped(Gamut.SRGB) else c.to(Space.SRGB)
        if (sorted.size < 2) return sorted.map { GradientStop(rgb(it.colour), it.at) }

        fun piece(gap: Int, u0: Double, a: Colour, u1: Double, b: Colour): Piece {
            var worst = 0.0
            var at = u0
            var there = a
            if ((sorted[gap + 1].at - sorted[gap].at) * (u1 - u0) >= SHORT) for (i in 1..PROBES) {
                val s = i / (PROBES + 1.0)
                val u = u0 + (u1 - u0) * s
                val want = rgb(mix(gap, u))
                val off = miss(want, a, b, s)
                if (off > worst) { worst = off; at = u; there = want }
            }
            return Piece(gap, u0, a, u1, b, worst, at, there)
        }

        val pieces = Heap(compareByDescending<Piece> { it.worst })
        for (k in 0 until sorted.lastIndex) {
            val a = sorted[k].colour
            val b = sorted[k + 1].colour
            // A clear stop has no colour of its own when alpha is premultiplied, but SVG would
            // blend towards whatever it was given, so it takes the colour its gap fades from.
            val first = if (a.alpha <= 0.0 && b.alpha > 0.0) rgb(Mix.lerp(a, b, EDGE, space, path)).copy(alpha = 0.0) else rgb(a)
            val last = if (b.alpha <= 0.0 && a.alpha > 0.0) rgb(Mix.lerp(a, b, 1 - EDGE, space, path)).copy(alpha = 0.0) else rgb(b)
            pieces += piece(k, 0.0, first, 1.0, last)
        }
        var added = 0
        while (added < MOST) {
            val p = pieces.poll() ?: break
            if (p.worst <= SEEN) { pieces += p; break }
            pieces += piece(p.gap, p.u0, p.a, p.at, p.there)
            pieces += piece(p.gap, p.at, p.there, p.u1, p.b)
            added++
        }

        val out = ArrayList<GradientStop>()
        // Neighbouring stretches share their ends: each is written once, unless the colour jumps there.
        fun add(c: Colour, at: Double) {
            val before = out.lastOrNull()
            if (before == null || before.at != at || before.colour != c) out += GradientStop(c, at)
        }
        fun place(gap: Int, u: Double) = if (u >= 1.0) sorted[gap + 1].at else sorted[gap].at + (sorted[gap + 1].at - sorted[gap].at) * u
        for (p in pieces.sortedWith(compareBy<Piece> { it.gap }.thenBy { it.u0 })) {
            add(p.a, place(p.gap, p.u0))
            add(p.b, place(p.gap, p.u1))
        }
        return out
    }

    /** How far a plain blend from [a] to [b], [s] of the way along, is from [want]: the worse of mixing premultiplied and not. */
    private fun miss(want: Colour, a: Colour, b: Colour, s: Double): Double {
        val alpha = a.alpha + (b.alpha - a.alpha) * s
        var worst = 0.0
        for (i in 0..2) {
            val apart = a[i] + (b[i] - a[i]) * s
            val together = if (alpha > 0) (a[i] * a.alpha + (b[i] * b.alpha - a[i] * a.alpha) * s) / alpha else apart
            worst = max(worst, max(seen(want[i], want.alpha, apart, alpha), seen(want[i], want.alpha, together, alpha)))
        }
        return worst
    }

    /** How different one channel looks in two see-through colours, over black or over white, whichever shows it more. */
    private fun seen(v: Double, alpha: Double, w: Double, beta: Double): Double {
        val onBlack = v * alpha - w * beta
        return max(abs(onBlack), abs(onBlack - (alpha - beta)))
    }
}
