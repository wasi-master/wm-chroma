package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.make.Daily
import com.wasimaster.wmchroma.engine.make.Mood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyTest {
    @Test fun sameDaySamePalette() {
        assertEquals(Daily.of(20419).colours.map { it.toArgb() }, Daily.of(20419).colours.map { it.toArgb() })
    }

    @Test fun moodsNeverRepeatOnConsecutiveDays() {
        for (d in 19000L..21000L) assertNotEquals("day $d", Daily.moodOf(d), Daily.moodOf(d + 1))
    }

    @Test fun everyMoodComesRoundInEachRun() {
        val n = Mood.entries.size
        val start = 20000L - Math.floorMod(20000L, n.toLong())
        assertEquals(Mood.entries.toSet(), (start until start + n).map { Daily.moodOf(it) }.toSet())
    }

    @Test fun coloursAreInSrgbDarkToLightAndApart() {
        for (d in 20000L..20200L) {
            val p = Daily.of(d)
            assertEquals(5, p.colours.size)
            assertTrue(p.colours.all { it.inGamut(Gamut.SRGB, 1e-4) })
            val ls = p.colours.map { it.oklch.c1 }
            assertTrue("day $d lightness $ls", ls.first() < ls.last())
            val gap = p.colours.indices.flatMap { i -> (i + 1 until 5).map { j -> deltaEOk(p.colours[i], p.colours[j]) } }.min()
            assertTrue("day $d gap $gap", gap > 0.02)
        }
    }
}
