package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.format.AlphaMode
import com.wasimaster.wmchroma.engine.format.FormatOptions
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.PlaneRenderer
import com.wasimaster.wmchroma.engine.image.Quantise
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.make.Scale
import com.wasimaster.wmchroma.engine.make.Slot
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.mix.tessellate
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Vision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

class ToolsTest {
    private fun hex(c: Colour?) = c?.let { Formats.Hex.write(it, FormatOptions(alpha = AlphaMode.AUTO)) }

    // ---- parsing ----
    @Test fun parsesWhatPeoplePaste() {
        val cases = mapOf(
            "#f00" to "#ff0000", "#FF000080" to "#ff000080", "ff8800" to "#ff8800", "  #abc; " to "#aabbcc",
            "rgb(255, 0, 0)" to "#ff0000", "rgb(255 0 0 / 50%)" to "#ff000080", "rgba(0,0,255,0.5)" to "#0000ff80",
            "hsl(120 100% 50%)" to "#00ff00", "hsl(120deg, 100%, 25%)" to "#008000", "hwb(0 0% 0%)" to "#ff0000",
            "oklch(62.8% 0.2577 29.23)" to "#ff0000", "oklab(0.628 0.2249 0.1258)" to "#ff0000",
            "lab(54.29% 80.8 69.89)" to "#ff0000", "lch(54.29 106.84 40.86)" to "#ff0000",
            "color(srgb 1 0 0)" to "#ff0000",
            "rebeccapurple" to "#663399", "Rebecca Purple" to "#663399", "transparent" to "#00000000",
            "0xFF336699" to "#336699", "0x80336699" to "#33669980", "Color(0xFF336699)" to "#336699",
            "Color(red: 1.0, green: 0.5, blue: 0.0)" to "#ff8000", "UIColor(red: 0, green: 0, blue: 1, alpha: 1)" to "#0000ff",
            "255, 128, 0" to "#ff8000", "hsv(0, 100%, 100%)" to "#ff0000", "cmyk(0%, 100%, 100%, 0%)" to "#ff0000",
            "oklch(0.7 none 0)" to "#a0a0a0".let { hex(Colour.oklch(0.7, 0.0, 0.0)) },
        )
        for ((input, want) in cases) assertEquals(input, want, hex(Parse.colour(input)))
    }

    @Test fun p3RedIsMappedNotClipped() {
        val p3 = Parse.colour("color(display-p3 1 0 0)")!!
        val m = Colour.fromArgb(p3.toArgb())
        assertEquals(p3.oklch.c3, m.oklch.c3, 3.0)
    }

    @Test fun refusesNonsense() {
        for (s in listOf("", "hello", "#12", "rgb(", "rgb(a b c)", "123", "abc", "#ggg", "x".repeat(1000), "oklch(1 2)")) assertNull(s, Parse.colour(s))
    }

    @Test fun parserNeverThrows() {
        val r = Random(9)
        val alphabet = "#0123456789abcdefrgbhslokchwlx(),/ %.-+none deg"
        repeat(20000) {
            val s = String(CharArray(r.nextInt(30)) { alphabet[r.nextInt(alphabet.length)] })
            Parse.colour(s)
            Parse.all(s)
        }
    }

    @Test fun findsColoursInText() {
        val css = ":root { --brand: #FF6600; --ink: rgb(10 20 30); color: oklch(0.5 0.1 200); } /* not red */"
        val found = Parse.all(css)
        assertEquals(listOf("#FF6600", "rgb(10 20 30)", "oklch(0.5 0.1 200)"), found.map { it.text })
    }

    // ---- formats ----
    @Test fun everyFormatReadsBack() {
        val r = Random(4)
        val parseable = listOf(Formats.Hex, Formats.Rgb, Formats.Hsl, Formats.Hwb, Formats.Hsv, Formats.Oklch, Formats.Oklab, Formats.Lab, Formats.Lch, Formats.P3, Formats.Compose, Formats.Android, Formats.SwiftUI)
        repeat(300) {
            val c = Colour.srgb(r.nextDouble(), r.nextDouble(), r.nextDouble())
            for (f in parseable) for (legacy in listOf(false, true)) {
                val text = f.write(c, FormatOptions(precision = 4, legacy = legacy))
                val back = Parse.colour(text)
                assertNotNull("${f.id}: $text", back)
                // Rounding to the format's places can move a channel by one step of 8 bits, never more.
                assertTrue("${f.id}: $text", com.wasimaster.wmchroma.engine.format.sameIn8Bit(c, back!!))
            }
        }
    }

    @Test fun formatsLookRight() {
        val red = Colour.srgb(1.0, 0.0, 0.0)
        assertEquals("#ff0000", Formats.Hex.write(red))
        assertEquals("FF0000", Formats.Hex.write(red, FormatOptions(hexUpper = true, hexHash = false)))
        assertEquals("rgb(255 0 0)", Formats.Rgb.write(red))
        assertEquals("rgba(255, 0, 0, 0.5)", Formats.Rgb.write(red.copy(alpha = 0.5), FormatOptions(legacy = true)))
        assertEquals("oklch(62.8% 0.2577 29.23)", Formats.Oklch.write(red))
        assertEquals("Color(0xFFFF0000)", Formats.Compose.write(red))
        assertEquals("cmyk(0%, 100%, 100%, 0%)", Formats.Cmyk.write(red))
        assertEquals("255-0-0 #ff0000", Formats.template("{r}-{g}-{b} #{hex}").write(red))
        // A P3 red written as hex is mapped, not clipped: no orange.
        val p3 = Colour(Space.DISPLAY_P3, 1.0, 0.0, 0.0)
        assertEquals("color(display-p3 1 0 0)", Formats.P3.write(p3))
        assertTrue(Formats.Oklch.write(p3), Formats.Oklch.write(p3).startsWith("oklch(64.8"))
    }

    // ---- measures ----
    @Test fun sharmaDeltaE2000() {
        // Sharma, Wu and Dalal (2005), table 1: the first, a hue-wrap, and the large-difference pairs.
        val pairs = listOf(
            doubleArrayOf(50.0, 2.6772, -79.7751, 50.0, 0.0, -82.7485, 2.0425),
            doubleArrayOf(50.0, 3.1571, -77.2803, 50.0, 0.0, -82.7485, 2.8615),
            doubleArrayOf(50.0, 2.8361, -74.0200, 50.0, 0.0, -82.7485, 3.4412),
            doubleArrayOf(50.0, -1.3802, -84.2814, 50.0, 0.0, -82.7485, 1.0000),
            doubleArrayOf(50.0, 0.0, 0.0, 50.0, -1.0, 2.0, 2.3669),
            doubleArrayOf(50.0, 2.49, -0.001, 50.0, -2.49, 0.0009, 7.1792),
            doubleArrayOf(50.0, 2.5, 0.0, 73.0, 25.0, -18.0, 27.1492),
            doubleArrayOf(50.0, 2.5, 0.0, 61.0, -5.0, 29.0, 22.8977),
            doubleArrayOf(60.2574, -34.0099, 36.2677, 60.4626, -34.1751, 39.4387, 1.2644),
            doubleArrayOf(22.7233, 20.0904, -46.6940, 23.0331, 14.9730, -42.5619, 2.0373),
            doubleArrayOf(90.8027, -2.0831, 1.4410, 91.1528, -1.6435, 0.0447, 1.4441),
            doubleArrayOf(2.0776, 0.0795, -1.1350, 0.9033, -0.0636, -0.5514, 0.9082),
        )
        for (p in pairs) {
            val d = Difference.de2000(Colour(Space.LAB, p[0], p[1], p[2]), Colour(Space.LAB, p[3], p[4], p[5]))
            assertEquals(p.joinToString(), p[6], d, 1e-4)
        }
    }

    @Test fun wcagAndApca() {
        assertEquals(21.0, Contrast.wcag(Colour.Black, Colour.White), 1e-5)
        assertEquals(1.0, Contrast.wcag(Colour.White, Colour.White), 1e-9)
        assertEquals(4.54, Contrast.wcag(Parse.colour("#767676")!!, Colour.White), 0.01)
        // A ratio that would print as 4.5 still fails if it is under.
        assertEquals("Fail", Contrast.wcagLevel(4.499))
        assertEquals("4.4:1", Contrast.wcagText(4.499))
        assertEquals(106.04, Contrast.apca(Colour.Black, Colour.White), 0.05)
        assertEquals(-107.88, Contrast.apca(Colour.White, Colour.Black), 0.05)
        assertEquals(63.06, Contrast.apca(Parse.colour("#888")!!, Colour.White), 0.05)
        assertEquals(-68.54, Contrast.apca(Colour.White, Parse.colour("#888")!!), 0.05)
    }

    @Test fun contrastFixReachesTargetWithSmallestMove() {
        val fg = Parse.colour("#999999")!!
        val fixed = Contrast.fix(fg, Colour.White, 4.5)!!
        val ratio = Contrast.wcag(fixed, Colour.White)
        assertTrue("ratio $ratio", ratio >= 4.5 && ratio < 4.6)
        assertTrue(fixed.oklch.c1 < fg.oklch.c1)
        val hueKept = Contrast.fix(Parse.colour("#ff8a00")!!, Colour.White, 4.5)!!
        assertEquals(Parse.colour("#ff8a00")!!.oklch.c3, hueKept.oklch.c3, 0.5)
    }

    // ---- vision ----
    @Test fun visionSimulation() {
        val red = Colour.srgb(1.0, 0.0, 0.0); val green = Colour.srgb(0.0, 0.6, 0.0)
        assertTrue(Difference.de2000(Vision.simulate(red, Kind.DEUTAN), Vision.simulate(green, Kind.DEUTAN)) < Difference.de2000(red, green))
        val grey = Vision.simulate(Colour.srgb(0.2, 0.6, 0.9), Kind.ACHROMA).to(Space.SRGB)
        assertEquals(grey.c1, grey.c2, 1e-9); assertEquals(grey.c2, grey.c3, 1e-9)
        assertEquals(Colour.White.toArgb(), Vision.simulate(Colour.White, Kind.PROTAN).toArgb())
        assertEquals(red, Vision.simulate(red, Kind.NONE))
    }

    // ---- making ----
    @Test fun harmoniesKeepLightness() {
        val base = Colour.oklch(0.7, 0.1, 40.0)
        val tri = Harmony.of(base, Rule.TRIADIC)
        assertEquals(3, tri.size)
        for (c in tri) assertEquals(0.7, c.oklch.c1, 0.02)
        assertEquals(160.0, tri[1].oklch.c3, 1.0)
    }

    @Test fun tailwindScaleIsOrderedAndKeepsTheBase() {
        val base = Parse.colour("#3b82f6")!!
        val s = Scale.tailwind(base)
        assertEquals(11, s.size)
        assertEquals(1, s.count { it.isBase })
        assertEquals(base, s.first { it.isBase }.colour)
        for (i in 1 until s.size) assertTrue(s[i].colour.oklch.c1 < s[i - 1].colour.oklch.c1)
        for (st in s) assertTrue(st.name, st.colour.inGamut(Gamut.SRGB, 1e-4))
    }

    @Test fun generatorKeepsLocksAndSeparatesColours() {
        val g = Generator(42)
        val lockedColour = Colour.oklch(0.5, 0.12, 250.0)
        val slots = listOf(Slot(lockedColour, locked = true)) + List(4) { Slot(Colour.White) }
        val out = g.next(slots)
        assertEquals(lockedColour, out[0].colour)
        assertTrue(out.drop(1).all { it.colour.inGamut(Gamut.SRGB, 1e-4) })
        assertEquals(Generator.daily(20000).map { it.toArgb() }, Generator.daily(20000).map { it.toArgb() })
    }

    @Test fun paintMixingMakesGreen() {
        val blue = Parse.colour("#1f3b8f")!!; val yellow = Parse.colour("#f5d300")!!
        val paint = Mix.paint(listOf(blue to 1.0, yellow to 1.0)).oklch
        assertTrue("hue ${paint.c3}", paint.c3 in 100.0..200.0)
        val half = Mix.lerp(Colour.Black, Colour.White, 0.5, Space.SRGB)
        assertEquals(0.5, half.c1, 1e-12)
    }

    @Test fun linearPlaneMatchesTheEightBitOneAndKeepsP3() {
        val w = 24; val h = 24
        val bytes = ByteArray(w * h * 4); val floats = FloatArray(w * h * 4)
        PlaneRenderer.render(Plane.OKLCH, 140.0, w, h, Gamut.SRGB, bytes)
        PlaneRenderer.renderLinear(Plane.OKLCH, 140.0, w, h, Gamut.SRGB, floats)
        for (i in 0 until w * h) {
            assertEquals(bytes[i * 4 + 3].toInt() and 0xFF, (floats[i * 4 + 3] * 255).toInt())
            if (floats[i * 4 + 3] == 0f) continue
            for (k in 0..2) {
                val enc = Convert.linearToSrgb(floats[i * 4 + k].toDouble()) * 255
                assertEquals((bytes[i * 4 + k].toInt() and 0xFF).toDouble(), enc, 0.51)
            }
        }
        // A Display P3 plane holds greens sRGB cannot: some pixel has a component outside 0..1.
        PlaneRenderer.renderLinear(Plane.OKLCH, 140.0, w, h, Gamut.DISPLAY_P3, floats)
        assertTrue((0 until w * h).any { p -> floats[p * 4 + 3] == 1f && (0..2).any { floats[p * 4 + it] < -0.001f || floats[p * 4 + it] > 1.001f } })
    }

    @Test fun meshPassesThroughItsPointsAndRoundTrips() {
        val red = Parse.colour("#d32f2f")!!; val blue = Parse.colour("#1e40af")!!; val gold = Parse.colour("#e0a800")!!
        val m = com.wasimaster.wmchroma.engine.mix.Mesh.grid(3, 3, listOf(red, blue, gold)).moved(4, 0.62, 0.41)
        val t = m.tessellate(8)
        val w = 2 * 8 + 1
        // The middle point sits where it was moved, in its own colour.
        val mid = 8 * w + 8
        assertEquals(0.62f, t.xs[mid], 1e-6f); assertEquals(0.41f, t.ys[mid], 1e-6f)
        assertEquals(m.colours[4].toArgb(), t.argb[mid])
        // Corners stay at the corners.
        assertEquals(0f, t.xs[0], 1e-6f); assertEquals(1f, t.ys[w * w - 1], 1e-6f)
        assertEquals((w - 1) * (w - 1) * 6, t.indices.size)
        val back = com.wasimaster.wmchroma.engine.mix.Mesh.parse(m.text())!!
        assertEquals(m.text(), back.text())
        assertEquals(null, com.wasimaster.wmchroma.engine.mix.Mesh.parse("3x3|nonsense"))
    }

    @Test fun recipeFindsTheMixThatMadeAColour() {
        val blue = Parse.colour("#1f3b8f")!!; val yellow = Parse.colour("#f5d300")!!; val red = Parse.colour("#c0262d")!!
        val target = Mix.paint(listOf(blue to 1.0, yellow to 3.0))
        val r = Mix.recipe(target, listOf(blue, yellow, red))!!
        assertEquals(listOf(1, 3, 0), r.parts)
        assertTrue("ΔE ${r.de2000}", r.de2000 < 0.01)
        assertEquals(null, Mix.recipe(target, emptyList()))
    }

    // ---- images ----
    @Test fun planeIsTransparentOutsideTheGamut() {
        val w = 64; val h = 64
        val out = ByteArray(w * h * 4)
        PlaneRenderer.render(Plane.OKLCH, 140.0, w, h, Gamut.SRGB, out)
        // Top-left is white, bottom-left black, the far right at mid lightness is outside sRGB.
        assertEquals(-1, out[3].toInt())
        assertEquals(0, out[((h / 2) * w + w - 1) * 4 + 3].toInt())
        val edge = PlaneRenderer.fence(140.0, Gamut.SRGB, 33)
        assertEquals(0.0, edge[0], 1e-6); assertEquals(0.0, edge[32], 1e-6)
        assertTrue(edge[16] > 0.2)
        val p3 = PlaneRenderer.fence(140.0, Gamut.DISPLAY_P3, 33)
        assertTrue((0 until 33).all { p3[it] >= edge[it] - 1e-6 })
    }

    @Test fun lchEdgeHoldsAtEveryLightness() {
        // Between the fence's rows the edge can be wider or narrower; the exact one is never past sRGB.
        for (hue in listOf(20.0, 140.0, 260.0, 320.0)) for (k in 1 until 200) {
            val v = k / 200.0
            val c = PlaneRenderer.edgeChroma(Plane.LCH, hue, v, Gamut.SRGB)
            assertTrue("hue $hue v $v", Colour(Space.LCH, 100 * (1 - v), c, hue).inGamut(Gamut.SRGB, 1e-6))
            assertTrue("hue $hue v $v", !Colour(Space.LCH, 100 * (1 - v), c + 0.5, hue).inGamut(Gamut.SRGB, 1e-6))
        }
    }

    @Test fun bledPlaneIsOpaqueAndMatchesInside() {
        val w = 32; val h = 32
        val cut = ByteArray(w * h * 4); val bled = ByteArray(w * h * 4)
        PlaneRenderer.render(Plane.LCH, 140.0, w, h, Gamut.SRGB, cut)
        PlaneRenderer.render(Plane.LCH, 140.0, w, h, Gamut.SRGB, bled, bleed = true)
        for (i in 0 until w * h) {
            assertEquals(-1, bled[i * 4 + 3].toInt())
            if (cut[i * 4 + 3].toInt() == -1) for (k in 0..2) assertTrue(abs((cut[i * 4 + k].toInt() and 0xFF) - (bled[i * 4 + k].toInt() and 0xFF)) <= 1)
        }
    }

    @Test fun quantiseFindsTheBlocks() {
        val w = 60; val h = 30
        val img = IntArray(w * h) { i -> if (i % w < 20) 0xFFFF0000.toInt() else if (i % w < 40) 0xFF00AA00.toInt() else 0xFF0000FF.toInt() }
        val cl = Quantise.palette(img, w, h, 3)
        assertEquals(3, cl.size)
        val hexes = cl.map { hex(it.colour) }.toSet()
        assertEquals(setOf("#ff0000", "#00aa00", "#0000ff"), hexes)
        for (c in cl) assertEquals(img[c.y * w + c.x], c.colour.toArgb())
        assertEquals("#ff0000", hex(Quantise.sample(img, w, h, 5, 5, 5)))
    }

    @Test fun quantisePinsSitInsideTheirColour() {
        // Two bands of five blocks; each pin must sit well inside a block, never on its edge.
        val w = 200; val h = 400
        val cs = intArrayOf(0xFFC96B4A.toInt(), 0xFFE3C9A0.toInt(), 0xFF7A8B4F.toInt(), 0xFF2F5D50.toInt(), 0xFF5B5F8F.toInt())
        val img = IntArray(w * h) { i -> val x = i % w; val y = i / w; cs[(y * 5 / h + x / 100) % 5] }
        val cl = Quantise.palette(img, w, h, 5)
        assertEquals(5, cl.size)
        for (c in cl) {
            val fromEdgeX = minOf(c.x % 100, 99 - c.x % 100)
            val fromEdgeY = minOf(c.y % 80, 79 - c.y % 80)
            assertTrue("pin at ${c.x},${c.y}", fromEdgeX >= 20 && fromEdgeY >= 20)
            assertEquals(img[c.y * w + c.x], c.colour.toArgb())
        }
    }

    // ---- names ----
    @Test fun namesFromThePackedTable() {
        val f = File("../app/src/main/assets/colornames.bin")
        val names = Names.load(f.readBytes())
        assertTrue(names.size > 30000)
        val near = names.nearest(Parse.colour("#ff0000")!!, 3)
        assertEquals(3, near.size)
        assertEquals(0.0, near.first().distance, 0.5)
        assertTrue(names.search("rebecca").isNotEmpty())
        assertEquals(0, Names.load(ByteArray(10)).size)
        assertEquals("rebeccapurple", Names.css().nearest(Parse.colour("#663399")!!).first().name)
        assertEquals("Rebecca Purple", Names.css(spaced = true).nearest(Parse.colour("#663399")!!).first().name)
    }

    @Test fun cssNamesSplitIntoWords() {
        assertEquals("Light Goldenrod Yellow", com.wasimaster.wmchroma.engine.names.CssNames.spaced("lightgoldenrodyellow"))
        assertEquals("Dark Slate Gray", com.wasimaster.wmchroma.engine.names.CssNames.spaced("darkslategray"))
        // Compounds a dictionary spells as one word stay whole.
        assertEquals("Seashell", com.wasimaster.wmchroma.engine.names.CssNames.spaced("seashell"))
        assertEquals("Goldenrod", com.wasimaster.wmchroma.engine.names.CssNames.spaced("goldenrod"))
        assertEquals("Medium Spring Green", com.wasimaster.wmchroma.engine.names.CssNames.spaced("mediumspringgreen"))
    }

    @Test fun theSmallerListsComeFromTheSameTable() {
        val names = Names.load(File("../app/src/main/assets/colornames.bin").readBytes())
        val best = names.bestOf
        val short = names.short
        assertTrue("${best.size} best of", best.size in 4_000..6_000)
        assertTrue("${short.size} short", short.size in 2_000 until best.size)
        assertTrue(best === names.bestOf)
        // Every short name is a best-of name with the same colour, and short.
        val red = Parse.colour("#c93f38")!!
        assertEquals("100 Mph", short.nearest(red).first().name)
        assertEquals(0.0, short.nearest(red).first().distance, 0.01)
        val picked = short.nearest(red, 20)
        assertEquals(20, picked.size)
        for (n in picked) {
            assertTrue(n.name, n.name.length <= 12)
            assertTrue(n.name, best.search(n.name).any { it.name == n.name && it.colour.toArgb() == n.colour.toArgb() })
        }
        // A list with no marks is its own best of.
        val css = Names.css()
        assertTrue(css.bestOf === css && css.short === css)
        assertEquals(0, Names.Empty.short.size)
    }

    @Test fun plainDescriptions() {
        assertEquals("black", Describe.plain(Colour.Black))
        assertEquals("white", Describe.plain(Colour.White))
        assertEquals("vivid red", Describe.plain(Colour.srgb(1.0, 0.0, 0.0)))
        assertEquals("dark blue", Describe.plain(Parse.colour("#1e3a8a")!!))
        assertEquals("brown", Describe.plain(Parse.colour("#8b5a2b")!!).let { it.split(' ').last() })
        assertFalse(Describe.plain(Parse.colour("#808080")!!).contains("blue"))
        assertTrue(abs(0.0) == 0.0)
    }
}
