package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpectralTest {
    private fun hex(s: String) = Parse.colour(s)!!
    private fun equal(vararg s: String) = Mix.paint(s.map { hex(it) to 1.0 })
    private fun near(want: String, got: Colour) {
        val de = Difference.de2000(hex(want), got)
        assertTrue("wanted $want, ΔE $de", de < 0.5)
    }

    /** The two mixes in spectral.js's own README. */
    @Test fun matchesThePublishedMixes() {
        near("#3D933E", equal("#002185", "#FCD200"))
        near("#8D7964", equal("#FCF046", "#E53166", "#3375DA"))
    }

    /** The old three-band model made near-black here, and its hue alone did not show it. */
    @Test fun blueAndYellowMakeAGreenThatIsNotMud() {
        for ((blue, yellow) in listOf("#1F3B8F" to "#F5D400", "#0000FF" to "#FFFF00")) {
            val g = equal(blue, yellow).oklch
            assertTrue("lightness ${g.c1}", g.c1 > 0.5)
            assertTrue("chroma ${g.c2}", g.c2 > 0.08)
            assertTrue("hue ${g.c3}", g.c3 in 110.0..170.0)
        }
    }

    @Test fun whiteLightensRed() {
        val red = hex("#FF0000")
        val tint = equal("#FF0000", "#FFFFFF")
        assertTrue(tint.oklch.c1 > red.oklch.c1 + 0.01)
        assertTrue("ΔE ${Difference.de2000(red, tint)}", Difference.de2000(red, tint) > 5)
    }

    @Test fun amountsAreInProportionAndOrderDoesNotMatter() {
        val blue = hex("#1F3B8F"); val yellow = hex("#F5D400")
        val one = Mix.paint(listOf(blue to 1.0, yellow to 3.0))
        val ten = Mix.paint(listOf(yellow to 30.0, blue to 10.0, hex("#C0262D") to 0.0))
        assertEquals(0.0, Difference.de2000(one, ten), 1e-6)
        near("#99B72E", one)
        near("#427C43", Mix.paint(listOf(blue to 3.0, yellow to 1.0)))
    }

    @Test fun aColourAloneStaysItself() {
        for (s in listOf("#000000", "#FFFFFF", "#1F3B8F", "#FF0000", "#808080")) {
            assertEquals(hex(s).toArgb(), equal(s).toArgb())
            assertEquals(hex(s).toArgb(), equal(s, s).toArgb())
        }
    }

    @Test fun everyMixIsAColourInsideSrgb() {
        val ends = listOf("#000000", "#FFFFFF", "#FF0000", "#00FF00", "#0000FF", "#00FFFF", "#FF00FF", "#FFFF00")
        for (a in ends) for (b in ends) {
            val c = equal(a, b)
            assertTrue("$a and $b", c.isValid && c.inGamut(Gamut.SRGB, 1e-4))
        }
    }
}
