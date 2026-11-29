package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.PlaneRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

class OkhslTest {
    private fun apart(a: Double, b: Double) = abs(((a - b) % 360 + 540) % 360 - 180)

    /** The primaries are as saturated as there is, at the lightnesses the published method gives them. */
    @Test fun thePrimariesAreFullySaturated() {
        val lightness = mapOf(
            0xFFFF0000 to 0.5681, 0xFF00FF00 to 0.8445, 0xFF0000FF to 0.3666,
            0xFFFFFF00 to 0.9627, 0xFF00FFFF to 0.8898, 0xFFFF00FF to 0.6533,
        )
        for ((argb, want) in lightness) {
            val (s, l) = Okhsl.of(Colour.fromArgb(argb.toInt()))
            assertEquals("saturation of %x".format(argb), 1.0, s, 1e-3)
            assertEquals("lightness of %x".format(argb), want, l, 1e-4)
        }
    }

    @Test fun whiteBlackAndGreysHaveNoSaturation() {
        assertEquals(0.0, Okhsl.of(Colour.White).first, 0.0)
        assertEquals(1.0, Okhsl.of(Colour.White).second, 1e-6)
        assertEquals(0.0 to 0.0, Okhsl.of(Colour.Black))
        // A grey's lightness is close to its CIE lightness: #808080 is L* 53.6.
        val (s, l) = Okhsl.of(Colour.fromArgb(0xFF808080.toInt()))
        assertEquals(0.0, s, 0.0)
        assertEquals(0.536, l, 0.005)
        for (hue in listOf(0.0, 200.0, Double.NaN)) for (sat in listOf(0.0, 0.5, 1.0)) {
            val white = Okhsl.toOklch(hue, sat, 1.0)
            assertEquals(1.0, white.c1, 0.0); assertEquals(0.0, white.c2, 0.0); assertTrue(white.c3.isNaN())
            val black = Okhsl.toOklch(hue, sat, 0.0)
            assertEquals(0.0, black.c1, 0.0); assertEquals(0.0, black.c2, 0.0); assertTrue(black.c3.isNaN())
        }
        val grey = Okhsl.toOklch(120.0, 0.0, 0.5, 0.4)
        assertEquals(0.0, grey.c2, 0.0)
        assertTrue(grey.c3.isNaN())
        assertEquals(0.4, grey.alpha, 0.0)
        assertEquals(0.5, Okhsl.lightness(grey), 1e-12)
    }

    @Test fun thereAndBack() {
        for (h in 0 until 360 step 5) for (si in 0..19) for (li in 1..49) {
            val s = si / 20.0; val l = li / 50.0
            val where = "$h $s $l"
            val c = Okhsl.toOklch(h.toDouble(), s, l)
            val (s2, l2) = Okhsl.of(c)
            assertEquals("l at $where", l, l2, 1e-9)
            assertEquals("l alone at $where", l, Okhsl.lightness(c), 1e-9)
            assertEquals("s at $where", s, s2, 1e-6)
            if (s > 0) assertTrue("hue at $where", apart(c.c3, h.toDouble()) < 1e-9)
        }
    }

    /** At full saturation a hair of chroma may go to stay inside sRGB: the saturation reads nearly 1. */
    @Test fun theEdgeComesBackToo() {
        for (h in 0 until 360 step 5) for (li in 1..49) {
            val (s, l) = Okhsl.of(Okhsl.toOklch(h.toDouble(), 1.0, li / 50.0))
            assertEquals("s at $h ${li / 50.0}", 1.0, s, 1e-3)
            assertEquals(li / 50.0, l, 1e-9)
        }
    }

    @Test fun eightBitColoursComeBackAsTheyWere() {
        for (r in 0..255 step 15) for (g in 0..255 step 15) for (b in 0..255 step 15) {
            val c = Colour.srgb(r / 255.0, g / 255.0, b / 255.0)
            val (s, l) = Okhsl.of(c)
            // Past 1 only by what the fitted edge falls short: a colour there is held to the edge.
            assertTrue("$r $g $b reads saturation $s", s in 0.0..1.03)
            if (s > 0.97) continue
            assertEquals("$r $g $b", c.toArgb(), Okhsl.toOklch(c.oklch.c3, s, l).toArgb())
        }
    }

    @Test fun theWholeRectangleIsInsideSrgb() {
        // Blue's own hue, where sRGB's side caves in, a hundredth of a degree at a time as well.
        val hues = (0..360).map { it.toDouble() } + (0..40).map { 263.95 + it / 100.0 } + Colour.fromArgb(0xFF0000FF.toInt()).oklch.c3
        for (h in hues) for (li in 0..25) for (si in 0..10) {
            val c = Okhsl.toOklch(h, si / 10.0, li / 25.0)
            assertTrue("hue $h s ${si / 10.0} l ${li / 25.0} gives ${c.to(Space.SRGB)}", c.isValid && c.inGamut(Gamut.SRGB, 1e-7))
        }
        // Near black and white too, where the sums are at their thinnest.
        for (l in listOf(1e-9, 1e-6, 1e-3, 1 - 1e-3, 1 - 1e-6, 1 - 1e-9, 1 - 1e-16)) for (h in 0 until 360 step 15) for (s in listOf(0.0, 0.5, 0.8, 1.0)) {
            val c = Okhsl.toOklch(h.toDouble(), s, l)
            assertTrue("hue $h s $s l $l gives $c", c.isValid && c.inGamut(Gamut.SRGB, 1e-7))
        }
    }

    /** And reaches its edge: at full saturation some channel is at an end of its range. */
    @Test fun fullSaturationIsOnTheEdge() {
        for (h in 0 until 360 step 5) for (li in 1..19) {
            val c = Okhsl.toOklch(h.toDouble(), 1.0, li / 20.0).to(Space.SRGB_LINEAR)
            val nearest = minOf(c.c1, c.c2, c.c3, minOf(1 - c.c1, 1 - c.c2, 1 - c.c3))
            assertTrue("hue $h l ${li / 20.0}: $c", nearest < 2e-3)
        }
    }

    @Test fun saturationMakesMoreChroma() {
        for (h in 0 until 360 step 15) for (l in listOf(0.1, 0.37, 0.6, 0.9, 0.97)) {
            var last = -1.0
            for (si in 0..50) {
                val c = Okhsl.toOklch(h.toDouble(), si / 50.0, l).c2
                assertTrue("hue $h l $l s ${si / 50.0}", c > last)
                last = c
            }
        }
    }

    /** Pure blue darkens to darker pure blues: it does not jump to another colour at the first step. */
    @Test fun blueStaysBlueAsItDarkens() {
        val blue = Colour.fromArgb(0xFF0000FF.toInt())
        for (li in 2..36) {
            val c = Okhsl.toOklch(blue.oklch.c3, 1.0, li / 100.0).to(Space.SRGB)
            assertTrue("$li: $c", c.c1 < 0.01 && c.c2 < 0.01 && c.c3 > 0.05)
        }
    }

    @Test fun whatIsPastTheRangeIsHeldToItAndAWiderColourReadsPastOne() {
        assertEquals(Okhsl.toOklch(30.0, 1.0, 0.5), Okhsl.toOklch(30.0, 1.7, 0.5))
        assertEquals(1.0, Okhsl.toOklch(30.0, 0.5, 1.2).c1, 0.0)
        assertTrue(Okhsl.of(Colour(Space.DISPLAY_P3, 0.0, 1.0, 0.0)).first > 1.0)
        var last = 1.0
        for (i in 1..20) {
            val s = Okhsl.of(Colour.oklch(0.7, 0.25 + i * 0.05, 140.0)).first
            assertTrue("chroma step $i gives $s", s > last && s.isFinite())
            last = s
        }
    }

    // ---- the plane ----

    @Test fun thePlaneHoldsTheLightnessAndKnowsIt() {
        val plane = Plane.OKHSL
        assertFalse(plane.fixesHue)
        assertFalse(plane.hasEdge)
        assertEquals(plane, Plane.of("okhsl"))
        for (l in listOf(0.0, 0.2, 0.55, 0.9, 1.0)) for (u in listOf(0.0, 0.1, 0.7, 1.0)) for (v in listOf(0.0, 0.4, 1.0)) {
            val c = plane.colourAt(u, v, l, 0.5)
            assertEquals("$u $v $l", l, plane.fixedOf(c, 99.0), 1e-9)
            assertEquals(0.5, c.alpha, 0.0)
            val (u2, v2) = plane.position(c)
            // Its hue stays put even on a grey, black or white, and its two sides stay apart.
            assertEquals("$u $v $l", u, u2, 1e-9)
            if (l > 0.0 && l < 1.0) assertEquals("$u $v $l", v, v2, 1e-3) else assertEquals(1.0, v2, 0.0)
        }
        // However often a drag reads its lightness back, it does not creep.
        var l = 0.618
        repeat(2000) { i -> l = plane.fixedOf(plane.colourAt((i % 97) / 97.0, 0.0, l), 0.0) }
        assertEquals(0.618, l, 1e-9)
    }

    @Test fun onlyColoursOutsideSrgbAreBeyondThePlane() {
        assertTrue(Plane.OKHSL.isOutside(Colour(Space.DISPLAY_P3, 0.0, 1.0, 0.0)))
        for (argb in listOf(0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFF001373, 0xFFFFFFFF, 0xFF000000, 0xFF808080, 0xFF3366CC)) {
            assertFalse("%x".format(argb), Plane.OKHSL.isOutside(Colour.fromArgb(argb.toInt())))
        }
    }

    /** Small (one thread) and large (many), whole and zoomed: each pixel is the colour the plane gives there. */
    @Test fun theCpuPictureIsTheDirectConversion() {
        for (g in listOf(Gamut.SRGB, Gamut.DISPLAY_P3)) for (l in listOf(0.0, 0.08, 0.3, 0.5681, 0.75, 0.95, 1.0)) for (w in listOf(48, 120)) for (part in listOf(1.0, 0.25)) {
            val h = w - 7
            val u0 = if (part < 1) 0.3 else 0.0
            val v0 = if (part < 1) 0.1 else 0.0
            val bytes = ByteArray(w * h * 4)
            PlaneRenderer.render(Plane.OKHSL, l, w, h, g, bytes, u0 = u0, v0 = v0, part = part)
            val floats = FloatArray(w * h * 4)
            PlaneRenderer.renderLinear(Plane.OKHSL, l, w, h, g, floats, u0 = u0, v0 = v0, part = part, bleed = true)
            for (y in 0 until h) for (x in 0 until w) {
                val u = u0 + part * x / (w - 1); val v = v0 + part * y / (h - 1)
                val c = Okhsl.toOklch(u * 360, 1 - v, l)
                val t = c.to(g.space)
                val lin = c.to(Space.SRGB_LINEAR)
                val i = (y * w + x) * 4
                val where = "$g l $l size $w part $part x $x y $y"
                assertEquals(where, -1, bytes[i + 3].toInt())
                for (k in 0..2) {
                    val want = (t[k].coerceIn(0.0, 1.0) * 255).roundToInt()
                    assertTrue("$where ch $k: ${bytes[i + k].toInt() and 0xFF} vs $want", abs((bytes[i + k].toInt() and 0xFF) - want) <= 1)
                    assertEquals("$where ch $k", lin[k], floats[i + k].toDouble(), 2e-3)
                }
            }
        }
    }
}
