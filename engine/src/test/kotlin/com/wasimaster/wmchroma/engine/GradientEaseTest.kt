package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.mix.Bezier
import com.wasimaster.wmchroma.engine.mix.CssGradient
import com.wasimaster.wmchroma.engine.mix.Ease
import com.wasimaster.wmchroma.engine.mix.EaseKind
import com.wasimaster.wmchroma.engine.mix.GradientKind
import com.wasimaster.wmchroma.engine.mix.GradientStop
import com.wasimaster.wmchroma.engine.mix.HuePath
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.mix.RadialShape
import com.wasimaster.wmchroma.engine.mix.RadialSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradientEaseTest {
    private val red = Colour.srgb(1.0, 0.0, 0.0)
    private val blue = Colour.srgb(0.0, 0.0, 1.0)
    private val yellow = Colour.srgb(1.0, 1.0, 0.0)
    private val both = Ease(EaseKind.IN_OUT)

    private fun two(a: Colour, b: Colour, ease: Ease? = both) = listOf(GradientStop(a, 0.0, ease = ease), GradientStop(b, 1.0))

    /** Four numbers for a curve, any from 0 to 1. */
    private fun anyCurve(r: Random) = Bezier.of(List(4) { r.nextDouble() })!!

    /** The most any channel of two colours differs, over black or white, in 8-bit levels. */
    private fun levels(a: Colour, b: Colour): Double {
        var worst = 0.0
        for (i in 0..2) {
            val onBlack = a[i] * a.alpha - b[i] * b.alpha
            worst = max(worst, max(abs(onBlack), abs(onBlack - (a.alpha - b.alpha))))
        }
        return worst * 255
    }

    /** The colour at [t] among [stops] as SVG finds it, with colour and opacity mixed apart. */
    private fun apart(stops: List<GradientStop>, t: Double): Colour {
        val k = (0 until stops.lastIndex).last { stops[it].at <= t }
        val a = stops[k]; val b = stops[k + 1]
        val u = if (b.at - a.at < 1e-12) 1.0 else (t - a.at) / (b.at - a.at)
        fun ch(i: Int) = a.colour[i] + (b.colour[i] - a.colour[i]) * u
        return Colour.srgb(ch(0), ch(1), ch(2), ch(3))
    }

    private fun assertPlainMatches(name: String, g: CssGradient, within: Double = 2.5) {
        for (i in 0..1000) {
            val t = i / 1000.0
            val want = g.colourAt(t).mapped(Gamut.SRGB)
            assertTrue("$name at $t, premultiplied: ${levels(want, g.plain.colourAt(t))}", levels(want, g.plain.colourAt(t)) <= within)
            assertTrue("$name at $t, apart: ${levels(want, apart(g.plain.stops, t))}", levels(want, apart(g.plain.stops, t)) <= within)
        }
    }

    // ---- curves ----

    @Test
    fun aCurveIsReadByHowFarAcrossItIs() {
        // Reading it by its own parameter instead would give 0.15625 and 0.5 here.
        assertEquals(0.129162, EaseKind.IN_OUT.curve.at(0.25), 1e-5)
        assertEquals(0.315357, EaseKind.IN.curve.at(0.5), 1e-5)
        assertEquals(0.802403, EaseKind.CUSTOM.curve.at(0.5), 1e-5)
        val straight = Bezier(0.0, 0.0, 1.0, 1.0)
        for (i in 0..20) assertEquals(i / 20.0, straight.at(i / 20.0), 1e-9)
    }

    @Test
    fun everyCurveStartsAtNoughtEndsAtOneAndNeverTurnsBack() {
        val r = Random(1)
        val curves = List(300) { anyCurve(r) } + listOf(Bezier(1.0, 0.0, 0.0, 1.0), Bezier(0.0, 1.0, 1.0, 0.0), Bezier(1.0, 0.0, 1.0, 0.0), Bezier(0.0, 1.0, 0.0, 1.0))
        for (c in curves) {
            assertEquals(0.0, c.at(0.0), 0.0)
            assertEquals(1.0, c.at(1.0), 0.0)
            assertEquals(0.0, c.at(Double.NaN), 0.0)
            var last = 0.0
            for (i in 1..200) {
                val y = c.at(i / 200.0)
                assertTrue("$c at $i: $last then $y", y >= last - 1e-9 && y <= 1.0 + 1e-9)
                last = y
            }
        }
    }

    @Test
    fun aReversedCurveIsTheSameOneBackwards() {
        assertEquals(Ease(EaseKind.OUT), Ease(EaseKind.IN).reversed())
        assertEquals(EaseKind.OUT.curve, EaseKind.IN.curve.reversed())
        assertEquals(EaseKind.IN_OUT.curve, EaseKind.IN_OUT.curve.reversed())
        val r = Random(2)
        repeat(100) {
            val c = anyCurve(r)
            for (i in 1..9) assertEquals(1 - c.at(1 - i / 10.0), c.reversed().at(i / 10.0), 1e-6)
            assertEquals(c, c.reversed().reversed())
        }
    }

    @Test
    fun theTwoHalvesOfACutCurveMakeTheWhole() {
        for (kind in EaseKind.entries) for (cut in listOf(0.1, 0.4, 0.5, 0.8)) {
            val c = kind.curve
            val (a, b) = c.split(cut)
            val y = c.at(cut)
            for (i in 1..49) {
                val x = i / 50.0
                val joined = if (x < cut) y * a.at(x / cut) else y + (1 - y) * b.at((x - cut) / (1 - cut))
                assertEquals("$kind cut at $cut, $x", c.at(x), joined, 0.002)
            }
        }
        // Even where a half would need a handle outside the square, what comes back is a curve CSS allows.
        val r = Random(3)
        repeat(200) {
            val (a, b) = anyCurve(r).split(r.nextDouble())
            for (v in listOf(a.x1, a.y1, a.x2, a.y2, b.x1, b.y1, b.x2, b.y2)) assertTrue(v in 0.0..1.0)
        }
    }

    @Test
    fun aCurveIsReadFromItsNumbers() {
        val c = Bezier(0.42, 0.0, 0.58, 1.0)
        for (text in listOf("0.42, 0, 0.58, 1", "0.42 0 0.58 1", "cubic-bezier(0.42, 0, 0.58, 1)", " cubic-bezier( .42,0,.58,1.0 ); ", "(0.42,0,0.58,1)")) assertEquals(text, c, Bezier.parse(text))
        for (text in listOf("", "0.42, 0, 0.58", "0.42, 0, 0.58, 1, 1", "a, b, c, d", "0.34, 1.56, 0.64, 1", "-0.1, 0, 1, 1", "NaN, 0, 1, 1")) assertNull(text, Bezier.parse(text))
        val r = Random(4)
        repeat(100) { anyCurve(r).let { assertEquals(it, Bezier.parse(it.text)) } }
    }

    // ---- gradients with no easing ----

    @Test
    fun withoutEasingEveryLineIsAsItWas() {
        assertEquals("background: linear-gradient(90deg, #ff0000 0%, #0000ff 100%);\n", CssGradient(two(red, blue, null)).css())
        assertEquals("bg-[linear-gradient(90deg,#ff0000_0%,#0000ff_100%)]", CssGradient(two(red, blue, null)).tailwind())
        val hinted = CssGradient(listOf(GradientStop(red, 0.0, hint = 0.25), GradientStop(blue, 1.0)), repeating = true)
        assertEquals("background: repeating-linear-gradient(90deg, #ff0000 0%, 6.3%, #0000ff 25%);\n", hinted.css())
        val clear = CssGradient(two(red, red.copy(alpha = 0.0), null))
        assertTrue(clear.namesSpace && clear.cssImage().startsWith("linear-gradient(90deg in srgb, #ff0000 0%, oklch("))
        for (g in listOf(hinted, clear, CssGradient(two(red, blue, null), space = Space.OKLCH, path = HuePath.LONGER))) {
            assertFalse(g.eased)
            // Nothing is drawn from the plain stops, so the pixels are the colours themselves.
            val lut = IntArray(1024) { g.colourAt(it / 1023.0).toArgb() }
            assertTrue(g.render(64, 1).all { it in lut })
        }
        // A stop's easing is only for the gap after it: the last stop, and one with no gap, have none.
        assertFalse(CssGradient(listOf(GradientStop(red, 0.0), GradientStop(blue, 1.0, ease = both))).eased)
        assertFalse(CssGradient(listOf(GradientStop(red, 0.5, ease = both), GradientStop(blue, 0.5))).eased)
    }

    // ---- eased gradients ----

    @Test
    fun easingShapesItsOwnGapAndSetsTheHintAside() {
        val g = CssGradient(listOf(GradientStop(red, 0.0, hint = 0.2, ease = Ease(EaseKind.IN)), GradientStop(blue, 0.5), GradientStop(red, 1.0)))
        assertEquals(Mix.lerp(red, blue, EaseKind.IN.curve.at(0.5), Space.SRGB), g.colourAt(0.25))
        assertEquals(Mix.lerp(blue, red, 0.5, Space.SRGB), g.colourAt(0.75))
        // Taking the easing away brings the hint back.
        val hinted = CssGradient(g.stops.map { it.copy(ease = null) })
        assertEquals(Mix.lerp(red, blue, 0.5, Space.SRGB).c1, hinted.colourAt(0.1).c1, 1e-9)
        assertTrue(hinted.css().contains("#ff0000 0%, 10%, #0000ff 50%"))
    }

    @Test
    fun plainStopsMatchTheCurveHoweverAlphaIsMixed() {
        for (kind in EaseKind.entries) assertPlainMatches("black to white, $kind", CssGradient(two(Colour.Black, Colour.White, Ease(kind))))
        for (space in listOf(Space.SRGB, Space.OKLAB, Space.OKLCH, Space.SRGB_LINEAR, Space.LAB, Space.LCH, Space.HSL, Space.HWB, Space.DISPLAY_P3)) {
            assertPlainMatches("blue to yellow in $space", CssGradient(two(blue, yellow), space = space))
        }
        assertPlainMatches("the long way round", CssGradient(two(red, yellow), space = Space.OKLCH, path = HuePath.LONGER))
        assertPlainMatches("red to clear blue", CssGradient(two(red, blue.copy(alpha = 0.0))))
        assertPlainMatches("clear red to half blue", CssGradient(two(red.copy(alpha = 0.0), blue.copy(alpha = 0.5)), space = Space.OKLAB))
        assertPlainMatches("a hinted gap beside an eased one", CssGradient(listOf(GradientStop(red, 0.0, hint = 0.3), GradientStop(blue, 0.5, ease = both), GradientStop(yellow, 1.0))))
    }

    @Test
    fun stopsAreAddedOnlyWhereTheyShow() {
        fun count(g: CssGradient) = g.plain.stops.size
        // A curve that is a straight line needs none; an S from black to white about a dozen.
        assertEquals(2, count(CssGradient(two(red, blue, Ease(EaseKind.CUSTOM, Bezier(0.0, 0.0, 1.0, 1.0))))))
        assertTrue(count(CssGradient(two(Colour.Black, Colour.White))) in 8..18)
        // Two colours close together have less to get wrong.
        assertTrue(count(CssGradient(two(Colour.srgb(0.5, 0.5, 0.5), Colour.srgb(0.55, 0.55, 0.55)))) <= 5)
        // A plain gap beside an eased one gets none.
        val half = CssGradient(listOf(GradientStop(red, 0.0), GradientStop(blue, 0.5, ease = both), GradientStop(red, 1.0)))
        assertEquals(listOf(0.0, 0.5), half.plain.stops.map { it.at }.filter { it <= 0.5 })
        // However much there is to follow, the list has an end.
        val busy = CssGradient((0..11).map { GradientStop(if (it % 2 == 0) Colour.Black else Colour.White, it / 11.0, ease = Ease(EaseKind.CUSTOM, Bezier(1.0, 0.0, 0.0, 1.0))) })
        assertTrue(count(busy) <= 12 + 96)
        assertEquals(busy.plain.stops, busy.copy().plain.stops)
    }

    @Test
    fun aHardEdgeStaysHard() {
        val g = CssGradient(listOf(GradientStop(Colour.Black, 0.0, ease = both), GradientStop(red, 0.5), GradientStop(blue, 0.5, ease = both), GradientStop(Colour.White, 1.0)))
        assertEquals(listOf("#ff0000", "#0000ff"), g.plain.stops.filter { it.at == 0.5 }.map { Formats.Hex.write(it.colour) })
        assertPlainMatches("hard edge", g)
    }

    @Test
    fun aClearStopTakesTheColourItsGapFadesFrom() {
        val g = CssGradient(listOf(GradientStop(red, 0.0, ease = both), GradientStop(Colour.White.copy(alpha = 0.0), 0.5, ease = both), GradientStop(blue, 1.0)))
        // Red on one side of it and blue on the other, so SVG does not fade through white.
        assertEquals(listOf("#ff000000", "#0000ff00"), g.plain.stops.filter { it.at == 0.5 }.map { Formats.Hex.write(it.colour) })
    }

    @Test
    fun easedCssIsOnePlainLineOfHex() {
        val g = CssGradient(two(blue, yellow), space = Space.OKLCH, path = HuePath.LONGER)
        val css = g.css()
        assertEquals(1, css.trim().lines().size)
        assertFalse(css.contains(" in ") || css.contains("oklch") || css.contains("hue"))
        assertTrue(css.startsWith("background: linear-gradient(90deg, #0000ff 0%, "))
        assertTrue(css.endsWith(", #ffff00 100%);\n"))
        assertEquals(g.plain.stops.size, Regex("#[0-9a-f]{6}").findAll(css).count())
        assertFalse(g.namesSpace)
        assertTrue(g.cssImage() in css)
        assertFalse(g.tailwind().contains(' '))

        // See-through stops stay hex, whose eight digits browsers mix premultiplied in sRGB.
        val scrim = CssGradient(two(Colour.Black, Colour.Black.copy(alpha = 0.0)), angle = 0.0).css()
        assertTrue(scrim.startsWith("background: linear-gradient(0deg, #000000 0%, "))
        assertTrue(scrim.endsWith(", #00000000 100%);\n"))
        assertFalse(scrim.contains(" in "))
    }

    @Test
    fun easedCssKeepsColoursOutsideSrgbWithAPlainLineFirst() {
        val green = Colour(Space.DISPLAY_P3, 0.0, 1.0, 0.0)
        val g = CssGradient(two(red, green))
        val lines = g.css().trim().lines()
        assertEquals(2, lines.size)
        assertFalse(lines[0].contains("oklch") || lines[0].contains(" in "))
        assertTrue(lines[1].contains("(90deg in srgb, #ff0000 0%") && lines[1].contains("oklch("))
        assertTrue(g.namesSpace)
        assertEquals("background: ${g.cssImage()};", lines[1])
    }

    @Test
    fun theStopsReadBackFromCssDrawThePreview() {
        val g = CssGradient(two(Colour.srgb(0.1, 0.2, 0.3), yellow), space = Space.OKLAB, repeating = true, repeatSize = 0.2)
        val read = Regex("(#[0-9a-f]{6}) ([0-9.]+)%").findAll(g.cssImage()).map { m ->
            GradientStop(com.wasimaster.wmchroma.engine.parse.Parse.colour(m.groupValues[1])!!, m.groupValues[2].toDouble() / 100)
        }.toList()
        assertEquals(0.2, read.last().at, 1e-9)
        val w = 500
        val drawn = g.render(w, 1)
        for (x in 0 until w) {
            val t = ((x + 0.5) / w) % 0.2
            // A pixel on the seam between two tiles may belong to either.
            if (t < 0.0005 || t > 0.1995) continue
            assertTrue("pixel $x", levels(apart(read, t), Colour.fromArgb(drawn[x])) <= 3.0)
        }
    }

    // ---- tiles and geometry ----

    @Test
    fun aLineWritesOutTheTilesOfARepeatingGradient() {
        val g = CssGradient(listOf(GradientStop(red, 0.2, ease = both), GradientStop(blue, 0.7), GradientStop(yellow, 0.9)), repeating = true, repeatSize = 0.3)
        assertEquals(0.21, g.tile!!, 1e-12)
        for (to in listOf(1.0, g.tile!!)) {
            val line = g.line(to)
            assertEquals(0.0, line.first().at, 1e-9)
            assertEquals(to, line.last().at, 1e-9)
            assertTrue(line.zipWithNext().all { (a, b) -> b.at >= a.at - 1e-9 })
            for (i in 1 until 400) {
                val t = to * i / 400
                if (abs((t - 0.06) / 0.21 - Math.round((t - 0.06) / 0.21)) < 1e-6) continue
                assertTrue("$t of $to", levels(g.plain.colourAt(t), apart(line, t)) < 0.01)
            }
        }
        assertNull(CssGradient(two(red, blue)).tile)
        assertEquals(CssGradient(two(red, blue)).plain.stops, CssGradient(two(red, blue)).line())
        // Tiles too small to write out are sampled, so the list stays short.
        val tiny = CssGradient(listOf(GradientStop(red, 0.5, ease = both), GradientStop(blue, 0.51)), repeating = true, repeatSize = 0.05)
        assertTrue(tiny.line().size <= 1025)
    }

    @Test
    fun radiiFollowCssKeywords() {
        fun of(shape: RadialShape, size: RadialSize) = CssGradient(two(red, blue), GradientKind.RADIAL, shape = shape, size = size, cx = 0.25).radii(200.0, 100.0)
        assertEquals(50.0, of(RadialShape.CIRCLE, RadialSize.CLOSEST_SIDE).first, 1e-9)
        assertEquals(150.0, of(RadialShape.CIRCLE, RadialSize.FARTHEST_SIDE).first, 1e-9)
        assertEquals(kotlin.math.hypot(150.0, 50.0), of(RadialShape.CIRCLE, RadialSize.FARTHEST_CORNER).first, 1e-9)
        val (rx, ry) = of(RadialShape.ELLIPSE, RadialSize.FARTHEST_CORNER)
        assertEquals(150 * kotlin.math.sqrt(2.0), rx, 1e-9)
        assertEquals(50 * kotlin.math.sqrt(2.0), ry, 1e-9)
    }

    // ---- adding a stop ----

    @Test
    fun aStopAddedToAnEasedGapChangesNothing() {
        for (kind in EaseKind.entries) for (at in listOf(0.2, 0.37, 0.5)) {
            val g = CssGradient(listOf(GradientStop(red, 0.0, ease = Ease(kind)), GradientStop(blue, 0.8), GradientStop(yellow, 1.0)), space = Space.OKLAB)
            val more = g.withStop(at)
            assertEquals(4, more.stops.size)
            assertEquals(at, more.stops.last().at, 0.0)
            assertNotNull(more.stops.last().ease)
            for (i in 0..100) assertTrue("$kind at $at, $i", levels(g.colourAt(i / 100.0), more.colourAt(i / 100.0)) < 2.0)
        }
    }

    @Test
    fun aStopAddedElsewhereIsAddedAsBefore() {
        val g = CssGradient(listOf(GradientStop(blue, 1.0), GradientStop(red, 0.2, hint = 0.3)))
        assertEquals(g.stops + GradientStop(g.colourAt(0.5), 0.5), g.withStop(0.5).stops)
        assertEquals(g.stops + GradientStop(red, 0.1), g.withStop(0.1).stops)
        // Right on an eased stop, the new one takes over the gap and its easing.
        val eased = CssGradient(two(red, blue)).withStop(0.0).stops
        assertNull(eased[0].ease)
        assertEquals(both, eased[2].ease)
    }
}
