package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.image.GamutStops
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToLong

/** Where the lightness and chroma sliders of OKLCH and CIE LCH stop at a gamut's edge. */
class GamutStopsTest {
    private val both = listOf(Gamut.SRGB, Gamut.DISPLAY_P3)

    /** Every stop's colour is inside, is written in whole steps, and a little further is outside. */
    @Test fun eachStopIsTheLastStepInside() {
        for ((space, top, full) in listOf(Triple(Space.OKLCH, 1.0, 0.37), Triple(Space.LCH, 100.0, 150.0))) {
            val per = if (space == Space.OKLCH) 1000.0 else 10.0
            for (g in Gamut.entries) for (h in 0 until 360 step 40) for (l in 1..19) for (c in 1..9 step 2) for (channel in 0..1) {
                val colour = Colour(space, top * l / 20, full * c / 10, h.toDouble())
                val ch = space.channels[channel]
                for (stop in GamutStops.of(colour, channel, listOf(g))) {
                    val where = "$g $colour channel $channel stop $stop"
                    assertTrue(where, colour.with(channel, stop).inGamut(g, 0.0))
                    assertEquals(where, (stop * per).roundToLong() / per, stop, 1e-12)
                    assertTrue(where, stop > ch.min && stop < ch.max)
                    val beyond = listOf(stop - 1.5 / per, stop + 1.5 / per).filter { it in ch.min..ch.max }
                    assertTrue("$where is not at an edge", beyond.any { !colour.with(channel, it).inGamut(g, 0.0) })
                }
            }
        }
    }

    @Test fun aVividMidToneStopsWhereItShould() {
        val c = Colour.oklch(0.7, 0.1, 140.0)
        val (srgb, p3) = GamutStops.of(c, 1, both).also { assertEquals(2, it.size) }.toList()
        assertTrue(srgb < p3)
        assertEquals(GamutEdge.maxChroma(0.7, 140.0, Gamut.SRGB), srgb, 1.1e-3)
        assertEquals(GamutEdge.maxChroma(0.7, 140.0, Gamut.DISPLAY_P3), p3, 1.1e-3)
        // Lightness leaves each gamut at both ends.
        assertEquals(4, GamutStops.of(c.copy(c2 = 0.15), 0, both).size)
    }

    @Test fun thereAreNoneWhereNothingIsLeft() {
        assertEquals(0, GamutStops.of(Colour.oklch(0.7, 0.1, 140.0), 2, both).size)
        assertEquals(0, GamutStops.of(Colour(Space.HSL, 140.0, 0.5, 0.5), 1, both).size)
        assertEquals(0, GamutStops.of(Colour(Space.OKLCH, 0.5, 0.0, Double.NaN), 0, both).size)
        // Nothing this vivid at any lightness, and nothing vivid at black or white.
        assertEquals(0, GamutStops.of(Colour.oklch(0.5, 0.37, 190.0), 0, both).size)
        assertEquals(0, GamutStops.of(Colour.oklch(0.0, 0.1, 40.0), 1, both).size)
        assertEquals(0, GamutStops.of(Colour.oklch(1.0, 0.1, 40.0), 1, both).size)
        assertTrue(GamutStops.of(Colour(Space.OKLCH, 0.6, 0.0, Double.NaN), 1, both).isNotEmpty())
    }
}
