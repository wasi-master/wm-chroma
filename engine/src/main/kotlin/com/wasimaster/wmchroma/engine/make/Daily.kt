package com.wasimaster.wmchroma.engine.make

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.GamutEdge
import com.wasimaster.wmchroma.engine.deltaEOk
import com.wasimaster.wmchroma.engine.normHue
import kotlin.random.Random

/**
 * What a day's palette is built around: a family of hues, a run of lightness from its darkest
 * colour to its lightest, how colourful it is, and sometimes one colour from elsewhere on the
 * wheel for an accent (a buoy in a harbour, a red cabin in the snow).
 *
 * [light] holds five lightness values (OKLCH L) from dark to light. [chroma] is the share of the
 * most chroma sRGB holds at each colour's lightness and hue. [accentAt] names the colour that
 * takes [accentShift] degrees from the mood's hue at [accentChroma], or -1 for none.
 */
enum class Mood(
    val id: String,
    val hue: Double,
    val spread: Double,
    val light: DoubleArray,
    val chroma: ClosedFloatingPointRange<Double>,
    val accentAt: Int = -1,
    val accentShift: Double = 0.0,
    val accentChroma: Double = 0.8,
) {
    DAWN("dawn", 40.0, 50.0, doubleArrayOf(0.48, 0.64, 0.76, 0.86, 0.95), 0.35..0.6, accentAt = 1, accentShift = 200.0, accentChroma = 0.45),
    HARBOUR("harbour", 235.0, 35.0, doubleArrayOf(0.26, 0.42, 0.6, 0.76, 0.93), 0.25..0.5, accentAt = 3, accentShift = 175.0, accentChroma = 0.85),
    FOREST("forest", 145.0, 40.0, doubleArrayOf(0.24, 0.36, 0.5, 0.66, 0.86), 0.3..0.55),
    DESERT("desert", 62.0, 35.0, doubleArrayOf(0.36, 0.55, 0.7, 0.82, 0.93), 0.2..0.45, accentAt = 1, accentShift = 95.0, accentChroma = 0.35),
    NEON("neon", 320.0, 160.0, doubleArrayOf(0.2, 0.62, 0.7, 0.78, 0.88), 0.85..1.0),
    CANDY("candy", 350.0, 80.0, doubleArrayOf(0.7, 0.78, 0.84, 0.9, 0.95), 0.4..0.65, accentAt = 2, accentShift = 160.0, accentChroma = 0.5),
    CITRUS("citrus", 100.0, 60.0, doubleArrayOf(0.42, 0.65, 0.8, 0.9, 0.96), 0.6..0.9),
    STORM("storm", 255.0, 30.0, doubleArrayOf(0.22, 0.36, 0.5, 0.68, 0.86), 0.08..0.25, accentAt = 3, accentShift = 165.0, accentChroma = 0.9),
    AUTUMN("autumn", 45.0, 50.0, doubleArrayOf(0.32, 0.46, 0.58, 0.72, 0.88), 0.5..0.8),
    LAGOON("lagoon", 192.0, 40.0, doubleArrayOf(0.32, 0.5, 0.68, 0.84, 0.95), 0.5..0.85),
    DUSK("dusk", 300.0, 70.0, doubleArrayOf(0.24, 0.38, 0.55, 0.7, 0.86), 0.4..0.7, accentAt = 3, accentShift = 95.0, accentChroma = 0.6),
    CLAY("clay", 40.0, 25.0, doubleArrayOf(0.36, 0.5, 0.65, 0.8, 0.93), 0.25..0.45, accentAt = 2, accentShift = 190.0, accentChroma = 0.3),
    NORDIC("nordic", 230.0, 30.0, doubleArrayOf(0.3, 0.5, 0.74, 0.9, 0.97), 0.05..0.15, accentAt = 1, accentShift = 160.0, accentChroma = 0.75),
    ORCHARD("orchard", 95.0, 110.0, doubleArrayOf(0.36, 0.5, 0.62, 0.76, 0.9), 0.45..0.75),
    TIDEPOOL("tidepool", 200.0, 40.0, doubleArrayOf(0.3, 0.48, 0.64, 0.8, 0.94), 0.35..0.65, accentAt = 2, accentShift = 175.0, accentChroma = 0.75),
    ESPRESSO("espresso", 55.0, 20.0, doubleArrayOf(0.22, 0.33, 0.48, 0.68, 0.9), 0.2..0.4),
    ;

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id }
    }
}

/** One day's palette: the [mood] it was made from and its five [colours], darkest first. */
data class DailyPalette(val day: Long, val mood: Mood, val colours: List<Colour>) {
    /** The colour the day is known by: its most colourful. */
    val lead: Colour get() = colours.maxBy { it.oklch.c2 }
}

/**
 * Today's palette: one a day, the same on every phone, made from a [Mood] rather than at random,
 * so each day has a character of its own. The moods come round in a shuffled order that uses
 * every one before any repeats, so two days running never share one.
 */
object Daily {
    fun of(epochDay: Long): DailyPalette {
        val mood = moodOf(epochDay)
        val random = Random(epochDay * 7919 + 17)
        val base = mood.hue + (random.nextDouble() - 0.5) * 24
        var best: List<Colour> = emptyList()
        var bestGap = -1.0
        // A few tries for the set whose closest two colours are furthest apart.
        repeat(16) {
            val made = mood.light.mapIndexed { i, l0 ->
                val l = (l0 + (random.nextDouble() - 0.5) * 0.05).coerceIn(0.08, 0.98)
                val accent = i == mood.accentAt
                // Spread the hues across the mood's family, with a little wobble so it never looks ruled.
                val step = if (mood.light.size > 1) i / (mood.light.size - 1.0) - 0.5 else 0.0
                val h = normHue(base + step * mood.spread + (random.nextDouble() - 0.5) * mood.spread * 0.35 + if (accent) mood.accentShift else 0.0)
                val share = if (accent) mood.accentChroma else mood.chroma.start + random.nextDouble() * (mood.chroma.endInclusive - mood.chroma.start)
                // The darkest neon is a near-black for the bright ones to glow on.
                val c = GamutEdge.maxChroma(l, h, Gamut.SRGB) * if (mood == Mood.NEON && i == 0) 0.25 else share
                Colour.oklch(l, c, h).mapped(Gamut.SRGB)
            }
            val gap = made.indices.flatMap { i -> (i + 1 until made.size).map { j -> deltaEOk(made[i], made[j]) } }.min()
            if (gap > bestGap) { bestGap = gap; best = made }
            if (gap > 0.08) return DailyPalette(epochDay, mood, best)
        }
        return DailyPalette(epochDay, mood, best)
    }

    /** The mood of [epochDay]: each run of days as long as the list of moods goes through them all in its own order. */
    fun moodOf(epochDay: Long): Mood {
        val n = Mood.entries.size
        val round = Math.floorDiv(epochDay, n.toLong())
        val order = Mood.entries.shuffled(Random(round * 104729 + 3))
        val prev = Mood.entries.shuffled(Random((round - 1) * 104729 + 3))
        // Where one round ends on the mood the next starts with, the next round's first two swap.
        val fixed = if (order.first() == prev.last()) listOf(order[1], order[0]) + order.drop(2) else order
        return fixed[Math.floorMod(epochDay, n.toLong()).toInt()]
    }
}
