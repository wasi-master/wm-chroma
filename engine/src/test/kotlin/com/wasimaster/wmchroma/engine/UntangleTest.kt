package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Sight
import com.wasimaster.wmchroma.engine.vision.Untangle
import com.wasimaster.wmchroma.engine.vision.Vision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class UntangleTest {
    private fun colours(vararg hex: String) = hex.map { Parse.colour(it)!! }

    private val everyone = listOf(Kind.PROTAN, Kind.DEUTAN, Kind.TRITAN, Kind.ACHROMA).map { Sight.of(it, 1.0) }
    private val brownAndOlive = colours("#b5651d", "#6b8e23")

    // ---- severity ----
    @Test fun clashesFollowTheSeverity() {
        assertEquals(listOf(0 to 1), Vision.confusable(brownAndOlive, Kind.DEUTAN))
        assertEquals(listOf(0 to 1), Vision.confusable(brownAndOlive, Kind.DEUTAN, severity = 1.0))
        assertTrue(Vision.confusable(brownAndOlive, Kind.DEUTAN, severity = 0.5).isEmpty())
    }

    @Test fun seeingNoColourIgnoresTheSlider() {
        assertEquals(1.0, Sight.of(Kind.ACHROMA, 0.1).severity, 0.0)
        assertEquals(0.1, Sight.of(Kind.DEUTAN, 0.1).severity, 0.0)
    }

    // ---- fixing ----
    @Test fun lightnessAloneIsEnoughMostOfTheTime() {
        val r = Untangle.solve(brownAndOlive, everyone)
        assertEquals(1, r.before.size)
        assertTrue(r.left.isEmpty())
        assertEquals(1, r.changed.size)
        val i = r.changed.first()
        assertEquals(brownAndOlive[i].oklch.c3, r.colours[i].oklch.c3, 1e-6)
        assertNotEquals(brownAndOlive[i].oklch.c1, r.colours[i].oklch.c1, 1e-3)
        // Still clear once the colours are written as hex.
        assertTrue(Untangle.clashes(r.colours.map { Colour.fromArgb(it.toArgb()) }, everyone).isEmpty())
    }

    @Test fun hueMovesOnlyWhenLightnessCannot() {
        // Every lightness the first colour could take is taken by a locked green it would clash with.
        val palette = colours("#b07661", "#2e3800", "#404b12", "#525e27", "#66733b", "#7a8750", "#8f9d64", "#a4b379", "#bac98e", "#d0e0a4")
        val r = Untangle.solve(palette, listOf(Sight(Kind.DEUTAN)), locked = (1..9).toSet())
        assertTrue(r.before.isNotEmpty())
        assertTrue(r.left.isEmpty())
        assertEquals(setOf(0), r.changed)
        assertNotEquals(palette[0].oklch.c3, r.colours[0].oklch.c3, 1.0)
        assertEquals(palette.drop(1), r.colours.drop(1))
    }

    @Test fun lockedColoursStayAndWhatCannotBeFixedIsReported() {
        val all = Untangle.solve(brownAndOlive, everyone, locked = setOf(0, 1))
        assertEquals(brownAndOlive, all.colours)
        assertTrue(all.changed.isEmpty())
        assertEquals(all.before, all.left)
        assertEquals(listOf(0 to 1), all.left.map { it.first to it.second })
        assertTrue(Kind.DEUTAN in all.left[0].kinds)
        val one = Untangle.solve(brownAndOlive, everyone, locked = setOf(0))
        assertEquals(brownAndOlive[0], one.colours[0])
        assertEquals(setOf(1), one.changed)
        assertTrue(one.left.isEmpty())
    }

    @Test fun leavesAClearPaletteAndNearTwinsAlone() {
        val clear = colours("#000000", "#ffffff")
        assertEquals(clear, Untangle.solve(clear, everyone).colours)
        // Too alike for typical vision to begin with: the palette's own choice, not a clash.
        val twins = colours("#336699", "#34679a")
        assertEquals(twins, Untangle.solve(twins, everyone).colours)
        assertTrue(Untangle.solve(emptyList(), everyone).colours.isEmpty())
    }

    @Test(timeout = 120_000) fun keepsItsPromisesOnAnyPalette() {
        val random = Random(17)
        repeat(12) { n ->
            val size = 3 + n % 10
            val palette = List(size) { Colour.srgb(random.nextDouble(), random.nextDouble(), random.nextDouble()) }
            val locked = if (n % 2 == 0) setOf(n % size) else emptySet()
            val r = Untangle.solve(palette, everyone, locked)
            assertEquals("the same answer twice", r, Untangle.solve(palette, everyone, locked))
            assertTrue(r.changed.none { it in locked })
            for (i in palette.indices) {
                if (i in r.changed) assertTrue(r.colours[i].inGamut(Gamut.SRGB)) else assertEquals(palette[i], r.colours[i])
            }
            assertTrue(r.left.size < r.before.size || r.changed.isEmpty())
            // Nothing it clears is cleared by making two colours look the same.
            val left = r.left.map { it.first to it.second }.toSet()
            for (i in palette.indices) for (j in i + 1 until size) {
                if (i to j in left || Difference.de2000(palette[i], palette[j]) < Untangle.THRESHOLD) continue
                assertTrue(Difference.de2000(r.colours[i], r.colours[j]) >= Untangle.THRESHOLD)
                for (s in everyone) {
                    assertTrue(Difference.de2000(Vision.simulate(r.colours[i], s), Vision.simulate(r.colours[j], s)) >= Untangle.THRESHOLD)
                }
            }
        }
    }
}
