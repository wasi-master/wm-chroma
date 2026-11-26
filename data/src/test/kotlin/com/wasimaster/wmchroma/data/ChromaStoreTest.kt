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

    @Test fun foldersHoldPalettesAndGiveThemBack() {
        val s = store()
        val a = s.createPalette("A", listOf(red))
        val b = s.createPalette("B", listOf(blue))
        val work = s.folderNamed("Work")
        assertEquals(work, s.folderNamed("work"))
        val undo = s.setFolder(listOf(a), work)
        assertEquals(listOf(Folder(work, "Work", 1)), s.folders())
        assertEquals(listOf(a), s.palettes(folder = work).map { it.id })
        assertEquals(setOf(a, b), s.palettes().map { it.id }.toSet())
        assertEquals(work, s.palette(a)!!.folderId)
        // A copy stays in the folder.
        assertEquals(work, s.palette(s.duplicatePalette(a)!!)!!.folderId)
        undo.run()
        assertNull(s.palette(a)!!.folderId)
    }

    @Test fun deletingAFolderKeepsItsPalettesAndCanBeUndone() {
        val s = store()
        val a = s.createPalette("A", listOf(red))
        val f = s.folderNamed("Old")
        s.setFolder(listOf(a), f)
        s.renameFolder(f, "Older")
        val undo = s.deleteFolder(f)
        assertTrue(s.folders().isEmpty())
        assertNull(s.palette(a)!!.folderId)
        undo.run()
        assertEquals(listOf(Folder(f, "Older", 1)), s.folders())
        assertEquals(f, s.palette(a)!!.folderId)
    }

    @Test fun searchFindsWordsAcrossNameNoteTagsAndColours() {
        val s = store()
        val brand = s.createPalette("Brand kit", listOf(red, blue), names = listOf("Signal", "Deep sea"))
        val autumn = s.createPalette("Autumn", listOf(green))
        s.setNote(autumn, "for the harvest poster")
        s.setTags(autumn, listOf("warm tones"))
        fun found(q: String) = s.palettes(query = q).map { it.id }
        assertEquals(listOf(brand), found("brand"))
        // The start of a word, in any order, across the palette and its colours.
        assertEquals(listOf(brand), found("sea bra"))
        assertEquals(listOf(autumn), found("harvest"))
        assertEquals(listOf(autumn), found("warm"))
        // A hex, with or without its #, whole or begun.
        assertEquals(listOf(brand), found("#ff0000"))
        assertEquals(listOf(brand), found("0000f"))
        // Not a word's start: found the old way, anywhere in a name.
        assertEquals(listOf(autumn), found("utum"))
        assertTrue(found("nothing here").isEmpty())
        // Words that are operators to the index, and punctuation, are only words here.
        assertTrue(found("OR \"NEAR ( *").isEmpty())
    }

    @Test fun theIndexFollowsRenamesTagsAndDeletes() {
        val s = store()
        val id = s.createPalette("First", listOf(red), names = listOf("Poppy"))
        s.renamePalette(id, "Second")
        assertTrue(s.palettes(query = "first").isEmpty())
        assertEquals(1, s.palettes(query = "second").size)
        s.setTags(id, listOf("spring"))
        s.setTags(id, listOf("summer"))
        assertTrue(s.palettes(query = "spring").isEmpty())
        assertEquals(1, s.palettes(query = "summer").size)
        val sw = s.swatches(id).single()
        assertEquals(listOf(sw.id), s.searchSwatches("pop").map { it.id })
        s.renameSwatch(sw.id, "Tomato")
        assertTrue(s.searchSwatches("poppy").isEmpty())
        s.updateSwatch(sw.id, blue)
        assertEquals(listOf(sw.id), s.searchSwatches("0000ff").map { it.id })
        // In the middle of a hex: the old way still finds it.
        assertEquals(listOf(sw.id), s.searchSwatches("00ff").map { it.id })
        s.deleteSwatch(sw.id)
        assertTrue(s.searchSwatches("tomato").isEmpty())
        s.deletePalette(id)
        assertTrue(s.palettes(query = "second").isEmpty())
    }

    @Test fun aVersionOneDatabaseGainsFoldersAndItsIndex() {
        val sql = JdbcSql()
        Schema.steps[0].forEach { sql.exec(it) }
        sql.exec("INSERT INTO meta(key, value) VALUES('schema', '1')")
        val p = sql.insert("INSERT INTO palette(name, note, created, modified) VALUES('Legacy', 'kept from before', 1, 1)")
        sql.exec("INSERT INTO tag(name) VALUES('archive')")
        sql.exec("INSERT INTO tagging(tag_id, palette_id) VALUES(1, ?)", p)
        sql.exec("INSERT INTO swatch(palette_id, space, c1, c2, c3, argb, ok_l, ok_a, ok_b, name, created, modified) VALUES(?, 'srgb', 1, 0, 0, ?, 0.6, 0.2, 0.1, 'Brick', 1, 1)", p, 0xFFFF0000.toInt())
        val s = store(sql)
        assertEquals("2", sql.one("SELECT value FROM meta WHERE key = 'schema'") { it.string(0) })
        for (q in listOf("legacy", "before", "archive", "brick", "ff0000")) assertEquals(q, listOf(p), s.palettes(query = q).map { it.id })
        assertNull(s.palette(p)!!.folderId)
        s.setFolder(listOf(p), s.folderNamed("Kept"))
        assertEquals(1, s.folders().single().count)
    }
}
