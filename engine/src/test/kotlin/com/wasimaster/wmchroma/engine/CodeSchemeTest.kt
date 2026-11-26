package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.make.CodeScheme
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Editor and terminal themes from palettes: readable, complete, and the palette's own. */
class CodeSchemeTest {
    private fun p(vararg hex: String) = hex.map { Parse.colour(it)!! }

    private val palettes = listOf(
        p("#e63946"),
        p("#264653", "#e9c46a"),
        p("#264653", "#2a9d8f", "#e9c46a", "#f4a261", "#e76f51"),
        p("#808080", "#c0c0c0", "#202020"),
        p("#ff0000", "#00ff00", "#0000ff", "#ffff00", "#ff00ff", "#00ffff", "#ffffff", "#000000"),
        listOf(Colour(Space.DISPLAY_P3, 0.0, 1.0, 0.3), Colour(Space.DISPLAY_P3, 1.0, 0.1, 0.6)),
        emptyList(),
    )

    /** Contrast as the written hex will give it, not the colour before rounding. */
    private fun ratio(fg: Colour, bg: Colour) = Contrast.wcag(Colour.fromArgb(fg.toArgb()), Colour.fromArgb(bg.toArgb()))

    @Test fun everyTextColourReadsOnTheBackground() {
        for (pal in palettes) for (dark in listOf(true, false)) for (high in listOf(false, true)) {
            val s = CodeScheme.of(pal, dark, high)
            val text = if (high) 7.0 else 4.5
            val x = s.syntax
            val parts = listOf(x.keyword, x.function, x.string, x.number, x.constant, x.type, x.variable, x.parameter, x.property, x.operator, x.punctuation, x.tag, x.attribute) +
                (1..6).map { s.ansi[it] } + (9..14).map { s.ansi[it] } + listOf(s.error, s.warning, s.info, s.hint, s.added, s.changed, s.removed)
            for (c in parts) assertTrue("$pal dark=$dark high=$high: ${ratio(c, s.background)}", ratio(c, s.background) >= text)
            assertTrue(ratio(s.foreground, s.background) >= 7.0)
            assertTrue(ratio(s.muted, s.background) >= s.mutedContrast)
            assertTrue(ratio(s.cursor, s.background) >= 3.0)
        }
    }

    @Test fun sixteenTerminalColoursAllInSrgb() {
        for (pal in palettes) for (dark in listOf(true, false)) {
            val s = CodeScheme.of(pal, dark)
            assertEquals(16, s.ansi.size)
            for (c in s.ansi + listOf(s.background, s.surface, s.selection, s.foreground)) assertTrue(c.inGamut(Gamut.SRGB, 1e-4))
        }
    }

    @Test fun groundIsDarkOrLightAsAsked() {
        for (pal in palettes) {
            assertTrue(CodeScheme.of(pal, dark = true).background.oklch.c1 < 0.3)
            assertTrue(CodeScheme.of(pal, dark = false).background.oklch.c1 > 0.9)
        }
    }

    @Test fun aPaletteColourStandsInForTheTerminalColourOfItsHue() {
        val red = Parse.colour("#e63946")!!
        val s = CodeScheme.of(listOf(red, Parse.colour("#457b9d")!!), dark = true)
        // Same hue as the palette's red; only lightness may move, to read on the ground.
        assertTrue(CodeScheme.hueGap(s.ansi[1].oklch.c3, red.oklch.c3) < 3.0)
    }

    @Test fun mainCodePartsGetDifferentColours() {
        for (pal in palettes) for (dark in listOf(true, false)) {
            val x = CodeScheme.of(pal, dark).syntax
            val main = listOf(x.keyword, x.function, x.string, x.number, x.type).map { it.toArgb() }
            assertEquals("$pal", main.size, main.toSet().size)
        }
    }

    @Test fun theLeadColourIsTheKeywordColourWhenItIsNotGreenOrWarm() {
        val violet = Parse.colour("#7b2cbf")!!
        val s = CodeScheme.of(listOf(violet, Parse.colour("#cdb4db")!!), dark = true)
        assertTrue(CodeScheme.hueGap(s.syntax.keyword.oklch.c3, violet.oklch.c3) < 3.0)
    }

    @Test fun aDarkQuietPaletteColourBecomesTheBackground() {
        val ink = Parse.colour("#1d2433")!!
        val s = CodeScheme.of(listOf(ink, Parse.colour("#ff8a5b")!!), dark = true)
        assertEquals(ink.toArgb(), s.background.toArgb())
    }

    @Test fun sameColoursSameScheme() {
        val pal = palettes[2]
        assertEquals(CodeScheme.of(pal, true), CodeScheme.of(pal, true))
    }

    @Test fun spreadFillsTheWidestGaps() {
        val hues = CodeScheme.spread(listOf(0.0), 4)
        assertEquals(listOf(0.0, 180.0, 90.0, 270.0), hues)
        assertEquals(listOf(10.0, 200.0), CodeScheme.spread(listOf(10.0, 20.0, 200.0), 2))
    }
}
