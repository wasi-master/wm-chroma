package com.wasimaster.wmchroma.engine.play

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.normHue
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/** Points for how close an answer came, from 0 to 100. */
object EyeScore {
    /**
     * 100 up to [free], a miss too small to see. Past that, every [half] more halves the score.
     * A big miss still scores above a bigger one: with the usual numbers, ΔE 25 gives 25 and
     * ΔE 49 gives 6. A miss that is not a number scores 0.
     */
    fun of(miss: Double, half: Double = 12.0, free: Double = 1.0): Int =
        if (miss.isNaN()) 0 else (100 * 2.0.pow(-(miss - free).coerceAtLeast(0.0) / half)).roundToInt()

    /** For colours made from memory or from a name, by ΔE 2000. */
    fun made(target: Colour, guess: Colour): Int = of(Difference.de2000(target, guess))

    /** For the seam, by ΔE 2000. Side by side the eye sees far smaller differences, so this is stricter. */
    fun seam(target: Colour, guess: Colour): Int = of(Difference.de2000(target, guess), half = 3.0, free = 0.5)

    /** For the hue wheel: the average over each marker's miss, in degrees. */
    fun wheel(misses: List<Double>): Int = if (misses.isEmpty()) 0 else misses.map { of(it, half = 15.0, free = 3.0) }.average().roundToInt()
}

// ---- Match the seam ----

/** An OKLCH coordinate a seam round can leave to the person; [channel] is its place in the space. */
enum class SeamPart(val channel: Int) { LIGHTNESS(0), CHROMA(1), HUE(2) }

/**
 * A seam round. Each of [parts] moves in [STEPS] steps through a short range of its own, and the
 * rest stay as they are. The goal is one of the steps, so an exact match can be made.
 */
class SeamRound(val parts: List<SeamPart>, private val centre: Colour, private val from: List<Double>, val goal: List<Int>, val start: List<Int>) {
    val target: Colour = at(goal)

    /** The colour with each part at its step in [places]. Always inside sRGB, so what is scored is what is shown. */
    fun at(places: List<Int>): Colour {
        var c = centre
        parts.forEachIndexed { i, p -> c = c.with(p.channel, from[i] + SPAN[p.channel] * places[i] / STEPS) }
        val h = normHue(c.c3)
        return Colour(Space.OKLCH, c.c1, minOf(c.c2, GamutEdge.maxChroma(c.c1, h, Gamut.SRGB)), h)
    }

    companion object {
        const val STEPS = 100

        /** How far each coordinate's range reaches: lightness, chroma, hue. */
        val SPAN = listOf(0.24, 0.08, 80.0)
    }
}

/** A seam round: lightness alone at [level] 0, hue as well at 1, and all three at 2. */
fun makeSeam(seed: Long, level: Int): SeamRound {
    val r = Random(seed)
    val parts = when (level) {
        0 -> listOf(SeamPart.LIGHTNESS)
        1 -> listOf(SeamPart.LIGHTNESS, SeamPart.HUE)
        else -> listOf(SeamPart.LIGHTNESS, SeamPart.CHROMA, SeamPart.HUE)
    }
    val centre = Colour(Space.OKLCH, 0.58 + r.nextDouble(0.14), 0.07 + r.nextDouble(0.02), r.nextDouble(360.0))
    val goal = parts.map { r.nextInt(15, SeamRound.STEPS - 14) }
    // Far enough away to see the line at first, on either side.
    val start = goal.map { g -> (0..SeamRound.STEPS).filter { abs(it - g) >= 25 }.random(r) }
    return SeamRound(parts, centre, parts.map { centre[it.channel] - SeamRound.SPAN[it.channel] / 2 }, goal, start)
}

// ---- Wheel match ----

/** A wheel round: match [target]'s hue, then find its [partners] under [rule]. */
class WheelRound(val target: Colour, val rule: Rule) {
    val hue: Double = target.c3

    /** The same OKLCH hue steps Harmony uses. */
    val partners: List<Double> = rule.offsets.filter { it != 0.0 }.map { normHue(hue + it) }

    /** Markers to place: the hue, then each partner. */
    val count: Int = 1 + partners.size

    /**
     * How many degrees each marker missed by. Partners may be placed in any order, so each is
     * paired with the answer that makes the total miss smallest. A marker never placed, when time
     * ran out, counts as 180° out.
     */
    fun misses(placed: List<Double>): List<Double> {
        if (placed.isEmpty()) return List(count) { 180.0 }
        val made = listOf(hueGap(hue, placed.first())) + pair(partners, placed.drop(1).take(partners.size))
        return made + List(count - made.size) { 180.0 }
    }

    private fun pair(answers: List<Double>, placed: List<Double>): List<Double> {
        if (placed.isEmpty()) return emptyList()
        return answers.indices.map { i ->
            listOf(hueGap(answers[i], placed.first())) + pair(answers.filterIndexed { j, _ -> j != i }, placed.drop(1))
        }.minBy { it.sum() }
    }
}

/** Degrees between two hues, the short way round: 0 to 180. */
fun hueGap(a: Double, b: Double): Double = normHue(a - b).let { minOf(it, 360 - it) }

/** A wheel round: one partner at [level] 0, two at 1, three at 2. Higher levels also vary the lightness and chroma. */
fun makeWheel(seed: Long, level: Int): WheelRound {
    val r = Random(seed)
    val rule = when (level) {
        0 -> Rule.COMPLEMENTARY
        1 -> listOf(Rule.ANALOGOUS, Rule.TRIADIC, Rule.SPLIT).random(r)
        else -> listOf(Rule.TETRADIC, Rule.SQUARE).random(r)
    }
    val h = r.nextInt(360).toDouble()
    val l = if (level == 0) 0.72 else 0.5 + r.nextDouble(0.35)
    val c = if (level == 0) 0.13 else 0.06 + r.nextDouble(0.1)
    // Held to sRGB by chroma alone, so the hue stays whole degrees and can be matched exactly.
    return WheelRound(Colour(Space.OKLCH, l, minOf(c, GamutEdge.maxChroma(l, h, Gamut.SRGB)), h), rule)
}

/** The shapes round the wheel, 60° apart, counting up from hue 0. */
enum class HueShape { CIRCLE, TRIANGLE, SQUARE, PLUS, STAR, BAR }

/** Where a hue is, told by shapes: [tenths] of the way from one shape to the next. */
data class HueCue(val from: HueShape, val to: HueShape, val tenths: Int)

/** The cue for [hue], to the nearest 6°. */
fun hueCue(hue: Double): HueCue {
    val step = (normHue(hue) / 6).roundToInt() % 60
    val shapes = HueShape.entries
    return HueCue(shapes[step / 10], shapes[(step / 10 + 1) % shapes.size], step % 10)
}
