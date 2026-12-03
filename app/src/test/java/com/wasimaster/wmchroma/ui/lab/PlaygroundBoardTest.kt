package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.make.PaletteRole
import com.wasimaster.wmchroma.engine.make.RolePalette
import com.wasimaster.wmchroma.engine.make.Vigour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaygroundBoardTest {
    private val wide = Colour(Space.DISPLAY_P3, 1.0, 0.1, 0.2)
    private val grey = Colour.oklch(0.6, 0.0, Double.NaN)
    private val blue = Colour.srgb(0.2, 0.4, 0.8)

    @Test fun partsMatchTheSearchsRoles() {
        assertEquals(PaletteRole.entries.map { it.name }, Part.entries.map { it.name })
    }

    @Test fun boardsReadBackToTheLastDigit() {
        val boards = listOf(
            Board(),
            Board(dark = true).give(Part.TEXT, blue).lock(Part.PRIMARY, wide).lock(Part.ACCENT, grey),
            Board().lock(Part.PRIMARY, wide).shuffledTo(RolePalette.shuffle(mapOf(PaletteRole.PRIMARY to wide), false, Vigour.BOLD, 5), Roll(-5, Vigour.BOLD)),
        )
        for (b in boards) assertEquals(b, BoardText.read(BoardText.write(b)))
        assertNull(BoardText.read("nonsense"))
    }

    @Test fun locksHoldAgainstShuffleAndAuto() {
        val board = Board().give(Part.TEXT, blue).lock(Part.PRIMARY, wide)
        val made = board.shuffledTo(PaletteRole.entries.associateWith { Colour.White }, Roll(1, Vigour.CALM))
        assertEquals(wide, made.made[Part.PRIMARY])
        assertEquals(Colour.White, made.made[Part.TEXT])
        assertTrue(made.touched && made.shuffled)
        val auto = made.cleared()
        assertEquals(mapOf(Part.PRIMARY to wide), auto.made)
        assertFalse(auto.touched || auto.shuffled)
        // New neutrals take back the page, cards and text, and leave the rest.
        assertEquals(setOf(Part.PRIMARY, Part.ON_PRIMARY, Part.ACCENT), made.freeNeutrals().made.keys)
    }

    @Test fun aShuffleIsKeptUntilSomethingElseChangesTheColours() {
        val roll = Roll(Long.MIN_VALUE, Vigour.CALM)
        val made = Board().shuffledTo(PaletteRole.entries.associateWith { Colour.White }, roll)
        // Locking a part changes none of them.
        assertEquals(roll, made.lock(Part.TEXT, Colour.White).roll)
        assertEquals(roll, BoardText.read(BoardText.write(made))?.roll)
        assertNull(made.give(Part.TEXT, blue).roll)
        assertNull(made.freeNeutrals().roll)
        assertNull(made.cleared().roll)
    }

    @Test fun boardsFromBeforeShufflesWereKeptStillRead() {
        assertEquals(Board(dark = true), BoardText.read("1||||0"))
        assertEquals(Board(), BoardText.read("0||||1"))
        assertNull(BoardText.read("0||||5:LOUD"))
    }

    @Test fun unlockingLeavesTheColour() {
        val board = Board().lock(Part.PRIMARY, wide).lock(Part.PRIMARY, blue)
        assertTrue(board.locked.isEmpty())
        assertEquals(wide, board.colour(Part.PRIMARY, listOf(Colour.Black), emptyMap()))
    }
}
