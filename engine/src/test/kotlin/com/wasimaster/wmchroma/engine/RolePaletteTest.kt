package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.make.PaletteRole
import com.wasimaster.wmchroma.engine.make.RoleGoal
import com.wasimaster.wmchroma.engine.make.RolePalette
import com.wasimaster.wmchroma.engine.make.Vigour
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RolePaletteTest {
    private fun c(hex: String) = Parse.colour(hex)!!
    private fun argb(p: Map<PaletteRole, Colour>) = PaletteRole.entries.map { p.getValue(it).toArgb() }
    private val modes = listOf(false, true)

    @Test fun withNothingLockedEveryGoalIsMetInEightBits() {
        for (dark in modes) for (v in Vigour.entries) for (seed in 0L until 30L) {
            val p = RolePalette.shuffle(emptyMap(), dark, v, seed)
            assertEquals(PaletteRole.entries.toSet(), p.keys)
            val why = "dark=$dark $v $seed ${argb(p).map { Integer.toHexString(it) }}"
            val hexed = p.mapValues { Colour.fromArgb(it.value.toArgb()) }
            assertTrue(why + RolePalette.check(hexed, emptySet(), dark).missed, RolePalette.check(hexed, emptySet(), dark).missed.isEmpty())
            val page = p.getValue(PaletteRole.BACKGROUND).oklch.c1
            assertTrue(why, if (dark) page < 0.35 else page > 0.85)
        }
    }

    @Test fun theSameSeedGivesTheSamePalette() {
        val locked = mapOf(PaletteRole.PRIMARY to c("#c8553d"))
        for (dark in modes) for (v in Vigour.entries) {
            assertEquals(argb(RolePalette.shuffle(emptyMap(), dark, v, 7)), argb(RolePalette.shuffle(emptyMap(), dark, v, 7)))
            assertEquals(argb(RolePalette.shuffle(locked, dark, v, 7)), argb(RolePalette.shuffle(locked, dark, v, 7)))
            assertNotEquals(argb(RolePalette.shuffle(emptyMap(), dark, v, 7)), argb(RolePalette.shuffle(emptyMap(), dark, v, 8)))
        }
    }

    @Test fun lockedPartsAreNeverChanged() {
        val random = Random(3)
        val wide = Colour(Space.DISPLAY_P3, 1.0, 0.0, 0.0)
        val faint = Colour.oklch(0.7, 0.1, 40.0, 0.5)
        repeat(60) { n ->
            val locked = PaletteRole.entries.filter { random.nextBoolean() }.associateWith {
                when (random.nextInt(8)) { 0 -> wide; 1 -> faint; else -> Colour.srgb(random.nextDouble(), random.nextDouble(), random.nextDouble()) }
            }
            val p = RolePalette.shuffle(locked, n % 2 == 0, Vigour.entries[n % 3], n.toLong())
            assertEquals(PaletteRole.entries.toSet(), p.keys)
            for ((role, colour) in locked) assertSame(colour, p.getValue(role))
            for (role in PaletteRole.entries - locked.keys) assertEquals(1.0, p.getValue(role).alpha, 0.0)
        }
        val all = PaletteRole.entries.associateWith { c("#777777") }
        assertEquals(all, RolePalette.shuffle(all, dark = false, Vigour.BOLD, 1))
    }

    @Test fun ordinaryLocksStillMeetEveryContrastGoal() {
        val cases = listOf(
            false to mapOf(PaletteRole.PRIMARY to c("#3355cc")),
            false to mapOf(PaletteRole.BACKGROUND to c("#f6f1e7"), PaletteRole.TEXT to c("#2b2a28")),
            false to mapOf(PaletteRole.ON_PRIMARY to c("#ffffff"), PaletteRole.ACCENT to c("#b3541e")),
            true to mapOf(PaletteRole.PRIMARY to c("#7aa2ff"), PaletteRole.BACKGROUND to c("#121212")),
            true to mapOf(PaletteRole.SURFACE to c("#22252b")),
            // A dark page stays a page of its own on a light screen, and its card goes with it.
            false to mapOf(PaletteRole.BACKGROUND to c("#0a2540")),
        )
        for ((dark, locked) in cases) for (v in Vigour.entries) for (seed in 0L until 6L) {
            val p = RolePalette.shuffle(locked, dark, v, seed)
            val report = RolePalette.check(p, locked.keys, dark)
            assertTrue("$locked $v $seed ${report.missed}", report.missed.none { it.goal.contrast })
            assertFalse(report.ruledOut)
        }
    }

    @Test fun saysWhenLocksRuleAGoalOut() {
        fun report(dark: Boolean, locked: Map<PaletteRole, Colour>) =
            RolePalette.check(RolePalette.shuffle(locked, dark, Vigour.STANDARD, 11), locked.keys, dark)
        // Two locked colours that cannot be read together.
        val pair = report(false, mapOf(PaletteRole.TEXT to c("#999999"), PaletteRole.BACKGROUND to c("#ffffff")))
        assertTrue(pair.ruledOut)
        assertTrue(pair.missed.any { it.goal == RoleGoal.TEXT_BACKGROUND && it.reached < 4.5 })
        // One locked colour no light page can carry.
        assertTrue(report(false, mapOf(PaletteRole.TEXT to c("#ffffff"))).ruledOut)
        assertTrue(report(false, mapOf(PaletteRole.PRIMARY to c("#ff8c00"))).ruledOut)
        // A white label needs a dark button, which a dark page then hides: no single pair is to blame.
        val label = report(true, mapOf(PaletteRole.ON_PRIMARY to c("#ffffff")))
        assertTrue(label.ruledOut)
        assertTrue(label.missed.none { it.goal == RoleGoal.ON_PRIMARY_PRIMARY })
        // Two locked colours too alike.
        val alike = report(false, mapOf(PaletteRole.PRIMARY to c("#3355cc"), PaletteRole.ACCENT to c("#3456cc")))
        assertTrue(alike.ruledOut)
        assertEquals(listOf(RoleGoal.ACCENT_APART), alike.missed.map { it.goal })
    }

    @Test fun neverSaysRuledOutWithoutALock() {
        val bad = PaletteRole.entries.associateWith { Colour.White }
        val report = RolePalette.check(bad, emptySet(), dark = false)
        assertTrue(report.missed.isNotEmpty())
        assertFalse(report.ruledOut)
        assertEquals(1.0, Contrast.wcag(Colour.White, Colour.White), 0.0)
    }

    /** What is said to be ruled out stays out, whatever colours the free parts are given. */
    @Test fun whatIsRuledOutCannotBeFoundByChance() {
        val locked = mapOf(PaletteRole.ON_PRIMARY to c("#ffffff"))
        val random = Random(2)
        fun grey(y: Double) = Colour(Space.SRGB_LINEAR, y, y, y)
        repeat(4000) {
            val p = mapOf(
                PaletteRole.BACKGROUND to grey(0.0035 + random.nextDouble() * 0.0265), PaletteRole.SURFACE to grey(0.0035 + random.nextDouble() * 0.0265),
                PaletteRole.PRIMARY to grey(0.15 + random.nextDouble() * 0.1), PaletteRole.TEXT to Colour.White, PaletteRole.ACCENT to Colour.White,
            ) + locked
            assertTrue(RoleGoal.entries.filter { it.contrast }.any { g -> Contrast.wcag(p.getValue(g.of), p.getValue(g.on)) < g.min })
        }
    }
}
