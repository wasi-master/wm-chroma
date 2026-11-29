package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.image.Slice
import com.wasimaster.wmchroma.engine.image.Slices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The three cuts through OKLCH and CIE LCH: their points, their edges and their pictures. */
class SlicesTest {
    private val spaces = listOf(Space.OKLCH, Space.LCH)
    private val gamuts = Gamut.entries

    /** A fixed coordinate for each cut that leaves it something to show. */
    private fun fixedFor(slice: Slice, space: Space): List<Double> = when (slice) {
        Slice.HUE -> listOf(25.0, 140.0, 265.0)
        Slice.LIGHTNESS -> listOf(0.3, 0.6, 0.85).map { it * Slices.lightnessMax(space) }
        Slice.CHROMA -> listOf(0.1, 0.4, 0.7).map { it * Slices.span(space, false) }
    }

    @Test fun aColourSitsWhereItWasMade() {
        for (space in spaces) for (slice in Slice.entries) for (fixed in fixedFor(slice, space)) {
            val span = Slices.span(space, false)
            for (u in listOf(0.1, 0.5, 0.9)) for (v in listOf(0.2, 0.6, 0.8)) {
                val c = Slices.colourAt(slice, space, u, v, fixed, span)
                val (pu, pv) = Slices.position(slice, space, c, span, 0.0)
                val where = "$space $slice fixed $fixed at $u, $v"
                assertEquals(where, u, pu, 1e-9)
                assertEquals(where, v, pv, 1e-9)
                assertEquals(where, fixed, Slices.fixedOf(slice, space, c, 0.0), 1e-9)
            }
        }
    }

    /** A grey has no hue of its own: it takes the one handed in. */
    @Test fun aGreyTakesTheFallbackHue() {
        val grey = Colour(Space.OKLCH, 0.5, 0.0, Double.NaN)
        assertEquals(200.0, Slices.fixedOf(Slice.HUE, Space.OKLCH, grey, 200.0), 1e-9)
        assertEquals(200.0 / 360, Slices.position(Slice.CHROMA, Space.OKLCH, grey, 0.37, 200.0).first, 1e-9)
    }

    /** The spans hold the gamuts they are for, and not by much. */
    @Test fun theSpanHoldsItsGamut() {
        for (space in spaces) for ((g, rec) in listOf(Gamut.DISPLAY_P3 to false, Gamut.REC2020 to true)) {
            val span = Slices.span(space, rec)
            var most = 0.0
            for (h in 0 until 360 step 2) for (i in 1 until 50) {
                most = maxOf(most, Slices.maxChroma(space, Slices.lightnessMax(space) * i / 50, h.toDouble(), g))
            }
            assertTrue("$space $g: $most over $span", most <= span)
            assertTrue("$space $g: $most far under $span", most >= span * 0.9)
        }
    }

    /** Just inside an edge the gamut shows the colour; just outside it does not. */
    @Test fun theEdgeIsWhereTheGamutEnds() {
        val step = 0.004
        for (space in spaces) for (g in gamuts) for (slice in Slice.entries) for (fixed in fixedFor(slice, space)) {
            val span = Slices.span(space, true)
            val e = Slices.edge(slice, space, fixed, g, span, 73)
            // Not the outermost columns: next to black and white the gamut is thinner than a step can test.
            for (i in 2 until e.columns - 2) {
                val u = i.toDouble() / (e.columns - 1)
                val top = e.top[i]
                val bottom = e.bottom[i]
                val where = "$space $g $slice fixed $fixed column $i"
                if (top.isNaN()) {
                    assertTrue(where, bottom.isNaN())
                    continue
                }
                assertTrue("$where: $top above $bottom", top <= bottom)
                // A stretch too thin to step inside of says nothing either way.
                if (bottom - top > 3 * step) {
                    assertTrue("$where inside the top", Slices.colourAt(slice, space, u, top + step, fixed, span).inGamut(g, 1e-6))
                    if (slice == Slice.CHROMA) assertTrue("$where inside the bottom", Slices.colourAt(slice, space, u, bottom - step, fixed, span).inGamut(g, 1e-6))
                }
                if (top > step) assertFalse("$where past the top", Slices.colourAt(slice, space, u, top - step, fixed, span).inGamut(g, 1e-6))
                if (slice == Slice.CHROMA && bottom < 1 - step) {
                    assertFalse("$where past the bottom", Slices.colourAt(slice, space, u, bottom + step, fixed, span).inGamut(g, 1e-6))
                }
            }
        }
    }

    /**
     * Against trying every lightness in turn: wherever that finds colours the gamut shows, the
     * search finds the stretch, and its ends reach the first and last of them. Narrow stretches
     * near white are the ones a search by the least excess walks past.
     */
    @Test fun lightnessRangeFindsNarrowStretches() {
        val out = DoubleArray(2)
        val steps = 600
        for (space in spaces) for (g in listOf(Gamut.SRGB, Gamut.DISPLAY_P3)) {
            val top = Slices.lightnessMax(space)
            val span = Slices.span(space, false)
            for (hue in 0 until 360 step 5) for (ci in 1..12) {
                val c = span * ci / 12
                // Above the darkest thirtieth, where OKLab folds a sliver of its own next to black.
                val shown = (steps / 30 until steps).filter { Colour(space, top * it / steps, c, hue.toDouble()).inGamut(g, 0.0) }
                if (shown.size < 4) continue
                val r = Math.toRadians(hue.toDouble())
                val where = "$space $g hue $hue chroma $c"
                assertTrue(where, Slices.lightnessRange(space, c, cos(r), sin(r), g, out))
                assertTrue("$where low ${out[0]}", out[0] <= top * shown.first() / steps + top * 1e-3)
                assertTrue("$where high ${out[1]}", out[1] >= top * shown.last() / steps - top * 1e-3)
            }
        }
    }

    /** Past every hue's reach, a chroma has no lightness at all; at none, it has them all. */
    @Test fun lightnessRangeAtTheExtremes() {
        val out = DoubleArray(2)
        for (space in spaces) {
            val r = Math.toRadians(140.0)
            assertFalse(Slices.lightnessRange(space, Slices.span(space, true) * 1.2, cos(r), sin(r), Gamut.SRGB, out))
            assertTrue(Slices.lightnessRange(space, 0.0, cos(r), sin(r), Gamut.SRGB, out))
            assertEquals(0.0, out[0], 0.0)
            assertEquals(Slices.lightnessMax(space), out[1], 0.0)
        }
    }

    /** Wherever the finger is, what it picks is a colour the screen shows, with the cut's coordinate kept. */
    @Test fun aPickStaysInsideTheGamut() {
        for (space in spaces) for (g in listOf(Gamut.SRGB, Gamut.DISPLAY_P3)) for (slice in Slice.entries) for (fixed in fixedFor(slice, space)) {
            val span = Slices.span(space, false)
            for (ui in 0..12) for (vi in 0..12) {
                val u = ui / 12.0; val v = vi / 12.0
                val c = Slices.pick(slice, space, u, v, fixed, g, span)
                val where = "$space $g $slice fixed $fixed at $u, $v: $c"
                assertTrue(where, c.inGamut(g, 1e-5))
                assertEquals(where, fixed, c[slice.fixed], 1e-9)
                // Inside the gamut the finger picks what is under it.
                val raw = Slices.colourAt(slice, space, u, v, fixed, span)
                // To a thousandth of each coordinate's range: the searches for an edge stop finer than that, not at nothing.
                val range = doubleArrayOf(Slices.lightnessMax(space), span, 360.0)
                if (raw.inGamut(g, 0.0)) for (k in 0..2) assertEquals("$where coordinate $k", raw[k], c[k], range[k] * 1e-3)
            }
        }
    }

    /** A chroma only a wider gamut has: the pick gives it up and lands inside the screen's. */
    @Test fun aPickGivesUpChromaNoHueHas() {
        val c = Slices.pick(Slice.CHROMA, Space.OKLCH, 0.4, 0.4, 0.45, Gamut.SRGB, 0.47)
        assertTrue("$c", c.inGamut(Gamut.SRGB, 1e-5))
        assertTrue("$c", c.c2 < 0.45)
    }

    /** The picture against the plain way, for the pixels the gamut shows. */
    @Test fun thePictureMatchesThePlainColours() {
        val w = 40; val h = 24
        for (space in spaces) for (g in listOf(Gamut.SRGB, Gamut.DISPLAY_P3)) for (slice in Slice.entries) for (fixed in fixedFor(slice, space)) {
            val span = Slices.span(space, false)
            val out = ByteArray(w * h * 4)
            Slices.render(slice, space, fixed, w, h, g, span, out)
            for (y in 0 until h) for (x in 0 until w) {
                val t = Slices.colourAt(slice, space, x.toDouble() / (w - 1), y.toDouble() / (h - 1), fixed, span).to(g.space)
                val i = (y * w + x) * 4
                val where = "$space $g $slice fixed $fixed x $x y $y"
                assertEquals(where, -1, out[i + 3].toInt())
                if (!listOf(t.c1, t.c2, t.c3).all { it in 0.002..0.998 }) continue
                for ((k, ch) in listOf(t.c1, t.c2, t.c3).withIndex()) {
                    val want = (ch * 255).roundToInt()
                    assertTrue("$where ch $k: ${out[i + k].toInt() and 0xFF} vs $want", abs((out[i + k].toInt() and 0xFF) - want) <= 1)
                }
            }
        }
    }

    /** The hills stand on black and white, where no hue has any chroma, and rise between. */
    @Test fun theTerrainStandsOnBlackAndWhite() {
        for (space in spaces) {
            val t = Slices.terrain(space, Gamut.SRGB, Slices.span(space, false), 37, 21)
            for (i in 0 until t.cols) {
                assertEquals(0f, t.height[i], 0f)
                assertEquals(0f, t.height[(t.rows - 1) * t.cols + i], 0f)
                assertEquals(0xFF000000.toInt(), t.argb[i])
                assertEquals(0xFFFFFFFF.toInt(), t.argb[(t.rows - 1) * t.cols + i])
            }
            assertTrue(t.height.max() in 0.5f..1f)
        }
    }
}
