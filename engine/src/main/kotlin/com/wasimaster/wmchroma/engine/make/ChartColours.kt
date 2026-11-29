package com.wasimaster.wmchroma.engine.make

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.mix.HuePath
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Vision
import kotlin.math.abs
import kotlin.random.Random

/** One step between two colours, and whether it had to be [mapped] into sRGB. */
data class BetweenStep(val colour: Colour, val mapped: Boolean)

/** How far apart two colours of a set are, by their places in it, to one kind of [vision]. */
data class Gap(val first: Int, val second: Int, val vision: Kind, val de2000: Double)

/** Every pair of a set's colours, as each of [ChartColours.VISIONS] sees it. */
class Spread(val gaps: List<Gap>) {
    /** The closest pair of all, or null for fewer than two colours. */
    val smallest: Gap? = gaps.minByOrNull { it.de2000 }

    /** The closest pair to one kind of vision. */
    fun smallest(vision: Kind): Gap? = gaps.filter { it.vision == vision }.minByOrNull { it.de2000 }

    /** The pairs less than [below] apart, closest first. */
    fun clashes(below: Double = ChartColours.CLASH): List<Gap> = gaps.filter { it.de2000 < below }.sortedBy { it.de2000 }
}

/** Colours for categories, and how far apart they all are, the kept ones included. */
class Categories(val colours: List<Colour>, val spread: Spread)

/**
 * Colours for charts. Ramps are built in OKLCH with their lightness in even steps, so equal
 * changes in the numbers look equal, and come down to sRGB's edge in chroma alone, which leaves
 * lightness and hue where they are. Categories are picked to be as far apart as they can be, to
 * typical vision and to the three kinds of colour-vision deficiency.
 *
 * A chart's colours are opaque: a see-through colour given here is used as if it were solid.
 */
object ChartColours {
    const val MIN_STEPS = 3
    const val MAX_STEPS = 11
    const val MIN_CATEGORIES = 3
    const val MAX_CATEGORIES = 10

    /**
     * Two categories closer than this in ΔE 2000 clash. It is more than [Vision.confusable] asks,
     * since a chart's lines and small marks sit apart, where a difference is harder to see than
     * between two patches that touch.
     */
    const val CLASH = 10.0

    /** The kinds of vision categories are told apart by. */
    val VISIONS = listOf(Kind.NONE, Kind.PROTAN, Kind.DEUTAN, Kind.TRITAN)

    // Where a ramp's ends go when the colours given leave it to choose.
    private const val LIGHTEST = 0.96
    private const val DARKEST = 0.28

    /**
     * The least lightness a ramp through several colours covers. At 11 steps any less would put
     * the last two of a ramp that ends in black on the same 8-bit black.
     */
    private const val SPAN = 0.6

    /** The least lightness between the middle and the end of an arm. */
    private const val ARM = 0.3

    /** Below this chroma a colour counts as a grey, whose hue should not pull on its neighbours'. */
    private const val GREY = 0.02

    // ---- ramps ----

    /**
     * A ramp of [steps] from light to dark through [colours], its lightness in even steps.
     *
     * One colour is always a step of its own ramp: the others are spaced evenly from it, as far
     * apart as leaves both ends short of white and black. Several are taken from lightest to
     * darkest, each near its own lightness, and the ramp runs between the first and the last, or
     * a little past them when those are too alike to make one.
     */
    fun sequential(colours: List<Colour>, steps: Int): List<Colour> {
        require(colours.isNotEmpty()) { "no colours" }
        val n = steps.coerceIn(MIN_STEPS, MAX_STEPS)
        val stops = colours.map { solid(it).oklch }.sortedByDescending { it.c1 }
        val (top, bottom) = if (stops.size == 1) around(stops[0].c1, n) else widened(stops.first().c1, stops.last().c1)
        // Where each colour sits, from 0 at the light end to 1 at the dark end.
        val at = apart(stops.map { (top - it.c1) / (top - bottom) })
        return List(n) { i ->
            val t = i / (n - 1.0)
            along(stops, at, t, top, bottom)
        }
    }

    /** The two ends of the widest evenly stepped ramp of [n] that has [base] as one of its steps. */
    private fun around(base: Double, n: Int): Pair<Double, Double> {
        val top = maxOf(LIGHTEST, base)
        val bottom = minOf(DARKEST, base)
        // The step's size with the colour at place k: the side with less room for its steps decides.
        fun size(k: Int) = minOf(
            if (k > 0) (top - base) / k else Double.MAX_VALUE,
            if (k < n - 1) (base - bottom) / (n - 1 - k) else Double.MAX_VALUE,
        )
        val k = (0 until n).maxBy { size(it) }
        val d = size(k)
        return (base + k * d) to (base - (n - 1 - k) * d)
    }

    /** [top] and [bottom], moved out evenly until they are [SPAN] apart, more on one side where the other runs out. */
    private fun widened(top: Double, bottom: Double): Pair<Double, Double> {
        val missing = SPAN - (top - bottom)
        if (missing <= 0) return top to bottom
        val above = (LIGHTEST - top).coerceAtLeast(0.0)
        val below = (bottom - DARKEST).coerceAtLeast(0.0)
        val down = (missing - minOf(missing / 2, above)).coerceAtMost(below)
        val up = (missing - down).coerceAtMost(above)
        return (top + up) to (bottom - down)
    }

    /**
     * Rising places [xs], from 0 to 1, pushed apart where they are bunched, so that colours of
     * one lightness each get a stretch of the ramp.
     */
    private fun apart(xs: List<Double>): List<Double> {
        if (xs.size < 2) return xs
        val gap = 0.4 / (xs.size - 1)
        // Pushed along one way, then the other, and the two averaged, so a bunch opens about its middle.
        val on = xs.toDoubleArray()
        for (i in 1 until on.size) on[i] = maxOf(on[i], on[i - 1] + gap)
        val back = xs.toDoubleArray()
        for (i in back.size - 2 downTo 0) back[i] = minOf(back[i], back[i + 1] - gap)
        val out = xs.indices.map { (on[it] + back[it]) / 2 }
        // A bunch at an end can open past it; the whole row then shrinks to fit.
        val from = out.first(); val to = out.last()
        val lo = maxOf(0.0, from); val hi = minOf(1.0, to)
        return out.map { lo + (it - from) / (to - from) * (hi - lo) }
    }

    /** The colour at [t] on a ramp from lightness [top] to [bottom] whose [stops] sit at [at]. */
    private fun along(stops: List<Colour>, at: List<Double>, t: Double, top: Double, bottom: Double): Colour {
        val l = top + (bottom - top) * t
        if (t <= at.first()) {
            // Lighter than the first colour, the chroma fades out toward white.
            val edge = top + (bottom - top) * at.first()
            val fade = if (edge >= 1.0) 1.0 else ((1 - l) / (1 - edge)).coerceIn(0.0, 1.0)
            return held(l, stops.first().c2 * fade, stops.first().c3)
        }
        if (t >= at.last()) return held(l, stops.last().c2, stops.last().c3)
        val k = at.indexOfLast { it <= t }
        val a = stops[k]; val b = stops[k + 1]
        val c = Mix.lerp(a.hueBeside(b), b.hueBeside(a), (t - at[k]) / (at[k + 1] - at[k]), Space.OKLCH)
        return held(l, c.c2, c.c3)
    }

    /** This colour with no hue when it is close to grey and [other] is not, so a mix of the two takes [other]'s. */
    private fun Colour.hueBeside(other: Colour): Colour = if (c2 < GREY && other.c2 >= GREY) copy(c3 = Double.NaN) else this

    /**
     * Lightness [l] and hue [h] exactly, with as much of chroma [c] as sRGB has there. A colour
     * that fits is left alone: sRGB curves in near its blue, where the search for the edge stops
     * short of blue itself.
     */
    private fun held(l: Double, c: Double, h: Double): Colour {
        val asked = Colour(Space.OKLCH, l, c, h)
        return if (asked.inGamut(Gamut.SRGB)) asked else asked.copy(c2 = minOf(c, GamutEdge.maxChroma(l, if (h.isNaN()) 0.0 else h, Gamut.SRGB)))
    }

    /**
     * A ramp of [steps] from [low] through a neutral [middle] to [high]. A middle with more than
     * a trace of colour is greyed, or it would read as a third end. With an even number of steps
     * the middle falls between the two in the centre.
     *
     * Each arm is made on its own: its lightness runs in even steps from the middle to its own
     * end, which is the colour given, moved further from the middle when the two are too alike in
     * lightness. Both arms go darker than the middle or both go lighter, whichever suits the ends
     * and has room. [matched] ends both at one lightness, halfway between the two, so equal
     * amounts either side look equal.
     */
    fun diverging(low: Colour, middle: Colour, high: Colour, steps: Int, matched: Boolean = false): List<Colour> {
        val n = steps.coerceIn(MIN_STEPS, MAX_STEPS)
        val mid = solid(middle).oklch.let { it.copy(c2 = minOf(it.c2, GREY)) }
        val ends = listOf(solid(low).oklch, solid(high).oklch)
        val darker = if ((ends[0].c1 + ends[1].c1) / 2 <= mid.c1) mid.c1 - DARKEST >= ARM else LIGHTEST - mid.c1 < ARM
        val own = ends.map { if (darker) minOf(it.c1, mid.c1 - ARM) else maxOf(it.c1, mid.c1 + ARM) }
        val reach = if (matched) List(2) { own.average() } else own
        return List(n) { i ->
            // From -1 at the low end, through 0 in the middle, to 1 at the high end.
            val x = 2.0 * i / (n - 1) - 1
            val arm = if (x < 0) 0 else 1
            val t = abs(x)
            val c = Mix.lerp(mid, ends[arm], t, Space.OKLAB).oklch
            held(mid.c1 + (reach[arm] - mid.c1) * t, c.c2, c.c3)
        }
    }

    /**
     * [steps] colours from [from] to [to], both included, evenly spaced in OKLCH with the hue
     * going round by [path]. A step outside sRGB is mapped into it and marked, an end included.
     */
    fun between(from: Colour, to: Colour, steps: Int, path: HuePath = HuePath.SHORTER): List<BetweenStep> {
        val n = steps.coerceAtLeast(2)
        val a = from.copy(alpha = 1.0)
        val b = to.copy(alpha = 1.0)
        return List(n) { i ->
            val c = Mix.lerp(a, b, i / (n - 1.0), Space.OKLCH, path)
            if (c.inGamut(Gamut.SRGB)) BetweenStep(c, false) else BetweenStep(c.mapped(Gamut.SRGB), true)
        }
    }

    // ---- categories ----

    // The colours categories are chosen from stay off white and black, so each shows on a light
    // and a dark chart, and keep enough chroma to have a hue.
    private const val POOL_LIGHTEST = 0.84
    private const val POOL_DARKEST = 0.40
    private const val POOL_LEVELS = 9
    private const val POOL_HUES = 24
    private const val POOL_CHROMA = 0.06
    private val POOL_SHARES = listOf(0.5, 1.0)

    /** How many times the search starts afresh, and how many times it goes over each result. */
    private const val STARTS = 6
    private const val PASSES = 8

    /**
     * A colour for each of [slots], [MIN_CATEGORIES] to [MAX_CATEGORIES] of them. A slot's colour
     * is kept exactly as it is, where it is; each null is filled so that the smallest ΔE 2000
     * between any two colours, as each of [VISIONS] sees them, is as large as the search can make
     * it. The same slots and [seed] always give the same colours; another seed gives others.
     *
     * The choice is made from about 370 colours, so it is the best found among those and not a
     * proven best. Two kept colours can be closer to each other than anything the search adds:
     * the spread that comes back counts them too.
     */
    fun categories(slots: List<Colour?>, seed: Long): Categories {
        require(slots.size in MIN_CATEGORIES..MAX_CATEGORIES) { "${slots.size} categories" }
        val free = slots.count { it == null }
        val random = Random(seed)
        val pool = candidates(random.nextDouble())
        val added = if (free == 0) emptyList() else Search(pool, slots.filterNotNull(), free, random).run()
        var next = 0
        val colours = slots.map { it ?: pool[added[next++]] }
        return Categories(colours, spread(colours))
    }

    /** How far apart [colours] are, as the 8-bit sRGB a chart draws them in. */
    fun spread(colours: List<Colour>): Spread {
        val views = colours.map { seen(it) }
        val gaps = ArrayList<Gap>()
        for (i in colours.indices) for (j in i + 1 until colours.size) for (v in VISIONS.indices) {
            gaps += Gap(i, j, VISIONS[v], Difference.de2000(views[i][v], views[j][v]))
        }
        return Spread(gaps)
    }

    /** The colours to choose from, their hues turned on by [phase] of a step so each seed has its own. */
    private fun candidates(phase: Double): List<Colour> {
        val found = LinkedHashSet<Int>()
        for (k in 0 until POOL_LEVELS) {
            val l = POOL_DARKEST + (POOL_LIGHTEST - POOL_DARKEST) * k / (POOL_LEVELS - 1)
            for (j in 0 until POOL_HUES) {
                // Every other level sits half a step round, so the levels do not line up.
                val h = (j + phase + (k % 2) * 0.5) * 360 / POOL_HUES
                val most = GamutEdge.maxChroma(l, h, Gamut.SRGB)
                for (share in POOL_SHARES) if (most * share >= POOL_CHROMA) found += Colour.oklch(l, most * share, h).toArgb()
            }
        }
        return found.map { Colour.fromArgb(it) }
    }

    /** [c] in Lab as each of [VISIONS] sees it, so a difference needs no more converting. */
    private fun seen(c: Colour): Array<Colour> {
        val drawn = Colour.fromArgb(c.copy(alpha = 1.0).toArgb())
        return Array(VISIONS.size) { Vision.simulate(drawn, VISIONS[it]).to(Space.LAB) }
    }

    /** The smallest difference between two colours over every kind of vision. */
    private fun nearest(a: Array<Colour>, b: Array<Colour>): Double {
        var least = Double.MAX_VALUE
        for (v in a.indices) least = minOf(least, Difference.de2000(a[v], b[v]))
        return least
    }

    /**
     * Picks [free] colours out of [pool]. Each start takes whichever colour is furthest from
     * those it has, over and over, then goes back over its picks and moves each to a better place
     * while there is one. The best of the starts wins.
     */
    private class Search(pool: List<Colour>, kept: List<Colour>, private val free: Int, private val random: Random) {
        private val views = pool.map { seen(it) }
        private val size = pool.size

        /** How near each colour of the pool is to the nearest kept one. */
        private val toKept = kept.map { seen(it) }.let { ks -> DoubleArray(size) { i -> ks.minOfOrNull { nearest(views[i], it) } ?: Double.MAX_VALUE } }

        /** How near each colour of the pool is to one of its own, worked out when first asked for: most never are. */
        private val rows = arrayOfNulls<DoubleArray>(size)
        private val anyKept = kept.isNotEmpty()
        private val near = DoubleArray(size)

        private fun row(i: Int): DoubleArray = rows[i] ?: DoubleArray(size) { nearest(views[i], views[it]) }.also { rows[i] = it }

        /** Fills [near] with how near each colour is to the nearest kept or chosen one, leaving out place [skip]. */
        private fun measure(chosen: List<Int>, skip: Int = -1) {
            toKept.copyInto(near)
            for (k in chosen.indices) {
                if (k == skip) continue
                val r = row(chosen[k])
                for (i in near.indices) if (r[i] < near[i]) near[i] = r[i]
            }
        }

        private fun furthest(): Int {
            var best = 0
            for (i in near.indices) if (near[i] > near[best]) best = i
            return best
        }

        fun run(): List<Int> {
            var best = emptyList<Int>()
            var bestGap = -1.0
            for (start in 0 until STARTS) {
                val chosen = ArrayList<Int>(free)
                // Something has to come first; with colours kept, the first start can grow from them.
                if (!anyKept || start > 0) chosen += random.nextInt(size)
                while (chosen.size < free) { measure(chosen); chosen += furthest() }
                var moved = true
                var pass = 0
                while (moved && pass++ < PASSES) {
                    moved = false
                    for (k in chosen.indices) {
                        measure(chosen, skip = k)
                        val to = furthest()
                        if (near[to] > near[chosen[k]] + 1e-9) { chosen[k] = to; moved = true }
                    }
                }
                var gap = Double.MAX_VALUE
                for (k in chosen.indices) { measure(chosen, skip = k); gap = minOf(gap, near[chosen[k]]) }
                if (gap > bestGap + 1e-9) { bestGap = gap; best = chosen }
            }
            return best
        }
    }

    /** [c] opaque and inside sRGB. */
    private fun solid(c: Colour): Colour = c.copy(alpha = 1.0).mapped(Gamut.SRGB)
}
