package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.play.EyeScore
import com.wasimaster.wmchroma.engine.play.HueCue
import com.wasimaster.wmchroma.engine.play.HueShape
import com.wasimaster.wmchroma.engine.play.SeamRound
import com.wasimaster.wmchroma.engine.play.WheelRound
import com.wasimaster.wmchroma.engine.play.hueCue
import com.wasimaster.wmchroma.engine.play.hueGap
import com.wasimaster.wmchroma.engine.play.makeSeam
import com.wasimaster.wmchroma.engine.play.makeWheel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EyeGamesTest {
    @Test fun theScoreHalvesAsTheMissGrows() {
        assertEquals(listOf(100, 100, 94, 50, 25, 6, 0), listOf(0.0, 1.0, 2.0, 13.0, 25.0, 49.0, 200.0).map { EyeScore.of(it) })
        assertEquals(0, EyeScore.of(Double.NaN))
        assertTrue((0..60).map { EyeScore.of(it.toDouble()) }.zipWithNext().all { (a, b) -> a >= b })
    }

    @Test fun theSeamIsMarkedHarder() {
        val a = Colour(Space.OKLCH, 0.6, 0.08, 40.0)
        val b = Colour(Space.OKLCH, 0.64, 0.08, 40.0)
        assertEquals(100, EyeScore.seam(a, a))
        assertEquals(100, EyeScore.made(a, a))
        assertTrue(EyeScore.seam(a, b) < EyeScore.made(a, b))
    }

    @Test fun everySeamCanBeMatchedAndStartsInSight() {
        for (level in 0..2) for (seed in 0L until 300L) {
            val round = makeSeam(seed, level)
            assertEquals(level + 1, round.parts.size)
            assertEquals(100, EyeScore.seam(round.target, round.at(round.goal)))
            val gap = Difference.de2000(round.target, round.at(round.start))
            assertTrue("level $level seed $seed starts $gap apart", gap > 4.0)
            for (end in listOf(0, SeamRound.STEPS)) {
                assertTrue(round.at(round.parts.map { end }).inGamut(Gamut.SRGB, 1e-4))
            }
        }
    }

    @Test fun hueGapsGoTheShortWayRound() {
        assertEquals(20.0, hueGap(350.0, 10.0), 1e-9)
        assertEquals(20.0, hueGap(10.0, 350.0), 1e-9)
        assertEquals(180.0, hueGap(90.0, 270.0), 1e-9)
        assertEquals(0.0, hueGap(360.0, 0.0), 1e-9)
    }

    @Test fun wheelPartnersAreTheOnesHarmoniesUses() {
        for (level in 0..2) for (seed in 0L until 100L) {
            val round = makeWheel(seed, level)
            assertEquals(level + 2, round.count)
            assertTrue(round.target.inGamut(Gamut.SRGB, 1e-4))
        }
        // Pale enough for every partner to be inside sRGB, so Harmony keeps its exact hue.
        for (rule in Rule.entries - Rule.MONOCHROMATIC) for (h in 0 until 360 step 15) {
            val base = Colour(Space.OKLCH, 0.7, 0.05, h.toDouble())
            val made = Harmony.of(base, rule).filter { it != base }.map { it.c3 }
            val round = WheelRound(base, rule)
            assertEquals(made.size, round.partners.size)
            for ((a, b) in round.partners.zip(made)) assertEquals("$rule at $h", 0.0, hueGap(a, b), 1e-6)
        }
    }

    @Test fun partnersCanBePlacedInAnyOrder() {
        val round = WheelRound(Colour(Space.OKLCH, 0.7, 0.05, 350.0), Rule.SQUARE)
        assertEquals(listOf(80.0, 170.0, 260.0), round.partners)
        assertEquals(listOf(0.0, 0.0, 0.0, 0.0), round.misses(listOf(350.0, 260.0, 80.0, 170.0)))
        // The nearest answer for each marker alone would use 80 twice: the whole set is what counts.
        assertEquals(listOf(10.0, 0.0, 70.0, 20.0), round.misses(listOf(0.0, 80.0, 100.0, 240.0)))
        assertEquals(listOf(5.0, 1.0, 180.0, 180.0), round.misses(listOf(355.0, 81.0)))
        assertEquals(List(4) { 180.0 }, round.misses(emptyList()))
        assertEquals(100, EyeScore.wheel(listOf(0.0, 3.0)))
        assertEquals(50, EyeScore.wheel(listOf(0.0, 180.0)))
        assertEquals(0, EyeScore.wheel(emptyList()))
    }

    @Test fun shapeCuesGoRoundTheWheel() {
        assertEquals(HueCue(HueShape.CIRCLE, HueShape.TRIANGLE, 0), hueCue(0.0))
        assertEquals(HueCue(HueShape.TRIANGLE, HueShape.SQUARE, 5), hueCue(90.0))
        assertEquals(HueCue(HueShape.BAR, HueShape.CIRCLE, 9), hueCue(354.0))
        assertEquals(HueCue(HueShape.CIRCLE, HueShape.TRIANGLE, 0), hueCue(359.0))
        assertEquals(hueCue(300.0), hueCue(-60.0))
    }
}
