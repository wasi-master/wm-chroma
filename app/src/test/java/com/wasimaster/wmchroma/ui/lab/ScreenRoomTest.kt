package com.wasimaster.wmchroma.ui.lab

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.ui.common.Fold
import com.wasimaster.wmchroma.ui.common.Hinge
import com.wasimaster.wmchroma.ui.common.Room
import com.wasimaster.wmchroma.ui.common.across
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the Lab's tools share out a tablet, a foldable and a hinge. */
class ScreenRoomTest {
    private val density = Density(2f)

    @Test fun `a hinge is measured from the edges of the screen it parts`() {
        // 1400 by 1600 pixels, its screen inset 40 at the left, with a hinge from 680 to 720.
        val hinge = Hinge(upright = true, IntRect(680, 0, 720, 1600))
        val area = IntRect(40, 0, 1400, 1600)
        assertEquals(Fold(true, start = 320.dp, gap = 20.dp, end = 340.dp), hinge.across(area, density, LayoutDirection.Ltr))
        assertEquals(Fold(true, start = 340.dp, gap = 20.dp, end = 320.dp), hinge.across(area, density, LayoutDirection.Rtl))
    }

    @Test fun `a fold across the screen is measured the same way in either reading direction`() {
        val hinge = Hinge(upright = false, IntRect(0, 700, 1600, 700))
        val area = IntRect(0, 0, 1600, 1400)
        for (d in LayoutDirection.entries) assertEquals(Fold(false, 350.dp, 0.dp, 350.dp), hinge.across(area, density, d))
    }

    @Test fun `a hinge that misses the screen is left out`() {
        assertNull(Hinge(true, IntRect(680, 0, 720, 1600)).across(IntRect(720, 0, 1400, 1600), density, LayoutDirection.Ltr))
    }

    @Test fun `a foldable held like a book has a pane each side of its fold`() {
        val flat = Room(673.dp, 841.dp)
        assertFalse(flat.apart)
        val book = flat.copy(fold = Fold(true, 336.dp, 0.dp, 337.dp))
        assertTrue(book.beside)
        assertEquals(337.dp, book.side)
    }

    @Test fun `stood like a laptop, its panes are above and below the fold`() {
        val room = Room(841.dp, 673.dp, Fold(false, 336.dp, 0.dp, 337.dp))
        assertTrue(room.apart)
        assertFalse(room.beside)
        // A half too small for a pane of its own leaves the layout as it was.
        assertNull(Room(841.dp, 500.dp, Fold(false, 250.dp, 0.dp, 250.dp)).tabletop)
    }

    @Test fun `a tool's controls stop growing on a big screen`() {
        assertEquals(440.dp, Room(1280.dp, 800.dp).side)
        assertTrue(Room(800.dp, 360.dp).side < 440.dp)
    }

    @Test fun `bands take more columns only when they need them`() {
        assertEquals(1, ladderColumns(11, fit = 12, most = 4))
        assertEquals(2, ladderColumns(11, fit = 6, most = 4))
        assertEquals(4, ladderColumns(11, fit = 3, most = 4))
        // With too little width for that, they scroll.
        assertEquals(2, ladderColumns(11, fit = 3, most = 2))
    }

    @Test fun `graphs fill the window without a scroll where they can`() {
        fun fits(width: Int, height: Int, count: Int): GraphPlan {
            val plan = graphPlan(width.dp, height.dp, count, 152.dp, book = false)
            val rows = (count + plan.columns - 1) / plan.columns
            assertTrue("$plan", (plan.height + 152.dp) * rows <= height.dp)
            return plan
        }
        assertEquals(4, fits(1280, 632, 4).columns)
        assertEquals(3, fits(1280, 632, 3).columns)
        assertEquals(2, fits(800, 1100, 4).columns)
        assertEquals(2, fits(673, 660, 4).columns)
    }

    @Test fun `graphs in a short window are still big enough to use`() {
        val plan = graphPlan(800.dp, 200.dp, 4, 152.dp, book = false)
        assertEquals(GraphPlan(2, 140.dp), plan)
    }

    @Test fun `graphs held like a book go one to a side`() {
        assertEquals(2, graphPlan(560.dp, 700.dp, 3, 152.dp, book = true).columns)
    }
}
