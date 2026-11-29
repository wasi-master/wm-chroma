package com.wasimaster.wmchroma.engine.make

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.engine.normHue
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Colours made to reach a contrast rather than checked for it afterwards: a grid of hues against
 * contrast targets, and colours that pass beside one that has to stay.
 *
 * Contrast moves only with lightness here. Each colour is found by halving between black or white
 * and the far end, since a colour at a set hue only gets lighter as its OKLCH lightness rises.
 * Its contrast is then measured again as it will be shown, mapped into sRGB and rounded to 8
 * bits, and it has to pass both as made and as shown.
 */
object ContrastSystem {
    /** [EVEN]: one chroma for a whole column, the most every hue in it has. [VIVID]: the most each hue has. */
    enum class Mode { EVEN, VIVID }

    /** One hue of the grid, or null for greys, and the place in the set of the colour it came from. */
    data class Row(val hue: Double?, val from: Int)

    /** A colour and its contrast: the lower of the two measured, as made and as shown. */
    data class Cell(val colour: Colour, val contrast: Double)

    /** One target down every row; a cell is null where no colour of that hue reaches it. [chroma] is the shared one, if any. */
    data class Column(val target: Double, val cells: List<Cell?>, val chroma: Double?) {
        /** The lowest contrast in the column, null when nothing reaches the target. */
        val worst: Double? get() = cells.mapNotNull { it?.contrast }.minOrNull()

        val missed: Int get() = cells.count { it == null }
    }

    data class Grid(val rows: List<Row>, val columns: List<Column>)

    /** The hues of [colours] in their order, colours of nearly the same hue sharing a row, and one row for all the greys. */
    fun rows(colours: List<Colour>): List<Row> {
        val out = ArrayList<Row>()
        colours.forEachIndexed { i, c ->
            val ok = c.oklch
            val hue = if (ok.c3.isNaN() || ok.c2 < GREY) null else ok.c3
            if (out.none { sameHue(it.hue, hue) }) out.add(Row(hue, i))
        }
        return out
    }

    private fun sameHue(a: Double?, b: Double?): Boolean =
        if (a == null || b == null) a == null && b == null else abs((a - b + 540) % 360 - 180) < SAME_HUE

    /**
     * The hues of [colours] at each of [targets] against [background]. Every colour is on the same
     * side of the background, darker or lighter, whichever has more contrast to give.
     */
    fun grid(colours: List<Colour>, background: Colour, targets: List<Double>, method: Method, mode: Mode): Grid {
        val rows = rows(colours)
        val bg = background.copy(alpha = 1.0)
        val dark = Contrast.measure(method, Colour.Black, bg) >= Contrast.measure(method, Colour.White, bg)
        return Grid(rows, targets.map { column(rows, Reach(bg, dark, it) { c -> Contrast.measure(method, c, bg) }, mode) })
    }

    private fun column(rows: List<Row>, reach: Reach, mode: Mode): Column {
        var cells = rows.map { reach.nearest(it.hue, FULL) }
        if (mode == Mode.VIVID) return Column(reach.target, cells, null)
        fun least() = rows.indices.mapNotNull { i -> if (rows[i].hue == null) null else cells[i]?.colour?.c2 }.minOrNull()
        var shared = least() ?: return Column(reach.target, cells, null)
        // Less chroma moves each colour's lightness a little, and with it the edge of sRGB, so it
        // is measured again until every hue really has the chroma they share.
        for (round in 1..ROUNDS) {
            cells = rows.map { reach.nearest(it.hue, shared) }
            val now = least() ?: break
            if (now >= shared - TINY) break
            shared = now
        }
        return Column(reach.target, cells, shared)
    }

    /**
     * Up to [count] colours that reach [target] beside [keep], from hues all the way round, some
     * vivid and some muted, some just past the target and some well past it. [moving] says which
     * of the pair they are: text on [keep], or a background for it. Each [turn] gives others, and
     * the same call always gives the same colours.
     */
    fun partners(keep: Colour, target: Double, method: Method, moving: Contrast.Side, turn: Int = 0, count: Int = 12): List<Cell> {
        val score: (Colour) -> Double = { c -> if (moving == Contrast.Side.FOREGROUND) Contrast.measure(method, c, keep) else Contrast.measure(method, keep, c) }
        val sides = listOf(true, false).map { Reach(keep, it, target, score) }.filter { it.limit(null, 0.0) != null }
        if (sides.isEmpty() || count <= 0) return emptyList()
        val base = keep.oklch.c3.takeUnless { it.isNaN() } ?: 0.0
        val t = max(0, turn)
        val out = ArrayList<Cell>()
        val shown = ArrayList<Colour>()
        for (k in 0 until count * 3) {
            if (out.size == count) break
            // Later rounds, for the places the first could not fill, use the hues between and other looks.
            val round = k / count
            val hue = normHue(base + (k + round / 3.0 + t * 0.4) * 360 / count)
            val (depth, share) = LOOKS[(k + round + t) % LOOKS.size]
            val reach = sides[(k + t) % sides.size]
            val edge = reach.limit(hue, FULL) ?: continue
            val cap = reach.at(edge, hue, FULL).c2 * share
            val limit = reach.limit(hue, cap) ?: continue
            val cell = reach.settle(limit + (reach.end - limit) * depth, hue, cap) ?: continue
            val lab = Colour.fromArgb(cell.colour.toArgb()).to(Space.LAB)
            if (shown.any { Difference.de2000(it, lab) < DISTINCT }) continue
            shown.add(lab)
            out.add(cell)
        }
        return out
    }

    /** The colours on one side of [keep], darker when [dark], whose [score] beside it reaches [target]. */
    private class Reach(keep: Colour, private val dark: Boolean, val target: Double, private val score: (Colour) -> Double) {
        private val kept = Contrast.luminance(keep)

        /** The lightness furthest from [keep]: black or white. */
        val end: Double = if (dark) 0.0 else 1.0

        /** The colour at lightness [l] and [hue] with as much of [cap] as sRGB has there; a grey when there is no hue. */
        fun at(l: Double, hue: Double?, cap: Double): Colour {
            if (hue == null) return Colour(Space.OKLCH, l, 0.0, Double.NaN)
            return Colour(Space.OKLCH, l, min(cap, max(0.0, GamutEdge.maxChroma(l, hue, Gamut.SRGB) - INSIDE)), hue)
        }

        private fun passes(c: Colour): Boolean {
            val y = Contrast.luminance(c)
            return (if (dark) y < kept else y > kept) && score(c) >= target
        }

        /** The lightness nearest [keep]'s that reaches the target, or null when not even black or white does. */
        fun limit(hue: Double?, cap: Double): Double? {
            if (!passes(at(end, hue, cap))) return null
            var good = end
            var bad = 1.0 - end
            repeat(30) {
                val mid = (good + bad) / 2
                if (passes(at(mid, hue, cap))) good = mid else bad = mid
            }
            return good
        }

        /** The colour at [l], or as little further from [keep] as it takes to pass as shown; null when none does. */
        fun settle(l: Double, hue: Double?, cap: Double): Cell? {
            var here = l
            for (step in 0..STEPS) {
                val c = at(here, hue, cap)
                val contrast = min(score(c), score(Colour.fromArgb(c.toArgb())))
                if (contrast >= target) return Cell(c, contrast)
                here = (if (dark) here - STEP else here + STEP).coerceIn(0.0, 1.0)
            }
            return null
        }

        fun nearest(hue: Double?, cap: Double): Cell? = limit(hue, cap)?.let { settle(it, hue, cap) }
    }

    /** How far past the target a partner goes, from the target itself (0) to black or white (1), and its share of the chroma there is. */
    private val LOOKS = listOf(0.0 to 1.0, 0.45 to 0.6, 0.2 to 0.3, 0.1 to 0.8, 0.6 to 0.9, 0.3 to 0.5)

    /** OKLCH chroma under which a colour counts as a grey: its hue is too faint to build a row from. */
    private const val GREY = 0.02

    /** Hues closer than this in degrees share a row. */
    private const val SAME_HUE = 5.0

    /** More chroma than sRGB has anywhere. */
    private const val FULL = 0.5
    private const val INSIDE = 1e-5
    private const val TINY = 1e-6
    private const val ROUNDS = 8
    private const val STEP = 0.001
    private const val STEPS = 40

    /** Partners closer than this in ΔE 2000 would be the same choice twice. */
    private const val DISTINCT = 4.0
}
