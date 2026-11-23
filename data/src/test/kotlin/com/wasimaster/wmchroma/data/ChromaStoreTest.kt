package com.wasimaster.wmchroma.data

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromaStoreTest {
    private var clock = 1_000_000L
    private fun store(sql: Sql = JdbcSql()) = ChromaStore(sql) { clock }

    private val red = Colour.srgb(1.0, 0.0, 0.0)
    private val green = Colour.srgb(0.0, 0.5, 0.0)
    private val blue = Colour.srgb(0.0, 0.0, 1.0)

    @Test fun trayExistsOnceAndSurvivesReopening() {
        val sql = JdbcSql()
        val a = store(sql)
        val b = store(sql)
        assertEquals(a.trayId, b.trayId)
        assertTrue(a.palettes().none { it.id == a.trayId })
    }

    @Test fun coloursKeepTheirSpaceAndAPowerlessHue() {
        val s = store()
        val grey = Colour(Space.OKLCH, 0.5, 0.0, Double.NaN)
        val p3 = Colour(Space.DISPLAY_P3, 1.0, 0.0, 0.0, 0.5)
        val id = s.createPalette("Mixed", listOf(grey, p3))
        val back = s.palette(id)!!.swatches.map { it.colour }
        assertEquals(grey, back[0])
        assertEquals(p3, back[1])
    }

    @Test fun insertAtIndexReorderMoveAndUndo() {
        val s = store()
        val id = s.createPalette("P", listOf(red, blue))
        s.addSwatch(id, green, at = 1)
        assertEquals(listOf(red, green, blue), s.swatches(id).map { it.colour })
        val ids = s.swatches(id).map { it.id }
        val undo = s.reorderSwatches(id, ids.reversed())
        assertEquals(listOf(blue, green, red), s.swatches(id).map { it.colour })
        undo.run()
        assertEquals(listOf(red, green, blue), s.swatches(id).map { it.colour })
        val other = s.createPalette("Q")
        val move = s.moveSwatch(ids[1], other, 0)
        assertEquals(listOf(red, blue), s.swatches(id).map { it.colour })
        assertEquals(listOf(green), s.swatches(other).map { it.colour })
        move.run()
        assertEquals(listOf(red, green, blue), s.swatches(id).map { it.colour })
    }

    @Test fun deleteIsUndoableAndPurgedNextStart() {
        val sql = JdbcSql()
        val s = store(sql)
        val id = s.createPalette("Gone", listOf(red))
        val undo = s.deletePalette(id)
        assertNull(s.palette(id))
        undo.run()
        assertNotNull(s.palette(id))
        s.deletePalette(id)
        store(sql)
        assertEquals(0L, sql.long("SELECT COUNT(*) FROM palette WHERE id = ?", id))
        assertEquals(0L, sql.long("SELECT COUNT(*) FROM swatch WHERE palette_id = ?", id))
    }

    @Test fun replaceSwatchesUndoes() {
        val s = store()
        val id = s.createPalette("Gen", listOf(red, green))
        val undo = s.replaceSwatches(id, listOf(blue))
        assertEquals(listOf(blue), s.swatches(id).map { it.colour })
        undo.run()
        assertEquals(listOf(red, green), s.swatches(id).map { it.colour })
    }

    @Test fun historyCoalescesAndIsCapped() {
        val s = store()
        s.addHistory(red, Source.EDITOR)
        clock += 10_000
        s.addHistory(red, Source.EDITOR)
        assertEquals(1, s.history().size)
        assertEquals(clock, s.history().first().ts)
        s.addHistory(red, Source.CAMERA)
        assertEquals(2, s.history().size)
        repeat(20) { clock += 120_000; s.addHistory(Colour.srgb(it / 20.0, 0.0, 0.0), Source.EDITOR, limit = 10) }
        assertEquals(10, s.history().size)
        val undo = s.clearHistory()
        assertEquals(0, s.history().size)
        undo.run()
        assertEquals(10, s.history().size)
    }

    @Test fun tagsSearchAndSimilar() {
        val s = store()
        val a = s.createPalette("Brand", listOf(red), names = listOf("Signal red"))
        val b = s.createPalette("Forest", listOf(green))
        s.setTags(a, listOf("work", "Work", " client "))
        assertEquals(listOf("client", "work"), s.palette(a)!!.tags.sorted())
        assertEquals(listOf(a), s.palettes(tag = "WORK").map { it.id })
        assertEquals(listOf(a), s.palettes(query = "signal").map { it.id })
        assertEquals("Signal red", s.searchSwatches("ff0000").single().name)
        assertEquals(b, s.similar(Colour.srgb(0.0, 0.45, 0.05), 1).single().paletteId)
        s.setTags(a, emptyList())
        assertTrue(s.tags().isEmpty())
    }

    @Test fun referenceLibraryNearest() {
        val s = store()
        s.importLibrary("Paints", "test", listOf(Triple("Cadmium", "C1", red), Triple("Leaf", "L2", green)))
        val near = s.nearestReference(Colour.srgb(0.95, 0.05, 0.0), 1).single()
        assertEquals("Cadmium", near.name)
        assertEquals("Paints", near.library)
    }

    @Test fun sessionAndColourText() {
        val s = store()
        val c = Colour(Space.OKLCH, 0.7, 0.0, Double.NaN, 0.8)
        s.sessionPut("colour", ColourText.encode(c))
        assertEquals(c, ColourText.decode(s.sessionGet("colour")!!))
        assertNull(ColourText.decode("nonsense"))
    }

    @Test fun tenThousandSwatchesStayQuick() {
        val s = store()
        val id = s.createPalette("Big")
        s.addSwatches(id, List(10_000) { Colour.srgb((it % 100) / 100.0, (it / 100) / 100.0, 0.5) })
        val t0 = System.nanoTime()
        s.palettes(); s.similar(red); s.searchSwatches("80")
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("took $ms ms", ms < 1500)
    }
}
