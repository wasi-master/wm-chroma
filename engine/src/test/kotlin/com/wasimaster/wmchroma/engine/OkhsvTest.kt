package com.wasimaster.wmchroma.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class OkhsvTest {
    @Test fun thePrimariesSitInTheTopRightCorner() {
        for (argb in listOf(0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00, 0xFF00FFFF, 0xFFFF00FF)) {
            val (s, v) = Okhsv.of(Colour.fromArgb(argb.toInt()))
            assertEquals("saturation of %x".format(argb), 1.0, s, 3e-3)
            assertEquals("value of %x".format(argb), 1.0, v, 3e-3)
        }
    }

    @Test fun greysHaveNoSaturationAndAnEvenValue() {
        assertEquals(0.0 to 1.0, Okhsv.of(Colour.White).let { it.first to Math.round(it.second * 1e6) / 1e6 })
        assertEquals(0.0 to 0.0, Okhsv.of(Colour.Black))
        // The value of a grey is close to its CIE lightness: #808080 is L* 53.6.
        val (s, v) = Okhsv.of(Colour.fromArgb(0xFF808080.toInt()))
        assertEquals(0.0, s, 0.0)
        assertEquals(0.536, v, 0.005)
    }

    @Test fun thereAndBack() {
        for (h in 0 until 360 step 7) for (si in 0..10) for (vi in 1..10) {
            val s = si / 10.0; val v = vi / 10.0
            val c = Okhsv.toOklch(h.toDouble(), s, v)
            val (s2, v2) = Okhsv.of(c)
            assertEquals("v at $h $s $v", v, v2, 1e-6)
            if (s > 0) {
                assertEquals("s at $h $s $v", s, s2, 1e-6)
                assertTrue("hue at $h $s $v", abs(((c.c3 - h) % 360 + 540) % 360 - 180) < 1e-6)
            }
        }
    }

    @Test fun theWholeSquareIsInsideSrgbAndItsCornerOnTheEdge() {
        for (h in 0 until 360) {
            for (si in 0..20) for (vi in 0..20) {
                val rgb = Okhsv.toOklch(h.toDouble(), si / 20.0, vi / 20.0).to(Space.SRGB)
                for (x in listOf(rgb.c1, rgb.c2, rgb.c3)) assertTrue("hue $h s $si v $vi gives $x", x > -4e-3 && x < 1 + 4e-3)
            }
            // Full saturation and value: one channel at the top, one near the bottom.
            val corner = Okhsv.toOklch(h.toDouble(), 1.0, 1.0).to(Space.SRGB)
            assertEquals("hue $h", 1.0, maxOf(corner.c1, corner.c2, corner.c3), 4e-3)
            assertEquals("hue $h", 0.0, minOf(corner.c1, corner.c2, corner.c3), 2e-2)
        }
    }

    @Test fun blackAtZeroValue() {
        val c = Okhsv.toOklch(120.0, 0.7, 0.0)
        assertEquals(0.0, c.c1, 0.0)
        assertEquals(0.0, c.c2, 0.0)
    }

    @Test fun aColourOutsideSrgbIsPastTheSquareAndSrgbsAreNot() {
        val plane = com.wasimaster.wmchroma.engine.image.Plane.OKHSV
        // Display P3's green is well past sRGB's: the sliders can reach it, the square cannot.
        assertTrue(plane.isOutside(Colour(Space.DISPLAY_P3, 0.0, 1.0, 0.0)))
        for (argb in listOf(0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFFFF, 0xFF000000, 0xFF808080, 0xFF3366CC)) {
            assertTrue("%x inside".format(argb), !plane.isOutside(Colour.fromArgb(argb.toInt())))
        }
    }
}
