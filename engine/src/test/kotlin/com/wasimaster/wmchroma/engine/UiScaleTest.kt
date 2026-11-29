package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.make.Scale
import com.wasimaster.wmchroma.engine.make.Step
import com.wasimaster.wmchroma.engine.make.UiScale
import com.wasimaster.wmchroma.engine.make.UiUse
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class UiScaleTest {
    private fun c(hex: String) = Parse.colour(hex)!!
    private val bases = listOf("#3b82f6", "#ffd400", "#0a2540", "#ffffff", "#000000", "#808080", "#e5484d", "#fff7c0", "#ffff00", "#080808", "#111133").map(::c) +
        listOf(Colour(Space.DISPLAY_P3, 1.0, 0.0, 0.0), Colour.oklch(0.7, 0.35, 150.0), Colour.oklch(0.6, 0.0, Double.NaN), Colour.oklch(0.55, 0.1, 20.0, 0.5))

    /** The ladder as it was before it could be pinned or drifted. */
    private fun before(base: Colour, gamut: Gamut): List<Step> {
        val names = listOf("50", "100", "200", "300", "400", "500", "600", "700", "800", "900", "950")
        val ls = listOf(0.971, 0.936, 0.885, 0.808, 0.704, 0.637, 0.577, 0.505, 0.444, 0.396, 0.258)
        val cs = listOf(0.013, 0.032, 0.062, 0.114, 0.191, 0.237, 0.245, 0.213, 0.177, 0.141, 0.092).map { it / 0.245 }
        val ok = base.oklch
        val h = ok.hueOr(0.0)
        val k = ls.indices.minBy { abs(ls[it] - ok.c1) }
        val peak = if (cs[k] < 1e-6) ok.c2 else ok.c2 / cs[k]
        return ls.indices.map { i ->
            if (i == k) Step(names[i], base, isBase = true)
            else Step(names[i], Colour(Space.OKLCH, ls[i], minOf(peak * cs[i], GamutEdge.maxChroma(ls[i], h, gamut)), ok.c3, base.alpha))
        }
    }

    // ---- the 50 to 950 scale ----
    @Test fun tailwindWithDefaultArgumentsIsUnchanged() {
        for (b in bases) {
            for (g in Gamut.entries) assertEquals(before(b, g), Scale.tailwind(b, g))
            assertEquals(before(b, Gamut.SRGB), Scale.tailwind(b))
            assertEquals(before(b, Gamut.SRGB), Scale.tailwind(b, pin = null, drift = 0.0))
            // Asked for the step it would take anyway, nothing moves.
            assertEquals(Scale.tailwind(b), Scale.tailwind(b, pin = Scale.nearest(b)))
        }
    }

    @Test fun pinnedScalesKeepTheBaseAndOnlyGetDarker() {
        for (b in bases) for (pin in 0..10) for (drift in listOf(0.0, 25.0)) {
            val s = Scale.tailwind(b, pin = pin, drift = drift)
            assertEquals(Scale.tailwindNames, s.map { it.name })
            assertEquals(b, s[pin].colour)
            assertEquals(listOf(pin), s.indices.filter { s[it].isBase })
            val l = s.map { it.colour.oklch.c1 }
            for (i in 1 until l.size) {
                val why = "$b at ${s[pin].name}: $l"
                // White has nothing lighter and black nothing darker, so there the steps may only tie.
                if (b == c("#ffffff") || b == c("#000000")) assertTrue(why, l[i] <= l[i - 1] + 1e-6) else assertTrue(why, l[i] < l[i - 1])
            }
            for ((i, st) in s.withIndex()) if (i != pin) assertTrue(st.name, st.colour.inGamut(Gamut.SRGB, 1e-4))
        }
    }

    @Test fun driftTurnsTheEndsOppositeWaysLittleByLittle() {
        val base = c("#3b82f6")
        val h = base.oklch.c3
        val s = Scale.tailwind(base, drift = 20.0)
        val k = s.indexOfFirst { it.isBase }
        fun turned(i: Int) = ((s[i].colour.oklch.c3 - h + 540) % 360) - 180
        for (i in s.indices) if (i != k) {
            assertTrue(s[i].name, if (i < k) turned(i) > 0 else turned(i) < 0)
            assertTrue(s[i].name, abs(turned(i)) <= 20.0 + 1e-6)
        }
        for (i in 1..k) assertTrue(abs(turned(i)) < abs(turned(i - 1)) + 1e-6)
        for (i in k until s.lastIndex) assertTrue(abs(turned(i + 1)) > abs(turned(i)) - 1e-6)
        assertEquals(base, s[k].colour)
        // A drift with no hue to turn changes nothing.
        val grey = Colour.oklch(0.6, 0.0, Double.NaN)
        assertEquals(Scale.tailwind(grey), Scale.tailwind(grey, drift = 20.0))
    }

    // ---- the twelve steps ----
    private fun hexed(x: Colour) = Colour.fromArgb(x.toArgb())

    private fun checkScale(base: Colour, dark: Boolean) {
        val s = UiScale.of(base, dark)
        val why = "$base dark=$dark"
        assertEquals(why, 12, s.steps.size)
        val hex = s.steps.map(::hexed)
        // The targets hold on the colours as they are copied, not only as they were worked out.
        for (g in 0..4) {
            assertTrue(why, Contrast.wcag(hex[UiUse.LOW_TEXT.ordinal], hex[g]) >= UiScale.LOW_TEXT)
            assertTrue(why, Contrast.wcag(hex[UiUse.HIGH_TEXT.ordinal], hex[g]) >= UiScale.HIGH_TEXT)
        }
        for (g in 0..1) assertTrue(why, Contrast.wcag(hex[UiUse.STRONG_BORDER.ordinal], hex[g]) >= UiScale.STRONG_BORDER)
        assertTrue(why, s.worst(UiUse.LOW_TEXT)!! >= UiScale.LOW_TEXT)
        assertTrue(why, s.labelContrast >= 4.5)
        assertNotEquals(why, hex[UiUse.SOLID.ordinal], hex[UiUse.SOLID_HOVER.ordinal])
        // Backgrounds and borders move steadily away from the page, and so do the two texts.
        val l = hex.map { it.oklch.c1 }
        val way = if (dark) 1 else -1
        for (i in 1..7) assertTrue("$why $l", way * (l[i] - l[i - 1]) > 0)
        assertTrue(why, way * (l[11] - l[10]) > 0)
        // Step 9 is the base to the last digit, or else it says it is not and shows up on the page.
        if (s.baseUsed) assertEquals(why, base.copy(alpha = 1.0), s[UiUse.SOLID])
        else assertTrue(why, Contrast.wcag(hex[UiUse.SOLID.ordinal], hex[0]) >= UiScale.STRONG_BORDER)
    }

    @Test fun everyTargetIsMetAfterMapping() {
        val random = Random(4)
        val many = bases + List(60) { Colour.srgb(random.nextInt(256) / 255.0, random.nextInt(256) / 255.0, random.nextInt(256) / 255.0) }
        for (b in many) for (dark in listOf(false, true)) checkScale(b, dark)
    }

    @Test fun aBaseTooCloseToThePageIsNotTheSolid() {
        for (x in listOf("#ffffff", "#fff7c0", "#dddddd")) {
            assertFalse(x, UiScale.of(c(x), dark = false).baseUsed)
            assertTrue(x, UiScale.of(c(x), dark = true).baseUsed)
        }
        for (x in listOf("#000000", "#080808")) {
            assertFalse(x, UiScale.of(c(x), dark = true).baseUsed)
            assertTrue(x, UiScale.of(c(x), dark = false).baseUsed)
        }
        for (dark in listOf(false, true)) assertTrue(UiScale.of(c("#3b82f6"), dark).baseUsed)
    }

    @Test fun greysStayGrey() {
        for (dark in listOf(false, true)) for (x in UiScale.of(c("#808080"), dark).steps) assertTrue(x.oklch.c2 < 0.003)
    }
}
