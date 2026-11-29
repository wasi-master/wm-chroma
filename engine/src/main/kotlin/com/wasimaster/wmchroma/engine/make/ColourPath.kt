package com.wasimaster.wmchroma.engine.make

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Convert
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.image.Fast
import com.wasimaster.wmchroma.engine.mix.EaseKind
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.engine.platform.toDegrees
import com.wasimaster.wmchroma.engine.platform.toRadians
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The OKLCH colour at [l], [c] and [h], with only as much chroma as sRGB has there: the lightness and hue are never changed. */
private fun inSrgb(l: Double, c: Double, h: Double) = Colour.oklch(l, min(c, GamutEdge.maxChroma(l, h, Gamut.SRGB)), h)

/** The order a ramp puts lightness in. */
enum class RampOrder(val id: String) {
    RISING("rising"), FALLING("falling"), DARK_MIDDLE("dark-middle"), LIGHT_MIDDLE("light-middle"),
    ;

    companion object {
        fun of(id: String): RampOrder? = entries.firstOrNull { it.id == id }
    }
}

/** Palettes in order of lightness, their hues turning one way as they go. */
object Ramp {
    private const val DARK = 0.26
    private const val LIGHT = 0.95

    /** How far the second of two matching ends stops short of the first, so the two sides are not the same steps twice. */
    private const val LEAN = 0.08

    /** How near black or white an end goes to get past a locked colour, as a share of the way that colour leaves. */
    private const val PAST = 0.7

    /** A place where the ramp starts, turns or stops, whether it is one of the dark ones, and the lightness it asks for. */
    private class Turn(val at: Int, val dark: Boolean, val level: Double)

    /**
     * The lightness for each place in [order], between [dark] and [light]. [locked] holds the
     * lightness of each place that is locked, null where it is free. Free places step evenly
     * between the locked ones and the ends, and an end goes past [dark] or [light] to stay beyond
     * a locked colour. Locked colours that are out of order themselves stay so.
     */
    fun lightness(locked: List<Double?>, order: RampOrder, dark: Double = DARK, light: Double = LIGHT): List<Double> {
        val n = locked.size
        if (n == 0) return emptyList()
        if (n == 1) return listOf(locked[0] ?: ((dark + light) / 2))
        // With two places there is no middle: the turn is the second of them.
        val turns = when (order) {
            RampOrder.RISING -> listOf(Turn(0, true, dark), Turn(n - 1, false, light))
            RampOrder.FALLING -> listOf(Turn(0, false, light), Turn(n - 1, true, dark))
            RampOrder.DARK_MIDDLE -> listOf(Turn(0, false, light), Turn(n / 2, true, dark), Turn(n - 1, false, light - LEAN))
            RampOrder.LIGHT_MIDDLE -> listOf(Turn(0, true, dark), Turn(n / 2, false, light), Turn(n - 1, true, dark + LEAN))
        }.distinctBy { it.at }
        val known = locked.toMutableList()
        for ((k, t) in turns.withIndex()) {
            if (locked[t.at] != null) continue
            // The locked colours on the slopes that meet here, which this end has to be beyond.
            val slopes = (turns.getOrNull(k - 1) ?: t).at..(turns.getOrNull(k + 1) ?: t).at
            val near = slopes.mapNotNull { locked[it] }
            known[t.at] = if (t.dark) min(t.level, (near.minOrNull() ?: 1.0) * PAST) else max(t.level, 1 - (1 - (near.maxOrNull() ?: 0.0)) * PAST)
        }
        val out = DoubleArray(n)
        var before = 0
        for (i in 0 until n) {
            val here = known[i] ?: continue
            val from = known[before] ?: here
            for (j in before + 1 until i) out[j] = from + (here - from) * (j - before) / (i - before)
            out[i] = here
            before = i
        }
        return out.toList()
    }

    /**
     * A new ramp: locked slots are kept and the rest are put in [order] around them. The hue
     * starts from the first locked colour, else from [hue], else anywhere, and turns further the
     * higher [variety] (0 to 1) is. The same [random] gives the same ramp.
     */
    fun next(slots: List<Slot>, order: RampOrder, variety: Double, random: Random, hue: Double? = null): List<Slot> {
        if (slots.isEmpty()) return slots
        val anyHue = random.nextDouble(360.0)
        val turn = (if (random.nextBoolean()) 1 else -1) * (24 + 156 * variety)
        val share = 0.45 + random.nextDouble() * (0.25 + 0.2 * variety)
        val dark = DARK + random.nextDouble() * 0.08
        val light = LIGHT - random.nextDouble() * 0.06
        val first = slots.indexOfFirst { it.locked }
        val start = if (first >= 0) slots[first].colour.oklch.hueOr(hue ?: anyHue) else hue ?: anyHue
        val ls = lightness(slots.map { if (it.locked) it.colour.oklch.c1 else null }, order, dark, light)
        return slots.mapIndexed { i, s ->
            if (s.locked) return@mapIndexed s
            val h = normHue(start + turn * (i - max(first, 0)) / max(slots.size - 1, 1))
            Slot(inSrgb(ls[i], GamutEdge.maxChroma(ls[i], h, Gamut.SRGB) * share, h))
        }
    }

    /**
     * One more step: halfway between the two neighbours furthest apart in lightness, put between
     * them. The others are untouched, so the order holds.
     */
    fun oneMore(slots: List<Slot>): List<Slot> {
        if (slots.size < 2) return slots
        val k = (0 until slots.lastIndex).maxBy { abs(slots[it].colour.oklch.c1 - slots[it + 1].colour.oklch.c1) }
        val mid = Mix.lerp(slots[k].colour, slots[k + 1].colour, 0.5, Space.OKLCH)
        return slots.take(k + 1) + Slot(inSrgb(mid.c1, mid.c2, mid.hueOr(0.0))) + slots.drop(k + 1)
    }
}

/** A point on a [ColourPath]'s disc: its [hue] is the angle, its [light]ness the way out from the black centre to the white rim. */
data class Anchor(val hue: Double, val light: Double) {
    /** Across and up the disc, with its centre at 0 and its rim at 1. */
    val x: Double get() = light * cos(toRadians(hue))
    val y: Double get() = light * sin(toRadians(hue))

    companion object {
        /** The anchor at ([x], [y]), brought in to the rim when outside it. At the centre, which has no angle, the hue is [hue]. */
        fun at(x: Double, y: Double, hue: Double = 0.0): Anchor {
            val r = hypot(x, y)
            return Anchor(if (r < 1e-9) hue else normHue(toDegrees(atan2(y, x))), min(r, 1.0))
        }
    }
}

/**
 * Colours taken along straight lines between 2 to 4 [anchors] on a disc of OKLCH, where hue is
 * the angle and lightness the radius, all at one [chroma]. A straight line across the disc turns
 * hue and lightness together, which keeps a palette's steps related; a line near the centre goes
 * dark on the way.
 *
 * They are spaced by distance along the whole path, evenly or by [ease]. Where sRGB has less
 * chroma than asked, a colour takes what there is and keeps its lightness and hue.
 */
data class ColourPath(val anchors: List<Anchor>, val chroma: Double = 0.12, val ease: EaseKind? = null) {
    init {
        require(anchors.size in MIN..MAX) { "${anchors.size} anchors" }
    }

    /** The point [t] of the way along the path, by distance: 0 is the first anchor and 1 the last. */
    fun pointAt(t: Double): Anchor {
        if (t <= 0.0) return anchors.first()
        if (t >= 1.0) return anchors.last()
        val legs = (0 until anchors.lastIndex).map { length(it) }
        val total = legs.sum()
        if (total < 1e-9) return anchors.first()
        var left = t * total
        for ((i, leg) in legs.withIndex()) {
            if (left <= leg && leg > 0.0) return between(i, left / leg)
            left -= leg
        }
        return anchors.last()
    }

    private fun length(leg: Int) = hypot(anchors[leg + 1].x - anchors[leg].x, anchors[leg + 1].y - anchors[leg].y)

    private fun between(leg: Int, s: Double): Anchor {
        val a = anchors[leg]; val b = anchors[leg + 1]
        return Anchor.at(a.x + (b.x - a.x) * s, a.y + (b.y - a.y) * s, a.hue)
    }

    /** Where each of [n] colours sits: the first and last on the end anchors, the rest between, spaced by [ease]. */
    fun points(n: Int): List<Anchor> = (0 until n).map { i ->
        val t = if (n == 1) 0.0 else i / (n - 1.0)
        pointAt(ease?.curve?.at(t) ?: t)
    }

    fun colourAt(p: Anchor): Colour = inSrgb(p.light, chroma, p.hue)

    /** [n] colours along the path. */
    fun colours(n: Int): List<Colour> = points(n).map { colourAt(it) }

    /** [slots] with each one that is not locked given its colour from the path. */
    fun fill(slots: List<Slot>): List<Slot> {
        val made = colours(slots.size)
        return slots.mapIndexed { i, s -> if (s.locked) s else Slot(made[i]) }
    }

    fun moved(i: Int, to: Anchor): ColourPath = copy(anchors = anchors.mapIndexed { k, a -> if (k == i) to else a })

    /** With one more anchor in the middle of the longest leg, so the path stays as it was until it is moved; and which one it is. */
    fun oneMore(): Pair<ColourPath, Int> {
        if (anchors.size >= MAX) return this to anchors.lastIndex
        val leg = (0 until anchors.lastIndex).maxBy { length(it) }
        return copy(anchors = anchors.take(leg + 1) + between(leg, 0.5) + anchors.drop(leg + 1)) to leg + 1
    }

    fun without(i: Int): ColourPath = if (anchors.size <= MIN) this else copy(anchors = anchors.filterIndexed { k, _ -> k != i })

    /**
     * A new path with as many anchors, keeping the chroma and easing: lightness goes one way along
     * it and the hue turns, further the higher [variety] (0 to 1) is. It starts at [hue], or
     * anywhere. The same [random] gives the same path.
     */
    fun next(variety: Double, random: Random, hue: Double? = null): ColourPath {
        val anyHue = random.nextDouble(360.0)
        val turn = (if (random.nextBoolean()) 1 else -1) * (40 + 100 * variety)
        val rising = random.nextBoolean()
        val dark = 0.3 + random.nextDouble() * 0.1
        val light = 0.86 + random.nextDouble() * 0.08
        val last = anchors.lastIndex
        return copy(anchors = anchors.indices.map { i ->
            val wobble = (random.nextDouble() - 0.5) * 40 * variety
            val up = (if (rising) i else last - i) / last.toDouble()
            Anchor(normHue((hue ?: anyHue) + turn * i + if (i == 0) 0.0 else wobble), dark + (light - dark) * up)
        })
    }

    /** One line of text that [parse] reads back exactly. */
    fun text(): String = (listOf("$chroma", ease?.id ?: EVEN) + anchors.map { "${it.hue},${it.light}" }).joinToString(";")

    companion object {
        const val MIN = 2
        const val MAX = 4

        /** The most chroma any sRGB colour has, near enough: its magenta. */
        const val MAX_CHROMA = 0.32

        private const val EVEN = "even"

        /** The path [text] says, or null if it is not one that [ColourPath.text] made. */
        fun parse(text: String): ColourPath? {
            val f = text.split(';')
            if (f.size - 2 !in MIN..MAX) return null
            val chroma = f[0].toDoubleOrNull()?.takeIf { it in 0.0..MAX_CHROMA } ?: return null
            val ease = if (f[1] == EVEN) null else EaseKind.of(f[1]) ?: return null
            val anchors = f.drop(2).map { a ->
                val v = a.split(',').map { it.toDoubleOrNull()?.takeIf { x -> x in 0.0..360.0 } ?: return null }
                if (v.size != 2 || v[1] > 1.0) return null
                Anchor(v[0], v[1])
            }
            return ColourPath(anchors, chroma, ease)
        }

        /**
         * A path to start from, through the first, middle and last of [colours] at their average
         * chroma. A grey among them takes the hue of the first that has one.
         */
        fun through(colours: List<Colour>): ColourPath {
            val ok = colours.map { it.oklch }
            if (ok.isEmpty()) return around(30.0)
            val hue = ok.firstOrNull { !it.c3.isNaN() }?.c3 ?: 0.0
            val picked = if (ok.size >= 3) listOf(ok.first(), ok[ok.size / 2], ok.last()) else listOf(ok.first(), ok.last())
            return ColourPath(
                picked.map { Anchor(normHue(it.hueOr(hue)), it.c1.coerceIn(0.0, 1.0)) },
                ok.map { it.c2 }.average().coerceIn(0.02, MAX_CHROMA),
            )
        }

        /** An example path that starts at [hue]: dark to light, round a third of the disc. */
        fun around(hue: Double): ColourPath = ColourPath(listOf(Anchor(normHue(hue), 0.35), Anchor(normHue(hue + 70), 0.65), Anchor(normHue(hue + 130), 0.9)))

        /**
         * The disc at [chroma] as sRGB pixels, [size] a side: hue 0 at the right and turning
         * anticlockwise, as on the app's other wheels, and clear outside the circle.
         */
        fun disc(chroma: Double, size: Int): IntArray {
            val out = IntArray(size * size)
            val r = size / 2.0
            Fast.rows(size, size * size) { from, to ->
                val v = DoubleArray(3)
                for (y in from until to) for (x in 0 until size) {
                    val dx = (x + 0.5 - r) / r
                    val dy = (r - y - 0.5) / r
                    val l = hypot(dx, dy)
                    if (l > 1.0) continue
                    val cosH = if (l < 1e-9) 1.0 else dx / l
                    val sinH = if (l < 1e-9) 0.0 else dy / l
                    val c = Fast.okMaxChroma(l, cosH, sinH, Gamut.SRGB, chroma)
                    Convert.oklabToXyz(l, c * cosH, c * sinH, v)
                    Convert.mul(Convert.XYZ_TO_LIN_SRGB, v[0], v[1], v[2], v)
                    out[y * size + x] = (0xFF shl 24) or (Fast.srgbByte(v[0]) shl 16) or (Fast.srgbByte(v[1]) shl 8) or Fast.srgbByte(v[2])
                }
            }
            return out
        }
    }
}
