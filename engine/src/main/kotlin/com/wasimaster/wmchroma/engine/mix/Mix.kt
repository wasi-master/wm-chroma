package com.wasimaster.wmchroma.engine.mix

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.normHue
import kotlin.math.sqrt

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
     * Paint-like mixing: Kubelka-Munk on each linear channel, treating each as a band of the
     * spectrum. Blue and yellow paints make green here, where an RGB average makes grey. Three
     * bands are coarse, so it is shown as "paint-like", not as a pigment prediction.
     * [parts] are colours with their amounts; amounts need not sum to one.
     */
    fun paint(parts: List<Pair<Colour, Double>>): Colour {
        val total = parts.sumOf { it.second.coerceAtLeast(0.0) }
        require(total > 0) { "nothing to mix" }
        val ks = DoubleArray(3)
        for ((c, amount) in parts) {
            val w = amount.coerceAtLeast(0.0) / total
            val lin = c.mapped(Gamut.SRGB).to(Space.SRGB_LINEAR)
            for (k in 0..2) {
                val r = lin[k].coerceIn(0.001, 0.999)
                ks[k] += w * (1 - r) * (1 - r) / (2 * r)
            }
        }
        val o = DoubleArray(3) { k -> 1 + ks[k] - sqrt(ks[k] * ks[k] + 2 * ks[k]) }
        return Colour(Space.SRGB_LINEAR, o[0], o[1], o[2]).to(Space.SRGB)
    }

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
        // Each paint's K/S per band, worked out once.
        val ks = Array(n) { i ->
            val lin = paints[i].mapped(Gamut.SRGB).to(Space.SRGB_LINEAR)
            DoubleArray(3) { k -> val r = lin[k].coerceIn(0.001, 0.999); (1 - r) * (1 - r) / (2 * r) }
        }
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
            val total = parts.sum().toDouble()
            // A combination that is a multiple of a smaller one makes the same colour; skip it.
            if (gcd(parts) > 1) continue
            for (k in 0..2) { var sum = 0.0; for (j in 0 until n) sum += parts[j] * ks[j][k]; mix[k] = sum / total }
            val c = Colour(Space.SRGB_LINEAR, 1 + mix[0] - sqrt(mix[0] * mix[0] + 2 * mix[0]), 1 + mix[1] - sqrt(mix[1] * mix[1] + 2 * mix[1]), 1 + mix[2] - sqrt(mix[2] * mix[2] + 2 * mix[2]))
            val de = Difference.de2000(c, target)
            if (de < bestDe) { bestDe = de; best = parts.copyOf(); bestColour = c }
        }
        val b = best ?: return null
        return Recipe(b.toList() + List(paints.size - n) { 0 }, bestColour!!.to(Space.SRGB), bestDe)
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
