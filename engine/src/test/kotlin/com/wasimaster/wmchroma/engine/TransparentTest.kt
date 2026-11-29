package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.format.AlphaMode
import com.wasimaster.wmchroma.engine.format.FormatOptions
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Transparent
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TransparentTest {
    private fun hex(c: Colour) = Formats.Hex.write(c, FormatOptions(alpha = AlphaMode.ALWAYS))
    private fun alpha(c: Colour) = c.toArgb() ushr 24
    private fun rgb(r: Int, g: Int, b: Int) = Colour.fromArgb((255 shl 24) or (r shl 16) or (g shl 8) or b)

    @Test fun knownAnswers() {
        assertEquals("#0066ff19", hex(Transparent.over(rgb(230, 240, 255), Colour.White).colour))
        assertEquals("#ffffff01", hex(Transparent.over(rgb(1, 1, 1), Colour.Black).colour))
        // Black on white and white on black leave no room for anything but a solid.
        assertEquals("#000000ff", hex(Transparent.over(Colour.Black, Colour.White).colour))
        assertEquals("#ffffffff", hex(Transparent.over(Colour.White, Colour.Black).colour))
        // The background itself needs nothing on it.
        val same = Transparent.over(rgb(18, 52, 86), rgb(18, 52, 86))
        assertEquals(0, alpha(same.colour))
        assertEquals(0.0, same.gap, 0.0)
    }

    @Test fun blendsToTheSameEightBits() {
        val random = Random(9)
        repeat(1500) {
            val solid = rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256))
            val bg = when (it % 3) { 0 -> Colour.White; 1 -> Colour.Black; else -> rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256)) }
            val t = Transparent.over(solid, bg)
            assertEquals(0, t.off)
            assertTrue("${t.gap}", t.gap < 0.5)
            assertEquals(solid.toArgb(), t.result.toArgb())
            // The app's own blend, in doubles, agrees once it is rounded.
            assertEquals(solid.toArgb(), Contrast.over(t.colour, bg).toArgb())
        }
    }

    @Test fun noLowerAlphaWorks() {
        val random = Random(5)
        fun can(s: Int, b: Int, a: Int) = (0..255).any { f -> (2 * (f * a + b * (255 - a)) + 255) / 510 == s }
        repeat(12) {
            val s = IntArray(3) { random.nextInt(256) }
            val b = IntArray(3) { random.nextInt(256) }
            val found = alpha(Transparent.over(rgb(s[0], s[1], s[2]), rgb(b[0], b[1], b[2])).colour)
            val lowest = (0..255).first { a -> (0..2).all { i -> can(s[i], b[i], a) } }
            assertEquals(lowest, found)
        }
    }

    @Test fun whatIsCopiedReadsBackTheSame() {
        for (a in 0..255) {
            val c = Colour.fromArgb((a shl 24) or 0x336699)
            for (legacy in listOf(true, false)) {
                val text = Formats.Rgb.write(c, FormatOptions(legacy = legacy, alpha = AlphaMode.ALWAYS))
                assertEquals(text, c.toArgb(), Parse.colour(text)!!.toArgb())
            }
            assertEquals(c.toArgb(), Parse.colour(hex(c))!!.toArgb())
        }
    }

    @Test fun takesWideAndTranslucentColoursAsOpaqueSrgb() {
        val wide = Colour(Space.DISPLAY_P3, 1.0, 0.2, 0.1)
        val t = Transparent.over(wide, Colour.White)
        assertEquals(wide.toArgb(), t.result.toArgb())
        val half = Colour.srgb(0.2, 0.4, 0.6, 0.5)
        assertEquals(half.copy(alpha = 1.0).toArgb(), Transparent.over(half, Colour.White.copy(alpha = 0.3)).result.toArgb())
    }
}
