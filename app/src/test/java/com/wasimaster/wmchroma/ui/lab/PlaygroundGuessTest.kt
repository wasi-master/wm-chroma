package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaygroundGuessTest {
    private fun hex(c: Colour) = Formats.Hex.write(c).uppercase()
    private val tetrad = listOf("#3366FF", "#FF9933", "#33CC99", "#CC3366").map { Parse.colour(it)!! }
    private val creamInk = listOf("#F6F1E7", "#2B2A28", "#C8553D", "#588B8B", "#F28F3B").map { Parse.colour(it)!! }

    /** The screen's parts for [colours], with the choices put together as the Playground does. */
    private fun parts(colours: List<Colour>, dark: Boolean, depth: Depth = Depth.STANDARD, lean: Lean = Lean.PALETTE): Map<Part, Colour> {
        val choices = (colours + kin(colours) + neutrals(colours, dark, depth, lean) + listOf(Colour.White, Colour.Black)).distinctBy { Formats.Hex.write(it) }
        return guessParts(choices, colours.size, dark, depth).mapValues { choices[it.value] }
    }

    private fun lightness(c: Colour) = c.oklch.c1

    @Test fun lightModeLaysWhiteCardsOnAnOffWhitePage() {
        val p = parts(tetrad, dark = false)
        val bg = p.getValue(Part.BACKGROUND)
        assertNotEquals(hex(Colour.White), hex(bg))
        assertTrue(lightness(bg) in 0.96..0.99)
        assertEquals(hex(Colour.White), hex(p.getValue(Part.SURFACE)))
        assertNotEquals(hex(Colour.Black), hex(p.getValue(Part.TEXT)))
    }

    @Test fun darkModeIsDarkGreyWithLighterCards() {
        val p = parts(tetrad, dark = true)
        val bg = p.getValue(Part.BACKGROUND)
        val surface = p.getValue(Part.SURFACE)
        assertNotEquals(hex(Colour.Black), hex(bg))
        assertTrue(lightness(bg) in 0.15..0.23)
        assertTrue(lightness(surface) > lightness(bg) + 0.03)
        assertNotEquals(hex(Colour.White), hex(p.getValue(Part.TEXT)))
    }

    @Test fun pureWhiteAndBlackStayOnOffer() {
        assertEquals(hex(Colour.White), hex(parts(tetrad, dark = false, depth = Depth.PURE).getValue(Part.BACKGROUND)))
        val dark = parts(tetrad, dark = true, depth = Depth.PURE)
        assertEquals(hex(Colour.Black), hex(dark.getValue(Part.BACKGROUND)))
        assertTrue(lightness(dark.getValue(Part.SURFACE)) > 0.15)
    }

    @Test fun aPalettesOwnCreamStillTakesThePage() {
        assertEquals("#F6F1E7", hex(parts(creamInk, dark = false).getValue(Part.BACKGROUND)))
    }

    @Test fun greyNeutralsCarryNoHue() {
        for (dark in listOf(false, true)) for (c in neutrals(tetrad, dark, Depth.STANDARD, Lean.GREY)) assertTrue(c.oklch.c2 < 0.002)
    }

    @Test fun paletteNeutralsLeanToItsHue() {
        val bg = neutrals(tetrad, dark = true, Depth.STANDARD, Lean.PALETTE)[0].oklch
        val lead = tetrad.maxBy { it.oklch.c2 }.oklch
        assertTrue(bg.c2 > 0.008)
        assertTrue(kotlin.math.abs(((bg.c3 - lead.c3 + 540) % 360) - 180) < 20)
    }
}
