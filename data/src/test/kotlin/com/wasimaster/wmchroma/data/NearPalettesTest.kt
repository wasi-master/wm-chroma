package com.wasimaster.wmchroma.data

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.deltaEOk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Palettes found by "has a colour near this one". */
class NearPalettesTest {
    private val store = ChromaStore(JdbcSql()) { 1_000_000L }

    private val red = Colour.srgb(1.0, 0.0, 0.0)
    private val green = Colour.srgb(0.0, 0.5, 0.0)
    private val blue = Colour.srgb(0.0, 0.0, 1.0)

    private fun near(c: Colour, within: Double) = store.palettes(near = Near(c, within)).map { it.id }.toSet()

    @Test fun onePaletteOfManyColoursNeedsOnlyOneNearAndKeepsThemAll() {
        val a = store.createPalette("A", listOf(blue, green, red))
        store.createPalette("B", listOf(blue, green))
        val found = store.palettes(near = Near(Colour.srgb(0.98, 0.02, 0.02), 0.03))
        assertEquals(listOf(a), found.map { it.id })
        assertEquals(listOf(blue, green, red), found.single().swatches.map { it.colour })
    }

    /** One palette full of nearer colours than any short list would hold hides no other. */
    @Test fun aPaletteFullOfNearerColoursHidesNoOther() {
        val full = store.createPalette("Full", List(500) { red })
        val other = store.createPalette("Other", listOf(blue, Colour.srgb(0.97, 0.03, 0.0)))
        assertTrue(store.similar(red, 24).all { it.paletteId == full })
        assertEquals(setOf(full, other), near(red, 0.05))
    }

    @Test fun theDistanceIsOklabsAndItsEndCounts() {
        val c = Colour.oklch(0.6, 0.1, 40.0)
        val id = store.createPalette("P", listOf(c))
        val from = Colour.oklch(0.65, 0.1, 40.0)
        val apart = deltaEOk(c, from)
        assertEquals(0.05, apart, 1e-9)
        assertEquals(setOf(id), near(from, apart))
        assertEquals(setOf(id), near(from, apart + 0.001))
        assertTrue(near(from, apart - 0.001).isEmpty())
        // The same colour is no distance from itself, in any space and at any opacity.
        assertEquals(setOf(id), near(c, 0.0))
        assertEquals(setOf(id), near(c.to(Space.DISPLAY_P3).copy(alpha = 0.3), 0.0))
        assertTrue(near(Colour.oklch(0.6, 0.11, 40.0), -1.0).isEmpty())
    }

    @Test fun itWorksWithTheSearchTheTagsAndTheFolders() {
        val a = store.createPalette("Autumn red", listOf(red))
        val b = store.createPalette("Winter red", listOf(red))
        val c = store.createPalette("Autumn sea", listOf(blue))
        store.setTags(a, listOf("work"))
        store.setTags(c, listOf("work"))
        val folder = store.folderNamed("Kept")
        store.setFolder(listOf(b, c), folder)
        val n = Near(red, 0.05)
        fun ids(tag: String? = null, query: String = "", folder: Long? = null) = store.palettes(tag, query, folder, n).map { it.id }.toSet()
        assertEquals(setOf(a, b), ids())
        assertEquals(setOf(a), ids(query = "autumn"))
        assertEquals(setOf(a), ids(tag = "work"))
        assertEquals(setOf(b), ids(folder = folder))
        assertTrue(ids(tag = "work", folder = folder).isEmpty())
        // It keeps the order the list has without it.
        assertEquals(store.palettes().map { it.id }.filter { it != c }, store.palettes(near = n).map { it.id })
    }

    /** The search settles what it finds first: a colour filter never brings in palettes it had left out. */
    @Test fun itOnlyTakesPalettesAway() {
        val word = store.createPalette("Red kite", listOf(blue))
        val inside = store.createPalette("Tired", listOf(red))
        assertEquals(listOf(word), store.palettes(query = "red").map { it.id })
        assertTrue(store.palettes(query = "red", near = Near(red, 0.05)).isEmpty())
        assertEquals(setOf(inside), near(red, 0.05))
    }

    @Test fun whatIsDeletedAndTheTrayDoNotCount() {
        val id = store.createPalette("P", listOf(red, blue))
        store.addSwatch(store.trayId, red)
        val undo = store.deleteSwatch(store.swatches(id).first().id)
        assertTrue(near(red, 0.05).isEmpty())
        undo.run()
        assertEquals(setOf(id), near(red, 0.05))
        val back = store.deletePalette(id)
        assertTrue(near(red, 0.05).isEmpty())
        back.run()
        assertEquals(setOf(id), near(red, 0.05))
    }
}
