package com.wasimaster.wmchroma

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.art.Template
import com.wasimaster.wmchroma.engine.art.Wallpaper
import com.wasimaster.wmchroma.engine.art.WallpaperSpec
import com.wasimaster.wmchroma.ui.common.drawScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperTest {
    private val palette = listOf(0xFFCB6440, 0xFF9A8700, 0xFF0097BD, 0xFF777AD8).map { Colour.fromArgb(it.toInt()) }

    @Test
    fun `every template draws at the size of its card`() {
        for (t in Template.entries) for (grain in listOf(false, true)) {
            val b = drawScene(Wallpaper.scene(WallpaperSpec(t, 7), palette, 3200.0 / 1440), 96, grain)
            val pixels = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
            assertEquals("${t.id}, across", 96, b.width)
            assertTrue("${t.id} covers the picture", pixels.all { it ushr 24 == 0xFF })
            assertTrue("${t.id} has more than one colour", pixels.distinct().size > 1)
        }
    }

    @Test
    fun `a wide picture fills its size, and the part of it an upright screen shows`() {
        for (t in Template.entries) for ((w, h) in listOf(320 to 180, 90 to 200)) {
            val b = drawScene(Wallpaper.scene(WallpaperSpec(t, 7), palette, 180.0 / 320), w, h = h)
            val pixels = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
            assertEquals("${t.id}, across", w, b.width)
            assertEquals("${t.id}, down", h, b.height)
            assertTrue("${t.id} covers $w by $h", pixels.all { it ushr 24 == 0xFF })
        }
    }
}
