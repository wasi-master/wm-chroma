package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.mix.CssGradient
import com.wasimaster.wmchroma.engine.mix.GradientKind
import com.wasimaster.wmchroma.engine.mix.GradientStop
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.mix.RadialShape
import com.wasimaster.wmchroma.engine.mix.RadialSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CssGradientTest {
    private val red = Colour.srgb(1.0, 0.0, 0.0)
    private val blue = Colour.srgb(0.0, 0.0, 1.0)
    private val two = listOf(GradientStop(red, 0.0), GradientStop(blue, 1.0))

    @Test
    fun plainHexGradientIsOneLegacyLine() {
        val g = CssGradient(two)
        assertEquals("background: linear-gradient(90deg, #ff0000 0%, #0000ff 100%);\n", g.css())
        assertFalse(g.namesSpace)
    }

    @Test
    fun namedSpaceComesWithAFallbackFirst() {
        val css = CssGradient(two, space = Space.OKLCH).css()
        val lines = css.trim().lines()
        assertEquals(2, lines.size)
        assertFalse(lines[0].contains(" in "))
        assertTrue(lines[1].contains("linear-gradient(90deg in oklch, #ff0000 0%"))
    }

    @Test
    fun linearFollowsCssAngles() {
        val right = CssGradient(two, angle = 90.0)
        assertEquals(0.0, right.positionAt(0.0, 50.0, 200.0, 100.0), 1e-9)
        assertEquals(1.0, right.positionAt(200.0, 50.0, 200.0, 100.0), 1e-9)
        val down = CssGradient(two, angle = 180.0)
        assertEquals(0.0, down.positionAt(100.0, 0.0, 200.0, 100.0), 1e-9)
        assertEquals(1.0, down.positionAt(100.0, 100.0, 200.0, 100.0), 1e-9)
        // At 45deg the gradient line is long enough that the corners land on 0 and 1.
        val diag = CssGradient(two, angle = 45.0)
        assertEquals(0.0, diag.positionAt(0.0, 100.0, 200.0, 100.0), 1e-9)
        assertEquals(1.0, diag.positionAt(200.0, 0.0, 200.0, 100.0), 1e-9)
    }

    @Test
    fun conicStartsAtTheTopAndTurnsClockwise() {
        val g = CssGradient(two, kind = GradientKind.CONIC, angle = 0.0)
        assertEquals(0.25, g.positionAt(100.0, 50.0, 100.0, 100.0), 1e-9)
        assertEquals(0.5, g.positionAt(50.0, 100.0, 100.0, 100.0), 1e-9)
        assertTrue(g.css().contains("conic-gradient(from 0deg at 50% 50%, "))
    }

    @Test
    fun radialFarthestCornerReachesTheCorners() {
        val circle = CssGradient(two, kind = GradientKind.RADIAL, shape = RadialShape.CIRCLE, size = RadialSize.FARTHEST_CORNER)
        assertEquals(1.0, circle.positionAt(0.0, 0.0, 100.0, 60.0), 1e-9)
        val side = CssGradient(two, kind = GradientKind.RADIAL, shape = RadialShape.ELLIPSE, size = RadialSize.CLOSEST_SIDE)
        assertEquals(1.0, side.positionAt(100.0, 30.0, 100.0, 60.0), 1e-9)
        assertEquals(1.0, side.positionAt(50.0, 0.0, 100.0, 60.0), 1e-9)
    }

    @Test
    fun aHintMovesTheHalfwayPoint() {
        val g = CssGradient(listOf(GradientStop(red, 0.0, hint = 0.25), GradientStop(blue, 1.0)))
        val half = Mix.lerp(red, blue, 0.5, Space.SRGB)
        assertEquals(Formats.Hex.write(half), Formats.Hex.write(g.colourAt(0.25)))
        assertTrue(g.css().contains("#ff0000 0%, 25%, #0000ff 100%"))
    }

    @Test
    fun repeatingTilesItsStops() {
        val g = CssGradient(two, repeating = true, repeatSize = 0.25)
        assertEquals(Formats.Hex.write(g.colourAt(0.1)), Formats.Hex.write(g.colourAt(0.35)))
        assertTrue(g.css().startsWith("background: repeating-linear-gradient(90deg, #ff0000 0%, #0000ff 25%)"))
    }

    @Test
    fun aStopOutsideSrgbNamesSrgbSoTheMixStaysTheSame() {
        val p3 = Colour(Space.DISPLAY_P3, 0.0, 1.0, 0.0)
        val g = CssGradient(listOf(GradientStop(red, 0.0), GradientStop(p3, 1.0)))
        assertTrue(g.namesSpace)
        assertTrue(g.cssImage().contains(" in srgb, ") && g.cssImage().contains("oklch("))
    }

    @Test
    fun meshShuffleLeavesNoColourOnItsPoint() {
        val cs = listOf(red, blue, Colour.White, Colour.Black, Colour.srgb(0.0, 1.0, 0.0), Colour.srgb(1.0, 1.0, 0.0), Colour.srgb(0.0, 1.0, 1.0), Colour.srgb(1.0, 0.0, 1.0), Colour.srgb(0.5, 0.5, 0.5))
        val m = com.wasimaster.wmchroma.engine.mix.Mesh.grid(3, 3, cs)
        repeat(20) { seed ->
            val s = m.shuffled(kotlin.random.Random(seed))
            for (i in 0 until m.size) assertFalse(Formats.Hex.write(s.colours[i]) == Formats.Hex.write(m.colours[i]))
            assertEquals(m.colours.map { Formats.Hex.write(it) }.sorted(), s.colours.map { Formats.Hex.write(it) }.sorted())
        }
    }
}
