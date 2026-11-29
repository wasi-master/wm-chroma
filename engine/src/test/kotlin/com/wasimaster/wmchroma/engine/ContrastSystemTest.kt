package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.make.ContrastSystem
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.engine.parse.Parse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastSystemTest {
    private fun colour(hex: String) = Parse.colour(hex)!!

    private val set = listOf("#ff0000", "#e0a020", "#2e8b57", "#3b5bdb", "#808080").map { colour(it) }

    private fun shown(c: Colour) = Colour.fromArgb(c.toArgb())

    // ---- the grid ----
    @Test fun everyCellPassesAsMadeAndAsShown() {
        val targets = mapOf(Method.WCAG to listOf(1.1, 3.0, 4.5, 7.0, 15.0), Method.APCA to listOf(15.0, 60.0, 90.0))
        for (bg in listOf("#ffffff", "#000000", "#f3e9d2", "#22304a").map { colour(it) }) {
            for ((method, wanted) in targets) for (mode in ContrastSystem.Mode.entries) {
                val g = ContrastSystem.grid(set, bg, wanted, method, mode)
                assertEquals(wanted, g.columns.map { it.target })
                for (column in g.columns) {
                    assertEquals(g.rows.size, column.cells.size)
                    for (cell in column.cells.filterNotNull()) {
                        assertTrue(cell.colour.inGamut(Gamut.SRGB))
                        assertTrue(Contrast.measure(method, cell.colour, bg) >= column.target)
                        assertTrue(Contrast.measure(method, shown(cell.colour), bg) >= column.target)
                        assertTrue(cell.contrast >= column.target)
                    }
                    column.worst?.let { w -> assertEquals(column.cells.mapNotNull { it?.contrast }.min(), w, 0.0) }
                }
            }
        }
    }

    @Test fun evenSharesOneChromaAndVividTakesTheMost() {
        val even = ContrastSystem.grid(set, Colour.White, listOf(4.5), Method.WCAG, ContrastSystem.Mode.EVEN)
        val vivid = ContrastSystem.grid(set, Colour.White, listOf(4.5), Method.WCAG, ContrastSystem.Mode.VIVID)
        val shared = even.columns[0].chroma!!
        val hued = even.rows.indices.filter { even.rows[it].hue != null }
        for (i in hued) assertEquals(shared, even.columns[0].cells[i]!!.colour.c2, 1e-5)
        // It is the least any hue has when each takes its own most, so it could not be higher.
        assertEquals(hued.minOf { vivid.columns[0].cells[it]!!.colour.c2 }, shared, 1e-3)
        assertTrue(hued.maxOf { vivid.columns[0].cells[it]!!.colour.c2 } > shared + 0.05)
        assertNull(vivid.columns[0].chroma)
    }

    @Test fun aTargetOutOfReachIsEmptyNotFaked() {
        // The most a mid grey gives anything is about 5.3:1.
        val g = ContrastSystem.grid(set, colour("#808080"), listOf(4.5, 7.0), Method.WCAG, ContrastSystem.Mode.EVEN)
        assertEquals(0, g.columns[0].missed)
        assertNotNull(g.columns[0].worst)
        assertEquals(g.rows.size, g.columns[1].missed)
        assertNull(g.columns[1].worst)
        assertNull(g.columns[1].chroma)
    }

    @Test fun rowsMergeLikeHuesAndGreys() {
        val rows = ContrastSystem.rows(listOf(colour("#ff0000"), Colour.oklch(0.5, 0.1, 29.0), colour("#808080"), Colour.White, Colour.oklch(0.6, 0.1, 359.0), Colour.oklch(0.6, 0.1, 2.0)))
        assertEquals(listOf(0, 2, 4), rows.map { it.from })
        assertNull(rows[1].hue)
    }

    @Test fun aGreyRowStaysGrey() {
        val g = ContrastSystem.grid(listOf(colour("#808080")), Colour.White, listOf(4.5), Method.WCAG, ContrastSystem.Mode.VIVID)
        assertEquals(0.0, g.columns[0].cells[0]!!.colour.c2, 0.0)
    }

    // ---- partners ----
    @Test fun partnersPassAndDiffer() {
        for (keep in listOf("#ffffff", "#c96b4a", "#22252b", "#808080").map { colour(it) }) for (side in Contrast.Side.entries) {
            val found = ContrastSystem.partners(keep, 3.0, Method.WCAG, side)
            assertEquals(12, found.size)
            for (p in found) {
                val c = shown(p.colour)
                val ratio = if (side == Contrast.Side.FOREGROUND) Contrast.wcag(c, keep) else Contrast.wcag(keep, c)
                assertTrue(ratio >= 3.0)
                assertTrue(p.colour.inGamut(Gamut.SRGB))
            }
            for (i in found.indices) for (j in i + 1 until found.size) {
                assertTrue(Difference.de2000(shown(found[i].colour), shown(found[j].colour)) >= 4.0)
            }
        }
    }

    @Test fun partnersAreTheSameEachTimeAndOthersEachTurn() {
        val first = ContrastSystem.partners(Colour.White, 4.5, Method.WCAG, Contrast.Side.FOREGROUND)
        assertEquals(first, ContrastSystem.partners(Colour.White, 4.5, Method.WCAG, Contrast.Side.FOREGROUND))
        assertNotEquals(first, ContrastSystem.partners(Colour.White, 4.5, Method.WCAG, Contrast.Side.FOREGROUND, turn = 1))
        // Hues from all the way round, at least one in each quarter.
        assertEquals(4, first.map { (it.colour.c3 / 90).toInt() }.toSet().size)
    }

    @Test fun apcaPartnersKnowWhichOfThePairTheyAre() {
        val keep = colour("#c96b4a")
        for (p in ContrastSystem.partners(keep, 60.0, Method.APCA, Contrast.Side.FOREGROUND)) assertTrue(Contrast.measure(Method.APCA, shown(p.colour), keep) >= 60.0)
        for (p in ContrastSystem.partners(keep, 60.0, Method.APCA, Contrast.Side.BACKGROUND)) assertTrue(Contrast.measure(Method.APCA, keep, shown(p.colour)) >= 60.0)
    }

    @Test fun noPartnersWhenNothingReaches() {
        assertTrue(ContrastSystem.partners(colour("#808080"), 7.0, Method.WCAG, Contrast.Side.FOREGROUND).isEmpty())
    }
}
