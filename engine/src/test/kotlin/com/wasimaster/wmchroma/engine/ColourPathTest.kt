package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.make.Anchor
import com.wasimaster.wmchroma.engine.make.ColourPath
import com.wasimaster.wmchroma.engine.make.Ramp
import com.wasimaster.wmchroma.engine.make.RampOrder
import com.wasimaster.wmchroma.engine.make.Slot
import com.wasimaster.wmchroma.engine.mix.EaseKind
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColourPathTest {
    private val free = Slot(Colour.White)

    private fun lightness(slots: List<Slot>) = slots.map { it.colour.oklch.c1 }

    private fun assertInOrder(name: String, ls: List<Double>, order: RampOrder) {
        val steps = ls.zipWithNext { a, b -> b - a }
        val middle = ls.size / 2
        val right = when (order) {
            RampOrder.RISING -> steps.all { it > 0 }
            RampOrder.FALLING -> steps.all { it < 0 }
            RampOrder.DARK_MIDDLE -> steps.take(middle).all { it < 0 } && steps.drop(middle).all { it > 0 }
            RampOrder.LIGHT_MIDDLE -> steps.take(middle).all { it > 0 } && steps.drop(middle).all { it < 0 }
        }
        assertTrue("$name, $order: $ls", right)
    }

    // ---- ramps ----

    @Test
    fun lightnessRunsInTheOrderAskedForWhateverIsLocked() {
        for (order in RampOrder.entries) for (n in 2..8) {
            assertInOrder("$n free", Ramp.lightness(List(n) { null }, order), order)
            for (at in 0 until n) for (l in listOf(0.05, 0.3, 0.5, 0.7, 0.97)) {
                val ls = Ramp.lightness(List(n) { if (it == at) l else null }, order)
                assertEquals(l, ls[at], 0.0)
                assertInOrder("$n with $l locked at $at", ls, order)
                assertTrue(ls.all { it in 0.0..1.0 })
            }
        }
    }

    @Test
    fun freePlacesGoBetweenLockedOnes() {
        val ls = Ramp.lightness(listOf(null, 0.4, null, null, 0.7), RampOrder.RISING)
        assertEquals(0.5, ls[2], 1e-9)
        assertEquals(0.6, ls[3], 1e-9)
        assertTrue(ls[0] < 0.4)
        // Locked colours out of order stay so, with the rest still between them.
        assertEquals(listOf(0.8, 0.5, 0.2), Ramp.lightness(listOf(0.8, null, 0.2), RampOrder.RISING).map { Math.round(it * 1e9) / 1e9 })
        assertEquals(emptyList<Double>(), Ramp.lightness(emptyList(), RampOrder.RISING))
        assertEquals(1, Ramp.lightness(listOf(null), RampOrder.DARK_MIDDLE).size)
    }

    @Test
    fun rampsAreInOrderInSrgbAndTheSameForTheSameSeed() {
        for (seed in 0..40) for (order in RampOrder.entries) for (variety in listOf(0.0, 0.5, 1.0)) {
            val made = Ramp.next(List(2 + seed % 7) { free }, order, variety, Random(seed))
            assertEquals(made, Ramp.next(List(2 + seed % 7) { free }, order, variety, Random(seed)))
            assertInOrder("seed $seed", lightness(made), order)
            assertTrue(made.all { it.colour.isValid && it.colour.inGamut(Gamut.SRGB) })
            assertEquals("seed $seed repeats a colour", made.size, made.map { it.colour.toArgb() }.distinct().size)
        }
        assertNotEquals(Ramp.next(List(5) { free }, RampOrder.RISING, 0.5, Random(1)), Ramp.next(List(5) { free }, RampOrder.RISING, 0.5, Random(2)))
    }

    @Test
    fun rampsKeepLockedColoursAndStartOnTheirHue() {
        val kept = Slot(Colour.oklch(0.6, 0.1, 200.0), locked = true)
        for (seed in 0..20) for (at in 0 until 5) {
            val made = Ramp.next(List(5) { if (it == at) kept else free }, RampOrder.RISING, 0.5, Random(seed))
            assertEquals(kept, made[at])
            assertTrue(made.filterIndexed { i, _ -> i != at }.none { it.locked })
            assertInOrder("locked at $at", lightness(made), RampOrder.RISING)
        }
        // With nothing locked it starts on the hue given.
        assertEquals(80.0, Ramp.next(List(4) { free }, RampOrder.FALLING, 0.0, Random(3), hue = 80.0).first().colour.c3, 1e-9)
        // A locked grey has no hue, which must not spread.
        assertTrue(Ramp.next(listOf(Slot(Colour.Black, locked = true), free, free), RampOrder.RISING, 1.0, Random(4)).all { it.colour.isValid })
    }

    @Test
    fun oneMoreStepLeavesTheOthersAlone() {
        for (order in RampOrder.entries) for (seed in 0..10) {
            val before = Ramp.next(List(5) { free }, order, 0.5, Random(seed))
            val after = Ramp.oneMore(before)
            assertEquals(6, after.size)
            val added = after.single { it !in before }
            assertEquals(before, after - added)
            assertTrue(added.colour.isValid && added.colour.inGamut(Gamut.SRGB))
            val i = after.indexOf(added)
            val ls = lightness(after)
            assertTrue(ls[i] > minOf(ls[i - 1], ls[i + 1]) && ls[i] < maxOf(ls[i - 1], ls[i + 1]))
        }
    }

    // ---- paths ----

    @Test
    fun anchorsGoToTheDiscAndBack() {
        assertEquals(0.5, Anchor(0.0, 0.5).x, 1e-12)
        assertEquals(0.5, Anchor(90.0, 0.5).y, 1e-12)
        for (hue in 0 until 360 step 15) {
            val a = Anchor(hue.toDouble(), 0.7)
            val b = Anchor.at(a.x, a.y)
            assertEquals(0.0, abs((b.hue - hue + 540) % 360 - 180), 1e-9)
            assertEquals(0.7, b.light, 1e-12)
        }
        // Past the rim is brought in along its angle; the centre keeps the hue it came with.
        assertEquals(1.0, Anchor.at(3.0, 3.0).light, 0.0)
        assertEquals(45.0, Anchor.at(3.0, 3.0).hue, 1e-9)
        assertEquals(Anchor(123.0, 0.0), Anchor.at(0.0, 0.0, 123.0))
    }

    @Test
    fun coloursAreSpacedEvenlyAlongTheWholePath() {
        val path = ColourPath(listOf(Anchor(0.0, 0.3), Anchor(0.0, 0.9), Anchor(60.0, 0.9)))
        val points = path.points(7)
        assertEquals(path.anchors.first(), points.first())
        assertEquals(path.anchors.last(), points.last())
        // Legs of 0.6 and 0.9, so six steps of a quarter, measured along the bend.
        fun along(p: Anchor): Double {
            val corner = path.anchors[1]
            return if (abs(p.y) < 1e-9) p.x - 0.3 else 0.6 + hypot(p.x - corner.x, p.y - corner.y)
        }
        points.forEachIndexed { i, p -> assertEquals("point $i", i * 0.25, along(p), 1e-9) }
        // The straight leg between two hues at one lightness dips towards the centre.
        assertEquals(30.0, path.pointAt((0.6 + 0.45) / 1.5).hue, 1e-9)
        assertEquals(0.9 * kotlin.math.sqrt(3.0) / 2, path.pointAt((0.6 + 0.45) / 1.5).light, 1e-9)
    }

    @Test
    fun easingBunchesColoursWhereItIsSlow() {
        val line = listOf(Anchor(0.0, 0.2), Anchor(0.0, 1.0))
        fun lights(ease: EaseKind?) = ColourPath(line, ease = ease).points(5).map { it.light }
        assertEquals(0.4, lights(null)[1], 1e-9)
        assertTrue(lights(EaseKind.IN)[1] < 0.4)
        assertTrue(lights(EaseKind.OUT)[1] > 0.4)
        assertEquals(0.2 + 0.8 * EaseKind.IN_OUT.curve.at(0.25), lights(EaseKind.IN_OUT)[1], 1e-9)
        for (ease in listOf<EaseKind?>(null) + EaseKind.entries) {
            assertEquals(0.2, lights(ease).first(), 0.0)
            assertEquals(1.0, lights(ease).last(), 0.0)
        }
    }

    @Test
    fun coloursFitSrgbAndGiveUpOnlyChroma() {
        val r = Random(7)
        repeat(200) {
            val path = ColourPath(List(2 + it % 3) { Anchor(r.nextDouble(360.0), r.nextDouble()) }, r.nextDouble(ColourPath.MAX_CHROMA))
            val points = path.points(8)
            path.colours(8).forEachIndexed { i, c ->
                assertTrue("$c", c.isValid && c.inGamut(Gamut.SRGB))
                assertEquals(points[i].light, c.c1, 0.0)
                assertEquals(points[i].hue, c.c3, 0.0)
                assertTrue(c.c2 <= path.chroma)
            }
            assertEquals(path.colours(8), path.copy().colours(8))
        }
        // Where there is room, the chroma is the one asked for.
        assertEquals(0.05, ColourPath(listOf(Anchor(30.0, 0.6), Anchor(40.0, 0.6)), 0.05).colours(2)[0].c2, 1e-6)
        // The very middle is black and the rim white, whatever the chroma.
        assertEquals(listOf("#000000", "#ffffff"), ColourPath(listOf(Anchor(10.0, 0.0), Anchor(200.0, 1.0)), 0.3).colours(2).map { com.wasimaster.wmchroma.engine.format.Formats.Hex.write(it) })
    }

    @Test
    fun awkwardPathsStillGiveColours() {
        val spot = Anchor(50.0, 0.5)
        assertEquals(List(4) { spot }, ColourPath(listOf(spot, spot)).points(4))
        assertEquals(1, ColourPath(listOf(spot, Anchor(0.0, 0.9))).colours(1).size)
        // Two of three anchors in one place: the empty leg is passed over.
        assertEquals(listOf(0.5, 0.7, 0.9), ColourPath(listOf(spot, spot, Anchor(50.0, 0.9))).points(3).map { Math.round(it.light * 1e9) / 1e9 })
        // Straight across through the centre, which has no hue of its own.
        assertTrue(ColourPath(listOf(Anchor(0.0, 0.5), Anchor(180.0, 0.5))).colours(5).all { it.isValid && it.inGamut(Gamut.SRGB) })
    }

    @Test
    fun lockedSlotsAreKept() {
        val kept = Slot(Colour.srgb(0.2, 0.4, 0.6), locked = true)
        val path = ColourPath.around(200.0)
        val made = path.fill(listOf(free, kept, free))
        assertEquals(kept, made[1])
        assertEquals(listOf(path.colours(3)[0], path.colours(3)[2]), listOf(made[0].colour, made[2].colour))
        assertTrue(!made[0].locked && !made[2].locked)
    }

    @Test
    fun addingAnAnchorLeavesThePathWhereItWas() {
        val path = ColourPath(listOf(Anchor(20.0, 0.3), Anchor(100.0, 0.8)), ease = EaseKind.IN)
        val (three, at) = path.oneMore()
        assertEquals(1, at)
        val (four, _) = three.oneMore()
        assertEquals(4, four.anchors.size)
        assertEquals(four, four.oneMore().first)
        for (i in 0..10) {
            val a = path.pointAt(i / 10.0); val b = four.pointAt(i / 10.0)
            assertEquals(a.x, b.x, 1e-9)
            assertEquals(a.y, b.y, 1e-9)
        }
        assertEquals(path, three.without(1))
        assertEquals(path, path.without(0))
        assertEquals(Anchor(5.0, 0.5), path.moved(1, Anchor(5.0, 0.5)).anchors[1])
    }

    @Test
    fun aNewPathKeepsItsSettingsAndItsSeed() {
        val path = ColourPath.around(10.0).copy(chroma = 0.2, ease = EaseKind.OUT)
        for (seed in 0..30) {
            val next = path.next(seed / 30.0, Random(seed))
            assertEquals(next, path.next(seed / 30.0, Random(seed)))
            assertEquals(3, next.anchors.size)
            assertEquals(0.2, next.chroma, 0.0)
            assertEquals(EaseKind.OUT, next.ease)
            assertTrue(next.anchors.all { it.hue in 0.0..360.0 && it.light in 0.0..1.0 })
        }
        assertEquals(77.0, path.next(1.0, Random(1), hue = 77.0).anchors.first().hue, 1e-9)
    }

    @Test
    fun aPathIsDrawnThroughAPalette() {
        val colours = listOf(Colour.oklch(0.3, 0.1, 20.0), Colour.oklch(0.5, 0.2, 90.0), Colour.oklch(0.7, 0.06, 150.0))
        val path = ColourPath.through(colours)
        assertEquals(listOf(Anchor(20.0, 0.3), Anchor(90.0, 0.5), Anchor(150.0, 0.7)), path.anchors)
        assertEquals(0.12, path.chroma, 1e-9)
        // Greys borrow a hue, and a palette of nothing else still has a path.
        assertEquals(20.0, ColourPath.through(listOf(Colour.White, colours[0])).anchors[0].hue, 1e-9)
        for (few in listOf(emptyList(), listOf(Colour.Black), listOf(Colour.White, Colour.Black))) assertTrue(ColourPath.through(few).colours(5).all { it.isValid })
    }

    @Test
    fun aPathReadsBackFromItsText() {
        val r = Random(9)
        for (ease in listOf<EaseKind?>(null) + EaseKind.entries) for (n in 2..4) {
            val path = ColourPath(List(n) { Anchor(r.nextDouble(360.0), r.nextDouble()) }, r.nextDouble(ColourPath.MAX_CHROMA), ease)
            assertEquals(path, ColourPath.parse(path.text()))
        }
        for (text in listOf("", "0.1;even", "0.1;even;10,0.5", "0.1;sideways;10,0.5;20,0.5", "9;even;10,0.5;20,0.5", "0.1;even;10,2.0;20,0.5", "0.1;even;10;20", "0.1;even;10,NaN;20,0.5", "0.1;even;1,1;1,1;1,1;1,1;1,1")) {
            assertNull(text, ColourPath.parse(text))
        }
    }

    @Test
    fun theDiscShowsTheColoursOfItsPlaces() {
        val size = 101
        val disc = ColourPath.disc(0.1, size)
        assertEquals(0, disc[0])
        for ((x, y) in listOf(80 to 50, 50 to 20, 25 to 60, 50 to 50)) {
            val at = Anchor.at((x + 0.5 - size / 2.0) / (size / 2.0), (size / 2.0 - y - 0.5) / (size / 2.0))
            val want = ColourPath(listOf(at, at), 0.1).colourAt(at).toArgb()
            for (shift in listOf(0, 8, 16, 24)) {
                val a = (disc[y * size + x] shr shift) and 0xFF
                val b = (want shr shift) and 0xFF
                assertTrue("($x, $y)", abs(a - b) <= 1)
            }
        }
    }
}
