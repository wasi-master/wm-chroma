package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.PlaneRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HctPlaneTest {
    @Test fun edgeIsWhatSrgbHolds() {
        for (hue in listOf(25.0, 110.0, 200.0, 282.0)) {
            for (tone in listOf(20.0, 50.0, 80.0)) {
                val max = HctEdge.maxChroma(hue, tone)
                assertTrue("hue $hue tone $tone max $max", max > 5.0)
                // Asking for less than the edge gives what was asked; asking for more gives the edge.
                val inside = com.materialkolor.hct.Hct.from(hue, max * 0.6, tone)
                assertEquals(max * 0.6, inside.chroma, 0.6)
                assertEquals(tone, inside.tone, 0.6)
                assertEquals(max, com.materialkolor.hct.Hct.from(hue, max + 40, tone).chroma, 0.6)
            }
        }
        assertEquals(0.0, HctEdge.maxChroma(40.0, 0.0), 0.0)
        assertEquals(0.0, HctEdge.maxChroma(40.0, 100.0), 0.0)
    }

    @Test fun planeIsTransparentPastTheEdge() {
        val w = 48; val h = 48
        val out = ByteArray(w * h * 4)
        val span = PlaneRenderer.span(Plane.HCT, 282.0, Gamut.SRGB)
        PlaneRenderer.render(Plane.HCT, 282.0, w, h, Gamut.SRGB, out, span)
        val mid = h / 2
        // Greys on the left are always there; the far right at the top (tone 100) never is.
        assertEquals(-1, out[(mid * w) * 4 + 3].toInt())
        assertEquals(0, out[(w - 1) * 4 + 3].toInt())
        // The span fits the gamut: some row reaches nearly to the right side, none past it.
        val edge = PlaneRenderer.fence(282.0, Gamut.SRGB, 33, Plane.HCT, span)
        assertTrue(edge.max() in 0.85..1.0)
        // Each pixel left of the fence is drawn; each well right of it is not.
        for (y in 1 until h - 1) {
            val v = y.toDouble() / (h - 1)
            val e = HctEdge.maxChroma(282.0, (1 - v) * 100) / span
            for (x in 0 until w) {
                val u = x.toDouble() / (w - 1)
                val a = out[(y * w + x) * 4 + 3].toInt()
                if (u < e - 0.03) assertEquals("x $x y $y", -1, a)
                if (u > e + 0.03) assertEquals("x $x y $y", 0, a)
            }
        }
        // The deep picture agrees about what is inside.
        val floats = FloatArray(w * h * 4)
        PlaneRenderer.renderLinear(Plane.HCT, 282.0, w, h, Gamut.SRGB, floats, span)
        for (i in 0 until w * h) assertEquals(out[i * 4 + 3].toInt() and 0xFF, (floats[i * 4 + 3] * 255).toInt())
    }

    @Test fun positionUndoesColourAt() {
        val span = PlaneRenderer.span(Plane.HCT, 140.0, Gamut.SRGB)
        for ((u, v) in listOf(0.2 to 0.3, 0.4 to 0.5, 0.1 to 0.8)) {
            val c = Plane.HCT.colourAt(u, v, 140.0, span = span)
            assertTrue(c.reachable())
            // Through 8-bit sRGB and back, as a picked colour goes.
            val back = Colour.fromArgb(c.toArgb()).to(Space.HCT)
            val (bu, bv) = Plane.HCT.position(back, span)
            assertEquals(u, bu, 0.02); assertEquals(v, bv, 0.02)
            assertEquals(140.0, Plane.HCT.fixedOf(back, 0.0), 1.5)
        }
    }

    @Test fun trackSaysWhereTheGamutEnds() {
        val n = 60
        val inside = BooleanArray(n)
        // OKLCH chroma at a mid green: real at zero chroma, past sRGB at the top of the range.
        PlaneRenderer.trackInside(Colour.oklch(0.7, 0.1, 140.0), 1, n, Gamut.SRGB, inside)
        assertTrue(inside.first()); assertFalse(inside.last())
        val wide = BooleanArray(n)
        PlaneRenderer.trackInside(Colour.oklch(0.7, 0.1, 140.0), 1, n, Gamut.DISPLAY_P3, wide)
        assertTrue(wide.count { it } > inside.count { it })
        // Once out, it stays out along a chroma track.
        assertEquals(inside.indexOfFirst { !it }, inside.lastIndexOf(true) + 1)
        // HCT colours always land in sRGB, but past the edge they are not the chroma asked for.
        PlaneRenderer.trackInside(Colour(Space.HCT, 282.0, 30.0, 50.0), 1, n, Gamut.SRGB, inside)
        assertTrue(inside.first()); assertFalse(inside.last())
        assertFalse(Colour(Space.HCT, 282.0, 140.0, 50.0).reachable(Gamut.DISPLAY_P3))
        // Lightness at a grey is real from end to end.
        PlaneRenderer.trackInside(Colour.oklch(0.5, 0.0, 0.0), 0, n, Gamut.SRGB, inside)
        assertTrue(inside.all { it })
    }
}
