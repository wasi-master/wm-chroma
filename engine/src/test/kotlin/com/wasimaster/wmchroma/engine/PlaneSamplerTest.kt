package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.image.Fast
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.PlaneRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** The fast plane renderer against the plain way: each pixel a [Colour], converted. */
class PlaneSamplerTest {
    private val hues = listOf(25.0, 140.0, 265.0)

    /** Every plane, both gamuts, small (one thread) and large (many): the same colours as the plain way. */
    @Test fun fastRendererMatchesThePlainOne() {
        for (plane in Plane.entries) for (g in listOf(Gamut.SRGB, Gamut.DISPLAY_P3)) for (hue in hues) for (size in listOf(24, 120)) {
            val fixed = if (plane == Plane.SPECTRUM) 0.7 else hue
            val span = PlaneRenderer.span(plane, fixed, g)
            val out = ByteArray(size * size * 4)
            PlaneRenderer.render(plane, fixed, size, size, g, out, span)
            for (y in 0 until size) for (x in 0 until size) {
                val u = x.toDouble() / (size - 1); val v = y.toDouble() / (size - 1)
                val c = plane.colourAt(u, v, fixed, span = span)
                val t = c.to(g.space)
                // Away from the edge, where a hair of rounding cannot change which side a pixel is on.
                val clear = listOf(t.c1, t.c2, t.c3).all { it in 0.002..0.998 }
                if (!clear || (plane == Plane.HCT && !c.reachable())) continue
                val i = (y * size + x) * 4
                val where = "$plane $g hue $fixed size $size x $x y $y"
                assertEquals(where, -1, out[i + 3].toInt())
                for ((k, ch) in listOf(t.c1, t.c2, t.c3).withIndex()) {
                    val want = (ch.coerceIn(0.0, 1.0) * 255).roundToInt()
                    assertTrue("$where ch $k: ${out[i + k].toInt() and 0xFF} vs $want", abs((out[i + k].toInt() and 0xFF) - want) <= 1)
                }
            }
        }
    }

    @Test fun halvesAreTheFloatsRounded() {
        val w = 40; val h = 30
        for (plane in listOf(Plane.OKLCH, Plane.LCH, Plane.OKHSV, Plane.HCT)) {
            val floats = FloatArray(w * h * 4); val halves = ShortArray(w * h * 4)
            PlaneRenderer.renderLinear(plane, 140.0, w, h, Gamut.DISPLAY_P3, floats)
            PlaneRenderer.renderHalf(plane, 140.0, w, h, Gamut.DISPLAY_P3, halves)
            for (i in floats.indices) assertEquals("$plane $i", Fast.half(floats[i]), halves[i])
        }
    }

    @Test fun halfRoundsAsIeeeDoes() {
        assertEquals(0x3C00.toShort(), Fast.half(1f))
        assertEquals(0x3800.toShort(), Fast.half(0.5f))
        assertEquals(0xC000.toShort(), Fast.half(-2f))
        assertEquals(0x0000.toShort(), Fast.half(0f))
        assertEquals(0x7BFF.toShort(), Fast.half(65504f))
        assertEquals(0x7C00.toShort(), Fast.half(1e6f))
        // The smallest subnormal, and halfway below it rounding to even (zero).
        assertEquals(0x0001.toShort(), Fast.half(5.9604645e-8f))
        assertEquals(0x0000.toShort(), Fast.half(2.9802322e-8f))
        // 1 + 2^-11 is halfway between 1 and the next half: to even, 1.
        assertEquals(0x3C00.toShort(), Fast.half(1f + 1f / 2048))
        assertEquals(0x3C01.toShort(), Fast.half(1f + 3f / 4096))
    }

    @Test fun byteTableRoundsAsThePowerDoes() {
        var off = 0
        val n = 200_000
        for (i in 0..n) {
            val v = i.toDouble() / n
            val want = (Convert.linearToSrgb(v) * 255).roundToInt()
            val got = Fast.srgbByte(v)
            assertTrue("v $v", abs(got - want) <= 1)
            if (got != want) off++
        }
        assertTrue("$off off by one", off <= 2)
        assertEquals(0, Fast.srgbByte(-0.1)); assertEquals(255, Fast.srgbByte(1.2)); assertEquals(0, Fast.srgbByte(Double.NaN))
        for (i in 0..1000) assertEquals(Convert.srgbToLinear(i / 1000.0), Fast.toLinear(i / 1000.0), 1e-7)
    }

    @Test fun okhsvColumnsAreToOklch() {
        val s = DoubleArray(11) { it / 10.0 }
        val lv = DoubleArray(11); val cv = DoubleArray(11); val scale = DoubleArray(11)
        val out = DoubleArray(2)
        for (hue in hues) {
            Okhsv.columns(hue, s, lv, cv, scale)
            for (i in s.indices) for (value in listOf(0.0, 0.3, 0.8, 1.0)) {
                val want = Okhsv.toOklch(hue, s[i], value)
                Okhsv.value(value, lv[i], cv[i], scale[i], out)
                assertEquals(want.c1, out[0], 1e-12); assertEquals(want.c2, out[1], 1e-12)
            }
        }
    }

    @Test fun fastEdgeIsTheSlowOne() {
        for (hue in hues) for (k in 1 until 50) {
            val l = k / 50.0
            val slow = run {
                val o = DoubleArray(3); var lo = 0.0; var hi = 0.5
                repeat(24) { val mid = (lo + hi) / 2; Convert.oklchToLinear(l, mid, hue, Gamut.DISPLAY_P3, o); if (o.all { it in -1e-7..1 + 1e-7 }) lo = mid else hi = mid }
                lo
            }
            assertEquals(slow, GamutEdge.maxChroma(l, hue, Gamut.DISPLAY_P3), 1e-6)
        }
    }
}
