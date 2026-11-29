package com.wasimaster.wmchroma.engine.mix

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.normHue

/** Which way round the wheel a hue travels, as CSS names it. */
enum class HuePath { SHORTER, LONGER, INCREASING, DECREASING }

object Mix {
    /**
     * [a] to [b] at [t], interpolated in [space] as CSS `color-mix()` does: premultiplied alpha,
     * hue by [path], a powerless hue taking the other colour's.
     */
    fun lerp(a: Colour, b: Colour, t: Double, space: Space = Space.OKLAB, path: HuePath = HuePath.SHORTER): Colour {
        val x = a.to(space); val y = b.to(space)
        val hi = space.hueIndex
        val alpha = x.alpha + (y.alpha - x.alpha) * t
        val out = DoubleArray(3)
        for (i in 0..2) {
            if (i == hi) {
                var h1 = x[i]; var h2 = y[i]
                if (h1.isNaN() && h2.isNaN()) { out[i] = Double.NaN; continue }
                if (h1.isNaN()) h1 = h2
                if (h2.isNaN()) h2 = h1
                out[i] = normHue(hueLerp(h1, h2, t, path))
            } else {
                // Premultiply by alpha so a transparent end does not drag the colour toward black.
                val p1 = x[i] * x.alpha; val p2 = y[i] * y.alpha
                val p = p1 + (p2 - p1) * t
                out[i] = if (alpha > 0) p / alpha else p
            }
        }
        return Colour(space, out[0], out[1], out[2], alpha)
    }

    private fun hueLerp(h1: Double, h2: Double, t: Double, path: HuePath): Double {
        var d = h2 - h1
        when (path) {
            HuePath.SHORTER -> { if (d > 180) d -= 360 else if (d < -180) d += 360 }
            HuePath.LONGER -> { if (d in 0.0..180.0 && d != 0.0) d -= 360 else if (d > -180 && d < 0) d += 360 }
            HuePath.INCREASING -> if (d < 0) d += 360
            HuePath.DECREASING -> if (d > 0) d -= 360
        }
        return h1 + d * t
    }

    /**
     * Paint-like mixing, by [Spectral]: blue and yellow paints make green here, where an RGB
     * average makes grey. It knows a paint only by its colour, not by its pigment, so it is shown
     * as "paint-like", not as a prediction. [parts] are colours with their amounts, which need
     * not add up to one.
     */
    fun paint(parts: List<Pair<Colour, Double>>): Colour {
        val live = parts.filter { it.second > 0 }
        require(live.isNotEmpty()) { "nothing to mix" }
        // One colour alone is left exactly as it is.
        live.first().first.let { only -> if (live.all { it.first == only }) return alone(only) }
        val out = DoubleArray(3)
        Spectral.mix(live.map { Spectral.pigment(it.first) }, DoubleArray(live.size) { live[it].second }, out)
        return fromLinear(out)
    }

    /** One paint by itself: its own colour, opaque and inside sRGB. */
    private fun alone(c: Colour): Colour = c.mapped(Gamut.SRGB).to(Space.SRGB).copy(alpha = 1.0)

    /** Linear sRGB as a colour inside sRGB: vivid mixes can land a little past its edge. */
    private fun fromLinear(lin: DoubleArray): Colour =
        Colour(Space.SRGB_LINEAR, lin[0], lin[1], lin[2]).mapped(Gamut.SRGB).to(Space.SRGB)

    /** Whole-number parts of each paint, the colour they make, and how far that is from the target. */
    class Recipe(val parts: List<Int>, val colour: Colour, val de2000: Double)

    /**
     * The mix of [paints] that comes closest to [target] by ΔE 2000, in whole parts from 0 to
     * [maxParts] of each, under the same paint-like model as [paint]. Every combination is tried,
     * so it is exact within that grid; the grid is coarser when there are more paints, to keep the
     * search under about 120,000 mixes. Null when there are no paints.
     */
    fun recipe(target: Colour, paints: List<Colour>, maxParts: Int = if (paints.size <= 4) 10 else 6): Recipe? {
        if (paints.isEmpty()) return null
        val n = paints.size.coerceAtMost(6)
        // Each paint's spectrum is worked out once.
        val pigments = List(n) { Spectral.pigment(paints[it]) }
        val aim = target.to(Space.LAB)
        val amounts = DoubleArray(n)
        val parts = IntArray(n)
        var best: IntArray? = null
        var bestDe = Double.MAX_VALUE
        var bestColour: Colour? = null
        val mix = DoubleArray(3)
        while (true) {
            // Next combination, counting in base maxParts + 1.
            var i = 0
            while (i < n && parts[i] == maxParts) { parts[i] = 0; i++ }
            if (i == n) break
            parts[i]++
            // A combination that is a multiple of a smaller one makes the same colour; skip it.
            if (gcd(parts) > 1) continue
            // One part in all is one paint by itself, as in [paint].
            val c = if (parts.sum() == 1) alone(paints[parts.indexOf(1)]) else {
                for (j in 0 until n) amounts[j] = parts[j].toDouble()
                Spectral.mix(pigments, amounts, mix)
                fromLinear(mix)
            }
            val de = Difference.de2000(c, aim)
            if (de < bestDe) { bestDe = de; best = parts.copyOf(); bestColour = c }
        }
        val b = best ?: return null
        return Recipe(b.toList() + List(paints.size - n) { 0 }, bestColour!!, bestDe)
    }

    private fun gcd(xs: IntArray): Int {
        var g = 0
        for (x in xs) { var a = g; var b = x; while (b != 0) { val t = a % b; a = b; b = t }; g = a }
        return g
    }
}

/** A gradient's stop: a colour at a position from 0 to 1. */
data class Stop(val colour: Colour, val at: Double)

/** Samples of a multi-stop gradient, interpolated in [space] along [path]. */
fun sampleGradient(stops: List<Stop>, n: Int, space: Space, path: HuePath = HuePath.SHORTER): List<Colour> {
    require(stops.isNotEmpty())
    val s = stops.sortedBy { it.at }
    return (0 until n).map { i ->
        val t = if (n == 1) 0.0 else i.toDouble() / (n - 1)
        when {
            t <= s.first().at -> s.first().colour
            t >= s.last().at -> s.last().colour
            else -> {
                val k = s.indexOfLast { it.at <= t }
                val a = s[k]; val b = s[k + 1]
                val local = if (b.at - a.at < 1e-9) 0.0 else (t - a.at) / (b.at - a.at)
                Mix.lerp(a.colour, b.colour, local, space, path)
            }
        }
    }
}
