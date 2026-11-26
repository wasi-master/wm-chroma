package com.wasimaster.wmchroma.state

import com.wasimaster.wmchroma.engine.Colour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTest {
    private val a = Colour.oklch(0.5, 0.1, 10.0)
    private val b = Colour.oklch(0.6, 0.1, 120.0)
    private val c = Colour.oklch(0.7, 0.1, 250.0)

    @Test fun aPreviewMovesTheColourButNotTheCommit() {
        val s = Session(a)
        s.preview(b)
        assertEquals(b, s.colour)
        assertEquals(a, s.committed)
        // During a drag the colour it started from is the old one.
        assertEquals(a, s.old)
        assertFalse(s.canUndo)
    }

    @Test fun undoAndRedoWalkTheCommits() {
        val s = Session(a)
        s.commit(b)
        s.commit(c)
        assertEquals(b, s.previous)
        assertTrue(s.undo())
        assertEquals(b, s.committed)
        assertTrue(s.canRedo)
        assertTrue(s.undo())
        assertEquals(a, s.committed)
        assertFalse(s.canUndo)
        assertFalse(s.undo())
        assertTrue(s.redo())
        assertTrue(s.redo())
        assertEquals(c, s.committed)
        assertFalse(s.redo())
    }

    @Test fun aNewCommitDropsWhatCouldBeRedone() {
        val s = Session(a)
        s.commit(b)
        s.undo()
        s.commit(c)
        assertFalse(s.canRedo)
        assertEquals(a, s.previous)
    }

    @Test fun committingTheSameColourAddsNoStep() {
        val s = Session(a)
        s.commit(a)
        assertFalse(s.canUndo)
        assertNull(s.previous)
    }

    @Test fun theHistoryStopsAtItsLimit() {
        val s = Session(a)
        repeat(Session.LIMIT + 50) { s.commit(Colour.oklch(0.5, 0.1, it.toDouble())) }
        var steps = 0
        while (s.undo()) steps++
        assertEquals(Session.LIMIT, steps)
    }

    @Test fun aGreyKeepsTheHueBeforeIt() {
        val s = Session(b)
        assertEquals(120.0, s.hue, 1e-6)
        s.commit(Colour.oklch(0.5, 0.0, Double.NaN))
        assertEquals(120.0, s.hue, 1e-6)
    }

    @Test fun everyCommitIsReported() {
        val seen = ArrayList<Colour>()
        val s = Session(a)
        s.onCommit = { seen += it }
        s.commit(b)
        s.undo()
        assertEquals(listOf(b, a), seen)
    }
}
