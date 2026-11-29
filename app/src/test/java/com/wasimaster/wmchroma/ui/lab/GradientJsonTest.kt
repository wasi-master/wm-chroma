package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.mix.Bezier
import com.wasimaster.wmchroma.engine.mix.CssGradient
import com.wasimaster.wmchroma.engine.mix.Ease
import com.wasimaster.wmchroma.engine.mix.EaseKind
import com.wasimaster.wmchroma.engine.mix.GradientKind
import com.wasimaster.wmchroma.engine.mix.GradientStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Saved gradients: those from before easing open as they were, and are still written the same. */
class GradientJsonTest {
    private val red = Colour.srgb(1.0, 0.0, 0.0)
    private val blue = Colour.srgb(0.0, 0.0, 1.0)

    /** As the store has kept gradients since every CSS setting was there. */
    private val kept = """{"kind":"LINEAR","repeating":false,"repeatSize":0.25,"angle":90,"shape":"ELLIPSE","size":"FARTHEST_CORNER","cx":0.5,"cy":0.5,""" +
        """"space":"srgb","path":"SHORTER","stops":[{"c":{"space":"srgb","c":[1,0,0],"a":1},"at":0,"hint":0.3},{"c":{"space":"srgb","c":[0,0,1],"a":1},"at":1,"hint":null}]}"""

    @Test fun aGradientFromBeforeEasingOpensAndIsWrittenAsItWas() {
        val g = parseGradient(kept)!!
        assertEquals(CssGradient(listOf(GradientStop(red, 0.0, hint = 0.3), GradientStop(blue, 1.0))), g)
        assertFalse(g.eased)
        assertEquals(kept, gradientJson(g))
        assertEquals("background: linear-gradient(90deg, #ff0000 0%, 30%, #0000ff 100%);\n", g.css())
    }

    @Test fun theOldestFormStillOpens() {
        val g = parseGradient("""{"type":"radial","stops":[{"c":{"space":"srgb","c":[1,0,0],"a":1},"at":0},{"c":{"space":"srgb","c":[0,0,1],"a":1},"at":1}]}""")!!
        assertEquals(GradientKind.RADIAL, g.kind)
        assertEquals(Space.OKLCH, g.space)
        assertTrue(g.stops.all { it.ease == null && it.hint == null })
        assertNull(parseGradient("""{"stops":[]}"""))
        assertNull(parseGradient("not a gradient"))
    }

    @Test fun easingReadsBack() {
        val eases = listOf<Ease?>(null) + EaseKind.entries.map { Ease(it) } + Ease(EaseKind.CUSTOM, Bezier(0.1, 0.725, 1.0, 0.0)) + Ease(EaseKind.CUSTOM, EaseKind.IN.curve)
        for (ease in eases) {
            val g = CssGradient(listOf(GradientStop(red, 0.0, hint = 0.3, ease = ease), GradientStop(blue, 1.0)))
            assertEquals(g, parseGradient(gradientJson(g)))
        }
    }

    @Test fun anythingThatIsNotAnEasingIsNone() {
        for (ease in listOf("null", "7", "true", "{}", "\"bouncy\"", "\"custom\"", "[0,0,1]", "[0,0,1,1.5]", "[0,0,1,\"1\"]")) {
            val g = parseGradient(kept.replace("\"hint\":0.3", "\"hint\":0.3,\"ease\":$ease"))!!
            assertNull(ease, g.stops[0].ease)
            assertEquals(0.3, g.stops[0].hint!!, 0.0)
        }
    }

    @Test fun codeWithoutEasingIsSampledAsBefore() {
        val g = parseGradient(kept)!!
        val compose = gradientCompose(g)
        assertEquals(16, Regex("""f to Color\(0x""").findAll(compose).count())
        assertTrue(compose.startsWith("val stops = arrayOf(\n    0.000f to Color(0xFFFF0000),\n    0.067f to Color("))
        assertTrue(compose.contains("Brush.linearGradient(*stops, start = center - d, end = center + d)"))
        val svg = gradientSvg(g)
        assertEquals(16, Regex("<stop ").findAll(svg).count())
        assertTrue(svg.contains("""x1="0" y1="540" x2="1080" y2="540">""") && svg.contains("""<stop offset="6.7%" stop-color=""""))
        assertTrue(gradientCompose(g.copy(kind = GradientKind.RADIAL)).contains("radius = maxOf(size.width, size.height) * 0.75f)"))
        assertTrue(gradientSvg(g.copy(kind = GradientKind.RADIAL)).contains("""cx="540" cy="540" r="810">"""))
    }

    @Test fun easedCodeIsWrittenFromTheSameStopsAsTheCss() {
        val scrim = CssGradient(listOf(GradientStop(Colour.Black, 0.0, ease = Ease(EaseKind.IN_OUT)), GradientStop(Colour.Black.copy(alpha = 0.0), 1.0)), angle = 0.0)
        val n = scrim.plain.stops.size
        assertEquals(n, Regex("#000000").findAll(scrim.css()).count())
        assertEquals(n, Regex("""f to Color\(0x[0-9A-F]{2}000000\)""").findAll(gradientCompose(scrim)).count())
        val svg = gradientSvg(scrim)
        assertEquals(n, Regex("""stop-color="#000000"""").findAll(svg).count())
        assertTrue(svg.contains("""stop-color="#000000" stop-opacity="0"/>"""))
        // A repeating one is a single tile, repeated by the brush; a sweep cannot repeat, so its tiles are written out.
        val tiles = scrim.copy(repeating = true, repeatSize = 0.25)
        assertTrue(gradientCompose(tiles).contains("end = center - d + d * 0.5f, tileMode = TileMode.Repeated)"))
        assertTrue(gradientSvg(tiles).contains("""spreadMethod="repeat""""))
        assertTrue(gradientCompose(tiles.copy(kind = GradientKind.RADIAL)).contains("radius = rx * 0.25f, tileMode = TileMode.Repeated)"))
        assertFalse(gradientCompose(tiles.copy(kind = GradientKind.CONIC)).contains("TileMode"))
        assertTrue(Regex("f to Color").findAll(gradientCompose(tiles.copy(kind = GradientKind.CONIC))).count() >= 4 * n - 8)
    }
}
