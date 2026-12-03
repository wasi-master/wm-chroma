package com.wasimaster.wmchroma.engine

import com.wasimaster.wmchroma.engine.art.Frame
import com.wasimaster.wmchroma.engine.art.PictureSizes
import com.wasimaster.wmchroma.engine.art.PixelSize
import com.wasimaster.wmchroma.engine.art.SizeChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wallpaper sizes: this screen's to begin with, and always ones that can be made. */
class PictureSizeTest {
    private val phone = PixelSize(1220, 2712)
    private val monitor = PixelSize(2560, 1440)

    @Test fun startsAtTheScreensOwnSize() {
        assertEquals(phone, SizeChoice(wide = phone.wide).size(phone))
        assertEquals(monitor, SizeChoice(wide = monitor.wide).size(monitor))
    }

    @Test fun followsTheScreenWhenItChanges() {
        val unfolded = PixelSize(1812, 2176)
        assertEquals(unfolded, SizeChoice().size(unfolded))
    }

    @Test fun ratiosMakeTheSizesScreensAreSoldIn() {
        fun size(f: Frame, short: Int) = SizeChoice(f, short, wide = true).size(phone)
        assertEquals(PixelSize(1920, 1080), size(Frame.R16_9, 1080))
        assertEquals(PixelSize(3840, 2160), size(Frame.R16_9, 2160))
        assertEquals(PixelSize(2560, 1600).aspect, size(Frame.R16_10, 1440).aspect, 1e-9)
        assertEquals(PixelSize(3440, 1440), size(Frame.R21_9, 1440))
        assertEquals(PixelSize(5120, 1440), size(Frame.R32_9, 1440))
        assertEquals(PixelSize(1080, 2340), SizeChoice(Frame.R195_9, 1080).size(phone))
    }

    @Test fun everyChoiceCanBeMadeAndIsItsOwnSize() {
        for (f in Frame.entries) for (screen in listOf(phone, monitor, PixelSize(480, 800), PixelSize(6016, 3384))) {
            val all = PictureSizes.choices(f, screen)
            assertTrue("$f on $screen", all.isNotEmpty())
            for (s in all) {
                assertTrue("$f: $s", PictureSizes.allowed(s) && !s.wide)
                assertEquals(s, SizeChoice(f, s.short).size(screen).takeUnless { f == Frame.CUSTOM } ?: s)
            }
        }
    }

    @Test fun aShapeTooLongForTheResolutionTakesTheMostItCan() {
        assertEquals(PixelSize(5120, 1440), SizeChoice(Frame.R32_9, 2160, wide = true).size(phone))
    }

    @Test fun aScreenPastTheLimitIsFittedToIt() {
        val s = PictureSizes.fitted(PixelSize(6016, 3384))
        assertTrue(PictureSizes.allowed(s))
        assertTrue(s.sameShape(PixelSize(6016, 3384)))
        assertEquals(monitor, PictureSizes.fitted(monitor))
    }

    @Test fun customSizesAreLimited() {
        assertTrue(PictureSizes.allowed(PixelSize(5120, 2880)))
        assertFalse(PictureSizes.allowed(PixelSize(5120, 2881)))
        assertFalse(PictureSizes.allowed(PixelSize(5121, 1000)))
        assertFalse(PictureSizes.allowed(PixelSize(239, 1000)))
        assertFalse(PictureSizes.allowed(PixelSize(0, 0)))
        assertEquals(PixelSize(1234, 567), SizeChoice(Frame.CUSTOM, custom = PixelSize(1234, 567)).size(phone))
    }

    @Test fun aPreviewKeepsTheShape() {
        assertEquals(PixelSize(853, 480), PixelSize(1920, 1080).within(480, 1600))
        assertEquals(PixelSize(1600, 450), PixelSize(5120, 1440).within(480, 1600))
    }
}
