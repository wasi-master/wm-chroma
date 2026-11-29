package com.wasimaster.wmchroma.engine.vision

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.deltaEOk
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.normHue
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Changes as little of a palette as it can so its colours can be told apart with each kind of
 * vision asked for. Lightness is tried first, as it is the one difference every kind of vision
 * keeps; chroma and hue change only where that clears pairs lightness alone could not. Locked
 * colours never change, and every colour that does stays in sRGB.
 *
 * The same palette always gives the same answer: nothing is random, and the search stops after
 * a set amount of work rather than a set time, with the best it has found by then.
 */
object Untangle {
    /** Colours closer than this in ΔE 2000 are hard to tell apart. */
    const val THRESHOLD = 6.0

    /** Two colours that can be hard to tell apart, by their places, and the kinds of vision that mix them up. */
    data class Clash(val first: Int, val second: Int, val kinds: List<Kind>)

    /**
     * The palette after the search. [changed] holds the places of the colours that moved, [before]
     * the pairs that clashed to begin with, and [left] the pairs that still do.
     */
    data class Result(val colours: List<Colour>, val changed: Set<Int>, val before: List<Clash>, val left: List<Clash>)

    /** Every pair of [palette] that clashes with any of [sights]. */
    fun clashes(palette: List<Colour>, sights: List<Sight>, threshold: Double = THRESHOLD): List<Clash> {
        val found = LinkedHashMap<Pair<Int, Int>, MutableList<Kind>>()
        for (s in sights) for (p in Vision.confusable(palette, s.kind, threshold, s.severity)) {
            val kinds = found.getOrPut(p) { mutableListOf() }
            if (s.kind !in kinds) kinds.add(s.kind)
        }
        return found.map { (p, kinds) -> Clash(p.first, p.second, kinds) }.sortedWith(BY_PLACE)
    }

    /**
     * Pairs typical vision told apart in [from] and no longer does in [to]. A clash only counts
     * between colours that look different, so making two alike would hide it rather than clear it.
     */
    private fun merged(from: List<Colour>, to: List<Colour>, sights: List<Sight>, threshold: Double): List<Clash> {
        val kinds = sights.map { it.kind }.distinct()
        return from.indices.flatMap { i ->
            (i + 1 until from.size)
                .filter { j -> Difference.de2000(from[i], from[j]) >= threshold && Difference.de2000(to[i], to[j]) < threshold }
                .map { j -> Clash(i, j, kinds) }
        }
    }

    /** [palette] with its clashes under [sights] cleared, as far as they can be without moving the places in [locked]. */
    fun solve(palette: List<Colour>, sights: List<Sight>, locked: Set<Int> = emptySet(), threshold: Double = THRESHOLD): Result {
        val before = clashes(palette, sights, threshold)
        val asIs = Result(palette, emptySet(), before, before)
        if (before.isEmpty() || palette.indices.all { it in locked }) return asIs
        val found = Search(palette, sights.filter { it.kind != Kind.NONE }.distinct(), locked, threshold).run()
        // Measured again from the colours themselves, not taken from the search's own tally.
        val colours = found.map { it.colour }
        val left = (clashes(colours, sights, threshold) + merged(palette, colours, sights, threshold)).sortedWith(BY_PLACE)
        if (left.size >= before.size) return asIs
        return Result(colours, found.indices.filterTo(LinkedHashSet()) { !found[it].kept }, before, left)
    }

    /**
     * One colour a place could take. [views] holds it in Lab as typical vision sees it, then as
     * each sight does. [cost] is how much of a change it is, 0 for the colour as it was ([kept]).
     */
    private class Choice(val colour: Colour, val views: List<Colour>, val cost: Double, val kept: Boolean)

    private class Search(palette: List<Colour>, private val sights: List<Sight>, locked: Set<Int>, private val threshold: Double) {
        private val start = palette.map { Choice(it, look(it), 0.0, kept = true) }
        private val free = palette.indices.filter { it !in locked }

        /** Whether typical vision told each pair apart to begin with. Such a pair has to stay that way. */
        private val apart = start.map { a -> start.map { b -> Difference.de2000(a.views[0], b.views[0]) >= threshold } }
        private val narrow = HashMap<Int, List<Choice>>()
        private val wide = HashMap<Int, List<Choice>>()
        private var work = 0
        private val first: List<Pair<Int, Int>> = pairsOf(start)
        private val known = first.toSet()

        private val spent: Boolean get() = work > WORK

        private fun look(c: Colour): List<Colour> = listOf(c.to(Space.LAB)) + sights.map { Vision.simulate(c, it).to(Space.LAB) }

        private fun pairsOf(state: List<Choice>): List<Pair<Int, Int>> =
            state.indices.flatMap { i -> (i + 1 until state.size).filter { j -> shortfall(i, state[i], j, state[j]) > 0.0 }.map { j -> i to j } }

        fun run(): List<Choice> {
            if (first.isEmpty()) return start
            val light = free.sortedBy { start[it].views[0].c1 }
            // Where a search gets to depends on which colour goes first, so several orders are tried.
            val orders = listOf(free, free.asReversed(), light, light.asReversed())
            var best = start
            var bestTotal = total(best)
            for (o in orders) {
                val s = settle(start, o, NARROW)
                val t = total(s)
                if (t < bestTotal) { best = s; bestTotal = t }
            }
            if (bestTotal < CLASH || spent) return best
            // Chroma and hue count only for clearing more pairs than lightness did, not for a smaller change.
            val from = best
            val pairs = floor(bestTotal / CLASH)
            for (o in listOf(free, light)) {
                val s = settle(from, o, WIDE)
                val t = total(s)
                if (t < bestTotal && floor(t / CLASH) < pairs) { best = s; bestTotal = t }
            }
            return best
        }

        /** Parts the pairs, then takes back whatever change turned out not to be needed. */
        private fun settle(from: List<Choice>, order: List<Int>, reach: Int): List<Choice> {
            val parted = descend(descend(from, order, reach, pull = true), order, reach, pull = false)
            return descend(share(parted, reach), order, reach, pull = false)
        }

        /** The colours place [i] could take, the smallest change first. */
        private fun choices(i: Int, reach: Int): List<Choice> =
            if (reach == NARROW) narrow.getOrPut(i) {
                val out = arrayListOf(start[i])
                for (k in 1..LIGHT_STEPS) for (d in doubleArrayOf(-k * LIGHT_STEP, k * LIGHT_STEP)) moved(i, d, 0.0, 0.0)?.let { out.add(it) }
                out.sortedBy { it.cost }
            } else wide.getOrPut(i) {
                val ok = start[i].colour.oklch
                // A grey has no hue to turn, and giving it one would be a new colour rather than a small change.
                if (ok.c3.isNaN() || ok.c2 < GREY) return@getOrPut choices(i, NARROW)
                val out = choices(i, NARROW).toMutableList()
                for (k in -WIDE_STEPS..WIDE_STEPS) for (dc in CHROMA) for (dh in HUE) {
                    if (dc != 0.0 || dh != 0.0) moved(i, k * WIDE_STEP, dc, dh)?.let { out.add(it) }
                }
                out.sortedBy { it.cost }
            }

        /** Place [i] with its OKLCH lightness, chroma and hue moved, the chroma held inside sRGB; null past black or white. */
        private fun moved(i: Int, dl: Double, dc: Double, dh: Double): Choice? {
            val from = start[i].colour
            val ok = from.oklch
            val l = ok.c1 + dl
            if (l < MIN_LIGHT || l > MAX_LIGHT) return null
            val h = if (ok.c3.isNaN()) Double.NaN else normHue(ok.c3 + dh)
            val edge = max(0.0, GamutEdge.maxChroma(l, if (h.isNaN()) 0.0 else h, Gamut.SRGB) - INSIDE)
            val c = Colour(Space.OKLCH, l, min(max(0.0, ok.c2 + dc), edge), h, from.alpha)
            val far = deltaEOk(from, c) * 100
            // Each changed colour costs a little of its own, and a large change more than two half its
            // size: a small fix moves one colour, a big one is shared out.
            val cost = 1 + far + far * far / 20 + if (dc != 0.0 || dh != 0.0) NOT_JUST_LIGHT else 0.0
            return Choice(c, look(c), cost, kept = false)
        }

        /**
         * ΔE 2000 of two Lab colours, or just its lightness part once that alone reaches [need]:
         * the chroma and hue parts can only add to it.
         */
        private fun gap(a: Colour, b: Colour, need: Double): Double {
            work++
            val m = (a.c1 + b.c1) / 2 - 50
            val light = abs(a.c1 - b.c1) / (1 + 0.015 * m * m / sqrt(20 + m * m))
            if (light >= need) return light
            work += 4
            return Difference.de2000(a, b)
        }

        /**
         * How far [a] at place [i] and [b] at place [j] fall short of being told apart by everyone, 0
         * when they do not; [MERGED] or more when typical vision no longer tells apart two it did.
         */
        private fun shortfall(i: Int, a: Choice, j: Int, b: Choice): Double {
            // A moved colour goes a little past the line, so rounding it to 8 bits does not bring the clash back.
            val need = if (a.kept && b.kept) threshold else threshold + SLACK
            val typical = gap(a.views[0], b.views[0], need)
            if (!apart[i][j] && typical < threshold) return 0.0
            if (typical < threshold) return MERGED
            var least = if (apart[i][j]) typical else need
            for (v in 1 until a.views.size) least = min(least, gap(a.views[v], b.views[v], need))
            return max(0.0, need - least)
        }

        /** What [short] costs between two places: far more than any change, and more still for a clash that was not there before. */
        private fun weight(i: Int, j: Int, short: Double): Double = when {
            short <= 0.0 -> 0.0
            short < MERGED && (min(i, j) to max(i, j)) in known -> CLASH
            else -> CLASH * NEW
        }

        private fun total(state: List<Choice>): Double =
            state.sumOf { it.cost } + pairsOf(state).sumOf { (i, j) -> weight(i, j, shortfall(i, state[i], j, state[j])) }

        /** What [o] at place [i] costs against the rest of [state]. Gives up past [cap]. */
        private fun score(i: Int, o: Choice, state: List<Choice>, cap: Double, pull: Boolean): Double {
            var sum = o.cost
            for (j in state.indices) {
                if (j == i) continue
                val short = shortfall(i, o, j, state[j])
                if (short <= 0.0) continue
                // While pulling, getting nearer counts too, and a new clash is no worse than an old
                // one, so colours can pass through one on the way.
                sum += if (pull && short < MERGED) CLASH + PULL * short / threshold else weight(i, j, short)
                if (sum >= cap) return sum
            }
            return sum
        }

        /** Moves one colour at a time to its best place among the others, until none gains by moving. */
        private fun descend(from: List<Choice>, order: List<Int>, reach: Int, pull: Boolean): List<Choice> {
            val state = from.toMutableList()
            for (sweep in 1..SWEEPS) {
                var moving = false
                for (i in order) {
                    if (spent) return state
                    var best = score(i, state[i], state, Double.MAX_VALUE, pull)
                    if (best == 0.0) continue
                    var pick: Choice? = null
                    for (o in choices(i, reach)) {
                        // Dearest last, so nothing after this one can do better.
                        if (o.cost >= best || spent) break
                        if (o === state[i]) continue
                        val s = score(i, o, state, best, pull)
                        if (s < best - TINY) { best = s; pick = o }
                    }
                    if (pick != null) { state[i] = pick; moving = true }
                }
                if (!moving) break
            }
            return state
        }

        /** Moves the two colours of each clash together, where less change between them does as well. */
        private fun share(from: List<Choice>, reach: Int): List<Choice> {
            val state = from.toMutableList()
            for ((i, j) in first) {
                if (spent) break
                if (i !in free || j !in free || (state[i].kept && state[j].kept)) continue
                fun rest(at: Int, o: Choice, other: Int): Double =
                    state.indices.sumOf { k -> if (k != at && k != other) weight(at, k, shortfall(at, o, k, state[k])) else 0.0 }
                fun between(a: Choice, b: Choice): Double = weight(i, j, shortfall(i, a, j, b))
                val cost = state[i].cost + state[j].cost
                val allowed = rest(i, state[i], j) + rest(j, state[j], i) + between(state[i], state[j])
                val ones = choices(i, reach).filter { it.cost < cost }.map { it to rest(i, it, j) }
                val others = choices(j, reach).filter { it.cost < cost }.map { it to rest(j, it, i) }
                var best = cost
                var pick: Pair<Choice, Choice>? = null
                for ((a, restA) in ones) {
                    if (a.cost >= best || spent) break
                    for ((b, restB) in others) {
                        if (a.cost + b.cost >= best - TINY || spent) break
                        if (restA + restB > allowed || restA + restB + between(a, b) > allowed) continue
                        best = a.cost + b.cost
                        pick = a to b
                        break
                    }
                }
                if (pick != null) { state[i] = pick.first; state[j] = pick.second }
            }
            return state
        }
    }

    private val BY_PLACE = compareBy<Clash> { it.first }.thenBy { it.second }

    private const val NARROW = 0
    private const val WIDE = 1

    // Lightness alone moves by up to 0.25 in hundredths; with chroma and hue, by up to 0.24 in threes.
    private const val LIGHT_STEP = 0.01
    private const val LIGHT_STEPS = 25
    private const val WIDE_STEP = 0.03
    private const val WIDE_STEPS = 8
    private val CHROMA = doubleArrayOf(0.0, -0.03, 0.03, -0.06, 0.06)
    private val HUE = doubleArrayOf(0.0, -10.0, 10.0, -20.0, 20.0)
    private const val MIN_LIGHT = 0.03
    private const val MAX_LIGHT = 0.99

    /** OKLCH chroma under which a colour counts as a grey here. */
    private const val GREY = 0.005

    /** How far inside sRGB's edge a moved colour stays. */
    private const val INSIDE = 1e-5
    private const val SLACK = 0.35
    private const val TINY = 1e-9
    private const val NOT_JUST_LIGHT = 60.0
    private const val CLASH = 10_000.0
    private const val NEW = 8.0
    private const val PULL = 100.0
    private const val MERGED = 1_000.0
    private const val SWEEPS = 8

    /** The most work one search does: 1 for each comparison, and 4 more when it needs the whole of ΔE 2000. */
    private const val WORK = 1_500_000
}
