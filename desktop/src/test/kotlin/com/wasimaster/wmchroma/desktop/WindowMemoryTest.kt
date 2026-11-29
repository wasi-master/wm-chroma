package com.wasimaster.wmchroma.desktop

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPosition
import org.junit.Assert.assertEquals
import org.junit.Test
import java.awt.Rectangle
import java.nio.file.Files

class WindowMemoryTest {
    // A 1024x768 screen with a 48-high taskbar, and one like it with a 25-high menu bar on top.
    private val small = Rectangle(0, 0, 1024, 720)
    private val menuBar = Rectangle(0, 25, 1024, 743)
    private val large = Rectangle(0, 0, 2560, 1400)
    private val second = Rectangle(2560, 0, 1366, 728)

    private val middle = WindowPosition.Aligned(Alignment.Center)

    private fun memory(vararg screens: Rectangle, saved: Map<String, String> = emptyMap()): WindowMemory {
        val path = Files.createTempDirectory("wmchroma-window").resolve("desktop.json")
        if (saved.isNotEmpty()) Files.writeString(path, JsonMap.encode(saved))
        return WindowMemory(path) { screens.toList() }
    }

    private fun at(x: Int, y: Int, width: Int = 1200, height: Int = 800) =
        mapOf("x" to "$x", "y" to "$y", "width" to "$width", "height" to "$height")

    @Test
    fun `the first window fits a small screen`() {
        val m = memory(small)
        assertEquals(DpSize(1024.dp, 720.dp), m.size)
        assertEquals(middle, m.position)
    }

    @Test
    fun `the first window keeps its size where there is room`() {
        assertEquals(DpSize(1200.dp, 800.dp), memory(large).size)
    }

    @Test
    fun `without a screen to read it keeps its size`() {
        val m = memory()
        assertEquals(DpSize(1200.dp, 800.dp), m.size)
        assertEquals(middle, m.position)
    }

    @Test
    fun `a saved title bar above the screen comes back down`() {
        val m = memory(small, saved = at(-88, -40))
        assertEquals(DpSize(1024.dp, 720.dp), m.size)
        assertEquals(WindowPosition((-88).dp, 0.dp), m.position)
        assertEquals(WindowPosition(0.dp, 25.dp), memory(menuBar, saved = at(0, 0)).position)
    }

    @Test
    fun `a saved place with room stays as it was`() {
        val m = memory(large, saved = at(300, 200, 900, 600))
        assertEquals(DpSize(900.dp, 600.dp), m.size)
        assertEquals(WindowPosition(300.dp, 200.dp), m.position)
    }

    @Test
    fun `a window on the second screen fits that screen`() {
        val m = memory(large, second, saved = at(2600, 10))
        assertEquals(DpSize(1200.dp, 728.dp), m.size)
        assertEquals(WindowPosition(2600.dp, 0.dp), m.position)
    }

    @Test
    fun `a window from a screen that has gone opens in the middle of the main one`() {
        val m = memory(small, saved = at(2600, 10))
        assertEquals(DpSize(1024.dp, 720.dp), m.size)
        assertEquals(middle, m.position)
    }

    @Test
    fun `a saved place that is not a number is left out`() {
        assertEquals(middle, memory(large, saved = mapOf("x" to "NaN", "y" to "10")).position)
    }
}
