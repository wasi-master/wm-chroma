package com.wasimaster.wmchroma.desktop

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Toolkit
import java.nio.file.Files
import java.nio.file.Path

/** desktop.json: the window's place and size on this machine. */
internal class WindowMemory(private val path: Path, findScreens: () -> List<Rectangle> = ::usableScreens) {
    /** What windows may cover of each screen, the main one first. */
    private val screens: List<Rectangle> by lazy(findScreens)

    private val values: MutableMap<String, String> = try {
        if (Files.exists(path)) JsonMap.parse(Files.readString(path))?.toMutableMap() ?: LinkedHashMap() else LinkedHashMap()
    } catch (e: Exception) {
        LinkedHashMap()
    }

    val placement: WindowPlacement
        get() = if (values["maximized"] == "true") WindowPlacement.Maximized else WindowPlacement.Floating

    /** The size it had, or the first one, cut to fit the screen it opens on. */
    val size: DpSize
        get() {
            val w = values["width"]?.toFloatOrNull()
            val h = values["height"]?.toFloatOrNull()
            val (width, height) = if (w != null && h != null && w >= MIN_WIDTH && h >= MIN_HEIGHT) w to h else WIDTH to HEIGHT
            val screen = savedScreen(width) ?: screens.firstOrNull() ?: return DpSize(width.dp, height.dp)
            return DpSize(width.coerceAtMost(screen.width.toFloat()).dp, height.coerceAtMost(screen.height.toFloat()).dp)
        }

    /**
     * Where the window was, if its top is still on a screen (a monitor may have gone); else the
     * middle of the main one. Never above the screen's top, where the title bar could not be reached.
     */
    val position: WindowPosition
        get() {
            val (x, y) = saved() ?: return WindowPosition.Aligned(Alignment.Center)
            val screen = savedScreen(size.width.value) ?: return WindowPosition.Aligned(Alignment.Center)
            val lowest = (screen.y + screen.height - size.height.value).coerceAtLeast(screen.y.toFloat())
            return WindowPosition(x.dp, y.coerceIn(screen.y.toFloat(), lowest).dp)
        }

    private fun saved(): Pair<Float, Float>? {
        val x = values["x"]?.toFloatOrNull() ?: return null
        val y = values["y"]?.toFloatOrNull() ?: return null
        return (x to y).takeIf { x.isFinite() && y.isFinite() }
    }

    /** The screen with most of the top of a window [width] wide, where the last one was. */
    private fun savedScreen(width: Float): Rectangle? {
        val (x, y) = saved() ?: return null
        // Taller than a title bar, so a window whose title bar is above the screen comes back down.
        val reach = Rectangle(x.toInt(), y.toInt(), width.toInt().coerceAtLeast(100), 200)
        return screens.filter { it.intersects(reach) }.maxByOrNull { it.intersection(reach).let { r -> r.width.toLong() * r.height } }
    }

    /** Takes the window's place and size from [state]; a maximised window keeps the size it will go back to. */
    fun remember(state: WindowState) {
        synchronized(this) {
            values["maximized"] = (state.placement == WindowPlacement.Maximized).toString()
            if (state.placement == WindowPlacement.Floating) {
                val position = state.position
                if (position is WindowPosition.Absolute) {
                    values["x"] = position.x.value.toString()
                    values["y"] = position.y.value.toString()
                }
                val w = state.size.width.value
                val h = state.size.height.value
                if (!w.isNaN() && !h.isNaN()) {
                    values["width"] = w.toString()
                    values["height"] = h.toString()
                }
            }
        }
        save()
    }

    fun save() {
        val text = synchronized(this) { JsonMap.encode(values) }
        try {
            FileIo.writeAtomic(path, text.toByteArray(Charsets.UTF_8))
        } catch (e: Exception) {
            log("Could not write desktop.json: ${e.javaClass.simpleName}")
        }
    }

    companion object {
        const val WIDTH = 1200f
        const val HEIGHT = 800f
        const val MIN_WIDTH = 480f
        const val MIN_HEIGHT = 360f
    }
}

/** Each screen without its taskbar, Dock or menu bar, the main one first. None if they can't be read. */
private fun usableScreens(): List<Rectangle> = try {
    val env = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val main = env.defaultScreenDevice
    env.screenDevices.sortedByDescending { it == main }.map { device ->
        val config = device.defaultConfiguration
        val bars = Toolkit.getDefaultToolkit().getScreenInsets(config)
        config.bounds.let { Rectangle(it.x + bars.left, it.y + bars.top, it.width - bars.left - bars.right, it.height - bars.top - bars.bottom) }
    }
} catch (e: Exception) {
    emptyList()
}
