package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.image.Recolour
import com.wasimaster.wmchroma.engine.image.RecolourMode
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Photos in a palette's colours. */
class RecolourTest {
    private val palette = listOf("#1b263b", "#e0a458", "#f4f1de").map { Parse.colour(it)!! }

    /** A grey ramp from black on the left to white on the right, 64 by 8. */
    private val ramp = IntArray(64 * 8) { i -> val v = (i % 64) * 255 / 63; (0xFF shl 24) or (v shl 16) or (v shl 8) or v }

    /** Two flat halves, a dark red and a light blue, with a little noise. */
    private val halves = IntArray(64 * 64) { i ->
        val x = i % 64
        val n = (i * 7919) % 9 - 4
        val (r, g, b) = if (x < 32) Triple(140 + n, 30 + n, 40 + n) else Triple(150 + n, 190 + n, 230 + n)
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun near(a: Int, b: Int, by: Int = 3) =
        abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) <= by && abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) <= by && abs((a and 0xFF) - (b and 0xFF)) <= by

    @Test fun strengthNoneLeavesThePhotoAsItWas() {
        for (mode in RecolourMode.entries) {
            val out = Recolour.plan(ramp, 64, 8, palette, mode).apply(ramp, 0.0)
            for (i in ramp.indices) assertTrue("${mode.id} $i", near(out[i], ramp[i], 1))
        }
    }

    @Test fun mapRunsFromThePalettesDarkestToItsLightest() {
        val out = Recolour.plan(ramp, 64, 8, palette, RecolourMode.MAP).apply(ramp)
        assertTrue(near(out[0], palette[0].toArgb(), 4))
        assertTrue(near(out[63], palette[2].toArgb(), 4))
        val back = Recolour.plan(ramp, 64, 8, palette, RecolourMode.MAP, reverse = true).apply(ramp)
        assertTrue(near(back[0], palette[2].toArgb(), 4))
    }

    @Test fun duotoneUsesTheTwoEnds() {
        val out = Recolour.plan(ramp, 64, 8, palette, RecolourMode.DUOTONE).apply(ramp)
        assertTrue(near(out[0], palette[0].toArgb(), 4))
        assertTrue(near(out[63], palette[2].toArgb(), 4))
    }

    @Test fun posterGivesOnlyPaletteColours() {
        val argb = palette.map { it.toArgb() }
        val out = Recolour.plan(halves, 64, 64, palette, RecolourMode.POSTER).apply(halves)
        // Each pixel is one of the palette's colours, to the last step of rounding.
        assertTrue(out.all { p -> argb.any { near(p, it, 1) } })
    }

    @Test fun swapMatchesTheMainColoursByLightness() {
        val two = listOf(Parse.colour("#2d6a4f")!!, Parse.colour("#ffd166")!!)
        val out = Recolour.plan(halves, 64, 64, two, RecolourMode.SWAP).apply(halves)
        // The darker half takes the darker colour, the lighter half the lighter one.
        val left = Colour.fromArgb(out[32 * 64 + 8]); val right = Colour.fromArgb(out[32 * 64 + 56])
        assertTrue(Difference.close(left, two[0]))
        assertTrue(Difference.close(right, two[1]))
    }

    @Test fun opacityIsKept() {
        val see = IntArray(4) { (0x40 shl 24) or 0x808080 }
        val out = Recolour.plan(see, 2, 2, palette, RecolourMode.MAP).apply(see)
        assertTrue(out.all { (it ushr 24) == 0x40 })
    }

    @Test fun keepLightKeepsEachPixelsLightness() {
        val o = com.wasimaster.wmchroma.engine.image.RecolourOptions(keepLight = true)
        for (mode in listOf(RecolourMode.MAP, RecolourMode.DUOTONE, RecolourMode.POSTER, RecolourMode.GRADE)) {
            val out = Recolour.plan(halves, 64, 64, palette, mode).apply(halves, o)
            for (i in listOf(5, 40, 2000, 4000)) {
                val before = Colour.fromArgb(halves[i]).oklch.c1; val after = Colour.fromArgb(out[i]).oklch.c1
                assertTrue("$mode at $i: $before to $after", abs(before - after) < 0.04)
            }
        }
    }

    @Test fun protectedGreysStayGrey() {
        val o = com.wasimaster.wmchroma.engine.image.RecolourOptions(protectGreys = 1.0)
        val out = Recolour.plan(ramp, 64, 8, palette, RecolourMode.MAP).apply(ramp, o)
        for (i in ramp.indices) assertTrue("at $i", near(ramp[i], out[i]))
    }

    @Test fun protectedSkinStaysAsItWas() {
        val skin = IntArray(16) { (0xFF shl 24) or (0xC6 shl 16) or (0x8E shl 8) or 0x6E }
        val o = com.wasimaster.wmchroma.engine.image.RecolourOptions(protectSkin = true)
        val out = Recolour.plan(skin, 4, 4, palette, RecolourMode.MAP).apply(skin, o)
        assertTrue(Integer.toHexString(out[0]), near(skin[0], out[0], 8))
    }

    @Test fun softPosterBlendsWhereHardDoesNot() {
        val hard = Recolour.plan(ramp, 64, 8, palette, RecolourMode.POSTER).apply(ramp)
        val soft = Recolour.plan(ramp, 64, 8, palette, RecolourMode.POSTER).apply(ramp, com.wasimaster.wmchroma.engine.image.RecolourOptions(softness = 1.0))
        assertTrue(hard.toSet().size <= palette.size)
        assertTrue(soft.toSet().size > palette.size)
    }

    @Test fun planWorksAtAnySize() {
        val small = Recolour.plan(halves, 64, 64, palette, RecolourMode.SWAP)
        val big = IntArray(halves.size * 4) { halves[it % halves.size] }
        assertEquals(big.size, small.apply(big).size)
    }

    private object Difference {
        /** Within a few OKLab steps: the noise in the photo moves the result a little. */
        fun close(a: Colour, b: Colour) = com.wasimaster.wmchroma.engine.measure.Difference.deOk(a, b) < 6.0
    }
}
