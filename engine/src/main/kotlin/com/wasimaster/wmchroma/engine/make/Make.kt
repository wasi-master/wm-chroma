package com.wasimaster.wmchroma.engine.make

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.deltaEOk
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.engine.platform.fixed
import kotlin.math.abs
import kotlin.random.Random

/** Colour harmonies, as hue offsets on the OKLCH wheel, where equal steps look equal. */
enum class Rule(val id: String, val offsets: List<Double>) {
    COMPLEMENTARY("complementary", listOf(0.0, 180.0)),
    ANALOGOUS("analogous", listOf(-30.0, 0.0, 30.0)),
    TRIADIC("triadic", listOf(0.0, 120.0, 240.0)),
    SPLIT("split", listOf(0.0, 150.0, 210.0)),
    TETRADIC("tetradic", listOf(0.0, 60.0, 180.0, 240.0)),
    SQUARE("square", listOf(0.0, 90.0, 180.0, 270.0)),
    MONOCHROMATIC("monochromatic", listOf(0.0, 0.0, 0.0, 0.0, 0.0)),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: COMPLEMENTARY
    }
}

object Harmony {
    /**
     * [base] and its partners under [rule], each at [base]'s lightness and chroma where the
     * gamut allows and mapped into [gamut] where it does not. Monochromatic spreads lightness instead.
     */
    fun of(base: Colour, rule: Rule, gamut: Gamut = Gamut.SRGB): List<Colour> {
        val ok = base.oklch
        val h = ok.hueOr(0.0)
        if (rule == Rule.MONOCHROMATIC) {
            val ls = listOf(-0.30, -0.15, 0.0, 0.12, 0.24).map { (ok.c1 + it).coerceIn(0.12, 0.97) }
            return ls.mapIndexed { i, l -> if (i == 2) base else fit(Colour(Space.OKLCH, l, ok.c2, ok.c3, base.alpha), gamut) }
        }
        return rule.offsets.map { off -> if (off == 0.0) base else fit(Colour(Space.OKLCH, ok.c1, ok.c2, normHue(h + off), base.alpha), gamut) }
    }

    private fun fit(c: Colour, g: Gamut) = if (c.inGamut(g)) c else c.mapped(g).to(Space.OKLCH)
}

/** One step of a scale, with the name a design system would give it. */
data class Step(val name: String, val colour: Colour, val isBase: Boolean = false)

object Scale {
    // Tailwind v4's lightness ladder and its chroma curve relative to the peak, read off its red.
    private val TW_NAMES = listOf("50", "100", "200", "300", "400", "500", "600", "700", "800", "900", "950")
    private val TW_L = listOf(0.971, 0.936, 0.885, 0.808, 0.704, 0.637, 0.577, 0.505, 0.444, 0.396, 0.258)
    private val TW_C = listOf(0.013, 0.032, 0.062, 0.114, 0.191, 0.237, 0.245, 0.213, 0.177, 0.141, 0.092).map { it / 0.245 }

    /** How far, in OKLCH lightness, a colour may sit from its step's usual place before it is worth saying so. */
    const val FAR = 0.1

    /** The least lightness between two steps either side of a pinned colour, while there is room for it. */
    private const val ROOM = 0.02

    /** The names of the 50 to 950 steps, for choosing which one a colour is pinned to. */
    val tailwindNames: List<String> get() = TW_NAMES

    /** The step whose usual lightness is nearest [base]'s: where [tailwind] puts it when no step is asked for. */
    fun nearest(base: Colour): Int {
        val l = base.oklch.c1
        return TW_L.indices.minBy { abs(TW_L[it] - l) }
    }

    /** The OKLCH lightness step [i] usually has. */
    fun usualLightness(i: Int): Double = TW_L[i]

    /**
     * A 50 to 950 ladder around [base], [base] itself standing in for the step closest to it, or
     * for step [pin] when one is given. A colour pinned away from its closest step stretches the
     * ladder on one side and squeezes it on the other, so lightness still falls at every step
     * (pure white or black leaves no room on one side, and those steps come out the same).
     *
     * [drift] turns the hue, in degrees: the light steps one way and the dark steps the other,
     * evenly from step to step. The end farther from [base] turns by all of it, the nearer end by
     * its share, and [base] not at all.
     */
    fun tailwind(base: Colour, gamut: Gamut = Gamut.SRGB, pin: Int? = null, drift: Double = 0.0): List<Step> {
        val ok = base.oklch
        val h = ok.hueOr(0.0)
        val near = nearest(base)
        val k = pin?.coerceIn(0, TW_L.lastIndex) ?: near
        val ladder = if (k == near) TW_L else through(base, k, gamut)
        val peak = if (TW_C[k] < 1e-6) ok.c2 else ok.c2 / TW_C[k]
        val reach = maxOf(k, TW_L.lastIndex - k)
        return TW_L.indices.map { i ->
            if (i == k) Step(TW_NAMES[i], base, isBase = true)
            else {
                val turn = drift * (k - i) / reach
                // A grey has no hue to turn, so it keeps none.
                val still = turn == 0.0 || ok.c3.isNaN()
                val c = minOf(peak * TW_C[i], GamutEdge.maxChroma(ladder[i], if (still) h else normHue(h + turn), gamut))
                Step(TW_NAMES[i], Colour(Space.OKLCH, ladder[i], c, if (still) ok.c3 else normHue(h + turn), base.alpha))
            }
        }
    }

    /**
     * The usual lightness ladder bent to pass through [base] at step [k]: each side keeps its
     * proportions between [base] and its end, and an end moves out only when [base] sits too near
     * it. A colour outside [gamut] is shown a little lighter or darker than it is written, so each
     * side starts from whichever of the two is nearer its end.
     */
    private fun through(base: Colour, k: Int, gamut: Gamut): List<Double> {
        val l = base.oklch.c1
        val seen = base.mapped(gamut).oklch.c1
        val top = maxOf(l, seen).coerceIn(0.0, 1.0)
        val bottom = minOf(l, seen).coerceIn(0.0, 1.0)
        val first = TW_L.first()
        val last = TW_L.last()
        val light = maxOf(first, top + minOf(ROOM * k, 0.8 * (1 - top)))
        val dark = minOf(last, bottom - minOf(ROOM * (TW_L.lastIndex - k), 0.8 * bottom))
        return TW_L.mapIndexed { i, usual ->
            when {
                i < k -> top + (light - top) * (usual - TW_L[k]) / (first - TW_L[k])
                i > k -> bottom - (bottom - dark) * (TW_L[k] - usual) / (TW_L[k] - last)
                else -> l
            }
        }
    }

    /** [n] steps mixed in OKLab from [base] toward [toward] (white for tints, black for shades, grey for tones). */
    fun toward(base: Colour, toward: Colour, n: Int): List<Colour> =
        (0 until n).map { i -> Mix.lerp(base, toward, i.toDouble() / n, Space.OKLAB) }

    fun tints(base: Colour, n: Int = 6) = toward(base, Colour.White, n)
    fun shades(base: Colour, n: Int = 6) = toward(base, Colour.Black, n)
    fun tones(base: Colour, n: Int = 6) = toward(base, Colour(Space.OKLCH, base.oklch.c1, 0.0, Double.NaN), n)

    /** For each WCAG ratio in [targets], the colour of [base]'s hue that reaches it against [bg]. */
    fun byContrast(base: Colour, bg: Colour, targets: List<Double>): List<Step> = targets.mapNotNull { t ->
        Contrast.fix(base, bg, t)?.let { Step(fixed(t, 1), it) }
    }
}

/** One place in a generated palette: a colour, and whether it is locked. */
data class Slot(val colour: Colour, val locked: Boolean = false)

/**
 * Random palettes that are pleasant more often than not: a harmony picks the hues, lightness is
 * spread so neighbours separate, and chroma stays where the gamut is comfortable. Locked slots
 * are kept, and the first locked colour sets the base hue. [variety] runs from 0 (calm) to 1 (wild).
 */
class Generator(seed: Long) {
    private val random = Random(seed)

    fun next(slots: List<Slot>, rule: Rule? = null, variety: Double = 0.5, gamut: Gamut = Gamut.SRGB): List<Slot> {
        if (slots.isEmpty()) return slots
        val locked = slots.filter { it.locked }.map { it.colour }
        val r = rule ?: Rule.entries[random.nextInt(Rule.entries.size - 1)]
        val baseHue = locked.firstOrNull()?.oklch?.hueOr(random.nextDouble(360.0)) ?: random.nextDouble(360.0)
        val free = slots.count { !it.locked }
        var best: List<Colour> = emptyList()
        var bestGap = -1.0
        for (attempt in 0 until 24) {
            val ls = spreadLightness(free)
            val made = (0 until free).map { i ->
                val off = r.offsets[i % r.offsets.size]
                val jitter = (random.nextDouble() - 0.5) * 30 * variety
                val h = normHue(baseHue + off + jitter)
                val l = ls[i]
                val cMax = GamutEdge.maxChroma(l, h, gamut)
                val c = cMax * (0.35 + random.nextDouble() * (0.35 + 0.3 * variety))
                Colour(Space.OKLCH, l, c, h)
            }
            val all = locked + made
            val gap = all.indices.flatMap { i -> (i + 1 until all.size).map { j -> deltaEOk(all[i], all[j]) } }.minOrNull() ?: 1.0
            if (gap > bestGap) { bestGap = gap; best = made }
            if (gap > 0.09) break
        }
        var k = 0
        return slots.map { if (it.locked) it else Slot(best[k++]) }
    }

    private fun spreadLightness(n: Int): List<Double> {
        val lo = 0.32 + random.nextDouble() * 0.1
        val hi = 0.86 + random.nextDouble() * 0.1
        val even = (0 until n).map { if (n == 1) (lo + hi) / 2 else lo + (hi - lo) * it / (n - 1) }
        return even.shuffled(random)
    }

    companion object {
        /** The same palette for everyone on a given day: [Daily]'s five, or a roll seeded by the day for other sizes. */
        fun daily(epochDay: Long, size: Int = 5): List<Colour> =
            if (size == 5) Daily.of(epochDay).colours
            else Generator(epochDay * 7919 + 17).next(List(size) { Slot(Colour.White) }).map { it.colour }
    }
}
