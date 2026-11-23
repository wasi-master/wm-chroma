package com.wasimaster.wmchroma.engine

import com.github.ajalt.colormath.model.Oklab
import com.github.ajalt.colormath.model.RGB
import com.github.ajalt.colormath.model.RGBColorSpaces
import com.github.ajalt.colormath.model.XYZ
import com.wasimaster.wmchroma.engine.m3.M3
import com.wasimaster.wmchroma.engine.m3.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class ConvertTest {
    private fun near(expected: Double, actual: Double, tol: Double, what: String = "") =
        assertTrue("$what expected $expected got $actual", abs(expected - actual) <= tol)

    private fun nearHue(expected: Double, actual: Double, tol: Double) {
        val d = abs(((expected - actual) % 360 + 540) % 360 - 180)
        assertTrue("hue expected $expected got $actual", d <= tol)
    }

    @Test fun redToOklch() {
        // CSS Color 4, sample conversions: sRGB red.
        val c = Colour.srgb(1.0, 0.0, 0.0).oklch
        near(0.6279553606145516, c.c1, 1e-7, "L")
        near(0.25768330773615683, c.c2, 1e-7, "C")
        nearHue(29.2338851923426, c.c3, 1e-5)
    }

    @Test fun redToLab() {
        val c = Colour.srgb(1.0, 0.0, 0.0).to(Space.LAB)
        near(54.29054294696968, c.c1, 1e-4)
        near(80.80492033462421, c.c2, 1e-4)
        near(69.89098825896275, c.c3, 1e-4)
    }

    @Test fun whiteIsAchromaticInOklch() {
        val c = Colour.White.oklch
        near(1.0, c.c1, 1e-7)
        assertTrue("white chroma ${c.c2}", c.c2 < 1e-6)
        assertTrue(c.c3.isNaN())
    }

    @Test fun hslAndHwbOfAKnownColour() {
        val hsl = Colour.srgb(0.2, 0.4, 0.6).to(Space.HSL)
        nearHue(210.0, hsl.c1, 1e-9); near(0.5, hsl.c2, 1e-12); near(0.4, hsl.c3, 1e-12)
        val hwb = Colour.srgb(0.2, 0.4, 0.6).to(Space.HWB)
        nearHue(210.0, hwb.c1, 1e-9); near(0.2, hwb.c2, 1e-12); near(0.4, hwb.c3, 1e-12)
        val hsv = Colour.srgb(0.2, 0.4, 0.6).to(Space.HSV)
        near(2.0 / 3, hsv.c2, 1e-12); near(0.6, hsv.c3, 1e-12)
    }

    @Test fun greyKeepsItsHueBetweenHslAndHsv() {
        val g = Colour(Space.HSV, 120.0, 0.0, 0.5)
        assertEquals(120.0, g.to(Space.HSL).c1, 0.0)
        assertEquals(120.0, g.to(Space.HSL).to(Space.HSV).c1, 0.0)
    }

    @Test fun roundTripsEverySpace() {
        val r = Random(7)
        repeat(2000) {
            val c = Colour.srgb(r.nextDouble(), r.nextDouble(), r.nextDouble())
            for (s in Space.entries) {
                if (s == Space.HCT) continue
                val back = c.to(s).to(Space.SRGB)
                near(c.c1, back.c1, 1e-9, "$s r"); near(c.c2, back.c2, 1e-9, "$s g"); near(c.c3, back.c3, 1e-9, "$s b")
            }
        }
    }

    @Test fun hctRoundTripsTo8Bit() {
        val r = Random(3)
        repeat(300) {
            val argb = 0xFF000000.toInt() or r.nextInt(0x1000000)
            val back = Colour.fromArgb(argb).to(Space.HCT).toArgb()
            assertEquals(Integer.toHexString(argb), Integer.toHexString(back))
        }
    }

    @Test fun agreesWithColormath() {
        val r = Random(11)
        repeat(500) {
            val a = r.nextDouble(); val b = r.nextDouble(); val c = r.nextDouble()
            val mine = Colour.srgb(a, b, c)
            val theirs = RGB(a.toFloat(), b.toFloat(), c.toFloat())
            val ok = mine.oklab; val tok = theirs.toOklab()
            near(tok.l.toDouble(), ok.c1, 2e-4, "oklab L"); near(tok.a.toDouble(), ok.c2, 2e-4, "oklab a"); near(tok.b.toDouble(), ok.c3, 2e-4, "oklab b")
            // Lab is left out: colormath adapts to D50 differently from CSS Color 4, which redToLab checks.
            val p3 = mine.to(Space.DISPLAY_P3); val tp3 = theirs.convertTo(RGBColorSpaces.DisplayP3)
            near(tp3.r.toDouble(), p3.c1, 2e-4, "p3 r"); near(tp3.g.toDouble(), p3.c2, 2e-4, "p3 g"); near(tp3.b.toDouble(), p3.c3, 2e-4, "p3 b")
            val xyz = mine.to(Space.XYZ_D65); val txyz = theirs.toXYZ()
            near(txyz.x.toDouble(), xyz.c1, 2e-4, "x"); near(txyz.y.toDouble(), xyz.c2, 2e-4, "y"); near(txyz.z.toDouble(), xyz.c3, 2e-4, "z")
        }
        // Keep the imports honest about what is compared.
        assertTrue(Oklab(0.5f, 0f, 0f).l > 0 && XYZ(0.1f, 0.1f, 0.1f).y > 0)
    }

    @Test fun gamutMappingKeepsHueAndLightness() {
        val vivid = Colour.oklch(0.7, 0.4, 150.0)
        assertTrue(!vivid.inGamut())
        val m = vivid.mapped(Gamut.SRGB)
        assertTrue(m.inGamut(Gamut.SRGB, 1e-9))
        val back = m.oklch
        // CSS mapping accepts a clip within one JND (0.02 in OKLab), which can move hue a few degrees.
        nearHue(150.0, back.c3, 4.0)
        near(0.7, back.c1, 0.03)
        assertTrue(back.c2 < 0.4)
    }

    @Test fun mappingIsIdempotentAndLeavesGamutColoursAlone() {
        val r = Random(5)
        repeat(300) {
            val c = Colour.oklch(r.nextDouble(0.02, 0.98), r.nextDouble(0.0, 0.37), r.nextDouble(0.0, 360.0))
            val m = c.mapped(Gamut.SRGB)
            val again = m.mapped(Gamut.SRGB)
            near(m.c1, again.c1, 1e-12); near(m.c2, again.c2, 1e-12); near(m.c3, again.c3, 1e-12)
        }
        val inside = Colour.srgb(0.3, 0.5, 0.7)
        assertEquals(inside, inside.mapped(Gamut.SRGB))
    }

    @Test fun p3IsWiderThanSrgb() {
        val p3Red = Colour(Space.DISPLAY_P3, 1.0, 0.0, 0.0)
        assertTrue(!p3Red.inGamut(Gamut.SRGB))
        assertTrue(p3Red.inGamut(Gamut.DISPLAY_P3))
        assertTrue(Colour.srgb(1.0, 0.0, 0.0).inGamut(Gamut.DISPLAY_P3))
        val e = GamutEdge.maxChroma(0.6, 30.0, Gamut.DISPLAY_P3)
        val s = GamutEdge.maxChroma(0.6, 30.0, Gamut.SRGB)
        assertTrue("p3 $e srgb $s", e > s)
    }

    @Test fun materialBaselineSeed() {
        // Golden master at material-color-utilities 6.0.0, spec 2021: seed #6750A4, tonal spot, light.
        val s = M3.scheme(0xFF6750A4.toInt())
        assertEquals("ff65558f", Integer.toHexString(s[Role.PRIMARY]))
        assertEquals("ffffffff", Integer.toHexString(s[Role.ON_PRIMARY]))
    }
}
