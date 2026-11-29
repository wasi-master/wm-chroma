package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Brewer
import com.wasimaster.wmchroma.engine.make.BrewerRating
import com.wasimaster.wmchroma.engine.make.BrewerType
import com.wasimaster.wmchroma.engine.make.ChartColours
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.mix.HuePath
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Vision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Ramps, categories and ColorBrewer's schemes for charts. */
class ChartColoursTest {
    private fun c(hex: String): Colour = Parse.colour(hex)!!
    private fun hex(c: Colour) = Formats.Hex.write(c)

    /** Awkward ones (the ends, a grey, sRGB's corners) and some at random, the same every run. */
    private val samples = listOf("#000000", "#ffffff", "#808080", "#ff0000", "#00ff00", "#0000ff", "#ffff00", "#c96b4a", "#010203").map { c(it) } +
        Random(5).let { r -> List(40) { Colour.fromArgb(0xFF000000.toInt() or r.nextInt(1 shl 24)) } }

    private fun assertInGamut(colours: List<Colour>) = colours.forEach { assertTrue("$it", it.inGamut(Gamut.SRGB)) }

    /** The lightness of [ramp] goes one way in equal steps, and still goes one way as the 8-bit colours a chart draws. */
    private fun assertEven(ramp: List<Colour>) {
        val steps = ramp.zipWithNext { a, b -> b.oklch.c1 - a.oklch.c1 }
        assertTrue("$steps", steps.all { it > 0 } || steps.all { it < 0 })
        assertTrue("$steps", steps.max() - steps.min() < 1e-6)
        val drawn = ramp.map { Colour.fromArgb(it.toArgb()).oklch.c1 }.zipWithNext { a, b -> b - a }
        assertTrue("$drawn", drawn.all { it > 0 } || drawn.all { it < 0 })
    }

    // ---- ramps ----

    @Test fun oneColourMakesAnEvenRampWithItselfInIt() {
        for (base in samples) for (n in ChartColours.MIN_STEPS..ChartColours.MAX_STEPS) {
            val ramp = ChartColours.sequential(listOf(base), n)
            assertEquals(n, ramp.size)
            assertInGamut(ramp)
            assertEven(ramp)
            assertTrue("${hex(base)} at $n", hex(base) in ramp.map { hex(it) })
        }
    }

    @Test fun severalColoursMakeAnEvenRampWhateverTheirOrder() {
        val r = Random(11)
        repeat(60) {
            val through = List(2 + r.nextInt(6)) { samples[r.nextInt(samples.size)] }
            for (n in listOf(3, 7, 11)) {
                val ramp = ChartColours.sequential(through, n)
                assertEquals(n, ramp.size)
                assertInGamut(ramp)
                assertEven(ramp)
                assertTrue(ramp.first().oklch.c1 > ramp.last().oklch.c1)
                assertEquals(ramp.map { hex(it) }, ChartColours.sequential(through.sortedBy { it.oklch.c1 }, n).map { hex(it) })
            }
        }
    }

    @Test fun theSameColourSeveralTimesStillMakesARamp() {
        val ramp = ChartColours.sequential(List(4) { c("#1d9a8a") }, 9)
        assertInGamut(ramp)
        assertEven(ramp)
    }

    @Test fun aRampThroughColoursFarApartEndsOnThem() {
        val ramp = ChartColours.sequential(listOf(c("#2a1a5e"), c("#ffe14d"), c("#1d9a8a")), 7)
        assertEquals("#ffe14d", hex(ramp.first()))
        assertEquals("#2a1a5e", hex(ramp.last()))
    }

    @Test fun stepsStayWithinTheirLimits() {
        assertEquals(ChartColours.MIN_STEPS, ChartColours.sequential(listOf(c("#c96b4a")), 1).size)
        assertEquals(ChartColours.MAX_STEPS, ChartColours.diverging(c("#b2182b"), c("#f2f2f2"), c("#2166ac"), 40).size)
    }

    @Test fun eachArmRunsEvenlyFromANeutralMiddle() {
        val r = Random(3)
        repeat(80) {
            val (low, mid, high) = List(3) { samples[r.nextInt(samples.size)] }
            for (n in listOf(3, 4, 5, 8, 11)) for (matched in listOf(false, true)) {
                val ramp = ChartColours.diverging(low, mid, high, n, matched)
                assertEquals(n, ramp.size)
                assertInGamut(ramp)
                val half = (n + 1) / 2
                val lowArm = ramp.take(if (n % 2 == 0) n / 2 else half)
                val highArm = ramp.takeLast(if (n % 2 == 0) n / 2 else half)
                if (lowArm.size > 1) { assertEven(lowArm); assertEven(highArm) }
                val m = mid.oklch.c1
                // Both arms leave the middle the same way.
                assertTrue((ramp.first().oklch.c1 - m) * (ramp.last().oklch.c1 - m) > 0)
                if (n % 2 == 1) {
                    assertEquals(m, ramp[n / 2].oklch.c1, 1e-6)
                    assertTrue(ramp[n / 2].oklch.c2 <= 0.0201)
                }
                if (matched) assertEquals(ramp.first().oklch.c1, ramp.last().oklch.c1, 1e-6)
            }
        }
    }

    @Test fun anArmsEndIsItsOwnColourWhenThereIsRoom() {
        val ramp = ChartColours.diverging(c("#b2182b"), c("#f2f2f2"), c("#2166ac"), 7)
        assertEquals("#b2182b", hex(ramp.first()))
        assertEquals("#f2f2f2", hex(ramp[3]))
        assertEquals("#2166ac", hex(ramp.last()))
        // Changing one arm leaves the other alone.
        val other = ChartColours.diverging(c("#b2182b"), c("#f2f2f2"), c("#1b7837"), 7)
        assertEquals(ramp.take(4).map { hex(it) }, other.take(4).map { hex(it) })
    }

    @Test fun aDarkMiddleSendsBothArmsLighter() {
        val ramp = ChartColours.diverging(c("#ff8855"), c("#202020"), c("#55aaff"), 9)
        assertTrue(ramp.first().oklch.c1 > ramp[4].oklch.c1 && ramp.last().oklch.c1 > ramp[4].oklch.c1)
    }

    // ---- between ----

    @Test fun betweenKeepsItsEndsAndMarksOnlyWhatItMoved() {
        val steps = ChartColours.between(c("#ff0000"), c("#0000ff"), 7)
        assertEquals("#ff0000", hex(steps.first().colour))
        assertEquals("#0000ff", hex(steps.last().colour))
        assertFalse(steps.first().mapped || steps.last().mapped)
        assertInGamut(steps.map { it.colour })
        // Red to blue by way of cyan and green leaves sRGB on the way; greys never do.
        assertTrue(ChartColours.between(c("#ff0000"), c("#0000ff"), 7, HuePath.LONGER).any { it.mapped })
        assertTrue(ChartColours.between(Colour.Black, Colour.White, 11).none { it.mapped })
    }

    @Test fun anEndOutsideSrgbIsMovedAndMarked() {
        val p3 = Colour(Space.DISPLAY_P3, 1.0, 0.0, 0.0)
        val steps = ChartColours.between(p3, Colour.White, 3)
        assertTrue(steps.first().mapped)
        assertInGamut(steps.map { it.colour })
        assertFalse(steps.last().mapped)
    }

    @Test fun huePathsGoTheirOwnWay() {
        // 150 degrees apart going up, so increasing is the shorter way and decreasing the longer.
        val a = Colour.oklch(0.65, 0.1, 50.0)
        val b = Colour.oklch(0.65, 0.1, 200.0)
        fun middle(path: HuePath) = ChartColours.between(a, b, 3, path)[1].colour.oklch.c3
        assertEquals(125.0, middle(HuePath.SHORTER), 1.0)
        assertEquals(125.0, middle(HuePath.INCREASING), 1.0)
        assertEquals(305.0, middle(HuePath.LONGER), 1.0)
        assertEquals(305.0, middle(HuePath.DECREASING), 1.0)
    }

    // ---- categories ----

    @Test fun categoriesStayApartToEveryKindOfVision() {
        // The fewest ΔE a mirror of the search reached over eight seeds was 49, 24 and 16.
        for ((n, least) in listOf(3 to 40.0, 6 to 20.0, 10 to 13.0)) {
            val made = ChartColours.categories(List(n) { null }, seed = 7)
            assertEquals(n, made.colours.map { hex(it) }.toSet().size)
            assertInGamut(made.colours)
            val smallest = made.spread.smallest!!.de2000
            assertTrue("$n: $smallest", smallest >= least)
            assertTrue(made.spread.clashes().isEmpty())
        }
    }

    @Test fun theSameSeedGivesTheSameColours() {
        val slots = listOf(null, c("#c96b4a"), null, null, null)
        val once = ChartColours.categories(slots, 42).colours
        assertEquals(once, ChartColours.categories(slots, 42).colours)
        assertTrue((1L..5L).any { ChartColours.categories(slots, it).colours != once })
    }

    @Test fun lockedColoursAreKeptWhereTheyAre() {
        val clay = c("#c96b4a")
        val pine = Colour.oklch(0.44, 0.05, 170.0)
        val made = ChartColours.categories(listOf(null, clay, null, pine, null), 3)
        assertEquals(clay, made.colours[1])
        assertEquals(pine, made.colours[3])
        assertNotEquals(hex(clay), hex(made.colours[0]))
        assertEquals(5, made.colours.size)
        // With every place locked there is nothing to choose, only to measure.
        val all = listOf(clay, pine, c("#e3c9a0"))
        assertEquals(all, ChartColours.categories(all, 3).colours)
    }

    @Test fun theSmallestDifferenceCountsLockedColoursToo() {
        val made = ChartColours.categories(listOf(c("#ff0000"), c("#fe0000"), null, null), 1)
        val gap = made.spread.smallest!!
        assertEquals(0 to 1, gap.first to gap.second)
        assertTrue(gap.de2000 < 1)
        assertTrue(made.spread.clashes().any { it.first == 0 && it.second == 1 && it.vision == Kind.NONE })
    }

    @Test fun theSmallestDifferenceIsMeasuredOverEveryPairAndKindOfVision() {
        val colours = listOf("#d62728", "#2ca02c", "#1f77b4", "#ff7f0e").map { c(it) }
        val spread = ChartColours.spread(colours)
        assertEquals(6 * 4, spread.gaps.size)
        var least = Double.MAX_VALUE
        for (i in colours.indices) for (j in i + 1 until colours.size) for (v in listOf(Kind.NONE, Kind.PROTAN, Kind.DEUTAN, Kind.TRITAN)) {
            least = minOf(least, Difference.de2000(Vision.simulate(colours[i], v), Vision.simulate(colours[j], v)))
        }
        assertEquals(least, spread.smallest!!.de2000, 1e-6)
        assertNull(ChartColours.spread(listOf(Colour.White)).smallest)
    }

    @Test fun aRedAndGreenClashOnlyToTheVisionThatMixesThem() {
        val spread = ChartColours.spread(listOf(c("#d62728"), c("#2ca02c")))
        assertEquals(listOf(Kind.DEUTAN), spread.clashes().map { it.vision })
        assertEquals(4.6, spread.smallest(Kind.DEUTAN)!!.de2000, 0.1)
        assertEquals(69.9, spread.smallest(Kind.NONE)!!.de2000, 0.1)
        // The least difference counted as a clash can be asked for.
        assertTrue(spread.clashes(below = 4.0).isEmpty())
        assertEquals(listOf(Kind.DEUTAN, Kind.PROTAN), spread.clashes(below = 30.0).map { it.vision })
    }

    // ---- ColorBrewer ----

    @Test fun everyBrewerSchemeIsWhole() {
        assertEquals(35, Brewer.schemes.size)
        assertEquals(35, Brewer.schemes.map { it.name }.toSet().size)
        assertEquals(1689, Brewer.schemes.sumOf { s -> s.classes.sumOf { s.colours(it)!!.size } })
        for (s in Brewer.schemes) {
            for (n in s.classes) assertEquals("${s.name} at $n", n, s.colours(n)!!.size)
            assertNull(s.colours(s.classes.last + 1))
            assertNull(s.colours(2))
            when (s.type) {
                BrewerType.SEQUENTIAL -> assertEquals(3..9, s.classes)
                BrewerType.DIVERGING -> assertEquals(3..11, s.classes)
                BrewerType.QUALITATIVE -> assertTrue(s.classes.last in 8..12)
            }
        }
    }

    @Test fun brewerRatingsAreReadAsTheSiteReadsThem() {
        fun scheme(name: String) = Brewer.schemes.first { it.name == name }
        assertEquals(listOf("#deebf7", "#9ecae1", "#3182bd"), scheme("Blues").colours(3)!!.map { hex(it) })
        // One code for every number of classes.
        for (n in 3..9) assertEquals(BrewerRating.YES, scheme("Blues").blindSafe(n))
        // A code for each number of classes.
        assertEquals(BrewerRating.MAYBE, scheme("Spectral").blindSafe(5))
        assertEquals(BrewerRating.NO, scheme("Spectral").blindSafe(6))
        assertEquals(BrewerRating.YES, scheme("Blues").photocopySafe(3))
        assertEquals(BrewerRating.NO, scheme("Blues").photocopySafe(4))
        assertEquals(BrewerRating.MAYBE, scheme("Blues").printSafe(4))
        assertEquals(BrewerRating.YES, scheme("RdBu").screenSafe(5))
        // Paired's list stops at 11 classes, and the site takes 12 as not suitable.
        assertEquals(BrewerRating.MAYBE, scheme("Paired").printSafe(11))
        assertEquals(BrewerRating.NO, scheme("Paired").printSafe(12))
        assertEquals(12, scheme("Paired").colours(12)!!.size)
    }
}
