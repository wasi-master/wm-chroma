package com.wasimaster.wmchroma.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepsTest {
    @Test fun undoAndRedoWalkThePushes() {
        val s = Steps("a")
        s.push("b")
        s.push("c")
        assertTrue(s.undo())
        assertEquals("b", s.here)
        assertTrue(s.canRedo)
        assertTrue(s.undo())
        assertFalse(s.canUndo)
        assertFalse(s.undo())
        assertTrue(s.redo())
        assertTrue(s.redo())
        assertEquals("c", s.here)
        assertFalse(s.redo())
    }

    @Test fun aReplaceIsNoStep() {
        val s = Steps("a")
        s.replace("a2")
        assertFalse(s.canUndo)
        s.push("b")
        s.undo()
        assertEquals("a2", s.here)
    }

    @Test fun aPushDropsWhatCouldBeRedone() {
        val s = Steps("a")
        s.push("b")
        s.undo()
        s.push("c")
        assertFalse(s.canRedo)
        assertEquals(listOf("a"), s.behind)
    }

    @Test fun aJumpMovesManyStepsAtOnce() {
        val s = Steps("a")
        for (x in listOf("b", "c", "d")) s.push(x)
        assertTrue(s.jump(-2))
        assertEquals("b", s.here)
        assertEquals(listOf("a"), s.behind)
        assertEquals(listOf("c", "d"), s.ahead)
        assertTrue(s.jump(5))
        assertEquals("d", s.here)
        assertFalse(s.jump(1))
    }

    @Test fun theHistoryStopsAtItsLimit() {
        val s = Steps(0, limit = 3)
        for (i in 1..10) s.push(i)
        assertEquals(listOf(7, 8, 9), s.behind)
    }

    @Test fun whatItSavesMakesTheSameSteps() {
        val s = Steps("a")
        for (x in listOf("b", "c", "d")) s.push(x)
        s.jump(-2)
        val (all, at) = s.all()
        assertEquals(listOf("a", "b", "c", "d"), all)
        val t = Steps.of(all, at)
        assertEquals(s.here, t.here)
        assertEquals(s.behind, t.behind)
        assertEquals(s.ahead, t.ahead)
        assertTrue(t.canUndo)
        assertTrue(t.canRedo)
    }
}
