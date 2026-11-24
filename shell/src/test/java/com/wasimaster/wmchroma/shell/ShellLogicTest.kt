package com.wasimaster.wmchroma.shell

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ShellLogicTest {

    /** What an OPPO on Android 15 held, wallpaper colours with its own extra key. */
    private val oppo = """{"android.theme.customization.color_source":"home_wallpaper","android.theme.customization.theme_style":"VIBRANT","android.theme.customization.color_index":0,"android.theme.customization.system_palette":"FF738099","android.theme.customization.accent_color":"FF738099","_applied_timestamp":1786344092336,"material_you_overlay_enable":1}"""

    private fun obj(s: String) = Json.parseToJsonElement(s).jsonObject
    private fun str(s: String, k: String) = obj(s)[k]?.jsonPrimitive?.content

    @Test fun composeSetsSeedStyleAndPresetKeepingOemKeys() {
        val out = SystemColours.compose(oppo, 0xFF1E5BC6.toInt(), "EXPRESSIVE", 42L)
        assertEquals("preset", str(out, "android.theme.customization.color_source"))
        assertEquals("EXPRESSIVE", str(out, "android.theme.customization.theme_style"))
        assertEquals("FF1E5BC6", str(out, "android.theme.customization.system_palette"))
        assertEquals("FF1E5BC6", str(out, "android.theme.customization.accent_color"))
        assertEquals("42", str(out, "_applied_timestamp"))
        assertEquals("1", str(out, "material_you_overlay_enable"))
        assertNull(obj(out)["android.theme.customization.color_index"])
    }

    @Test fun composeFromNothingAndOpaqueSeed() {
        val out = SystemColours.compose(null, 0x00123456, "TONAL_SPOT", 1L)
        assertEquals("FF123456", str(out, "android.theme.customization.system_palette"))
        assertEquals(SystemColours.compose("null", 0x123456, "TONAL_SPOT", 1L), out)
    }

    @Test fun readUnderstandsBothSources() {
        val wall = SystemColours.read(oppo)
        assertTrue(wall.fromWallpaper)
        assertEquals(0xFF738099.toInt(), wall.seed)
        val preset = SystemColours.read(SystemColours.compose(oppo, 0xFFA4452C.toInt(), "VIBRANT", 1L))
        assertFalse(preset.fromWallpaper)
        assertEquals(0xFFA4452C.toInt(), preset.seed)
        assertEquals("VIBRANT", preset.style)
        assertTrue(SystemColours.read(null).fromWallpaper)
        assertTrue(SystemColours.read("not json").fromWallpaper)
    }

    @Test fun restorePutsBackupBackWithNewStamp() {
        val changed = SystemColours.compose(oppo, 0xFF00FF00.toInt(), "VIBRANT", 5L)
        val back = SystemColours.restored(changed, oppo, 99L)
        assertEquals("home_wallpaper", str(back, "android.theme.customization.color_source"))
        assertEquals("FF738099", str(back, "android.theme.customization.system_palette"))
        assertEquals("99", str(back, "_applied_timestamp"))
    }

    @Test fun restoreWithoutBackupHandsBackToWallpaper() {
        val changed = SystemColours.compose(oppo, 0xFF00FF00.toInt(), "VIBRANT", 5L)
        val back = SystemColours.restored(changed, null, 7L)
        assertEquals("home_wallpaper", str(back, "android.theme.customization.color_source"))
        assertNull(obj(back)["android.theme.customization.system_palette"])
        assertEquals("1", str(back, "material_you_overlay_enable"))
        assertEquals("home_wallpaper", str(SystemColours.restored(null, null, 1L), "android.theme.customization.color_source"))
    }

    @Test fun stylesMapToSystemUiNames() {
        assertEquals("SPRITZ", SystemColours.styleName("NEUTRAL"))
        assertEquals("CONTENT", SystemColours.styleName("FIDELITY"))
        assertEquals("MONOCHROMATIC", SystemColours.styleName("MONOCHROME", 34))
        assertEquals("SPRITZ", SystemColours.styleName("MONOCHROME", 32))
        assertEquals("FRUIT_SALAD", SystemColours.styleName("FRUIT_SALAD"))
        assertEquals("TONAL_SPOT", SystemColours.styleName("whatever"))
    }

    @Test fun filterReadsOnlySimulations() {
        assertEquals("deutan", PhoneFilter.kindOf("1", "2"))
        assertEquals("achroma", PhoneFilter.kindOf("1", "0"))
        assertNull(PhoneFilter.kindOf("0", "2"))
        assertNull(PhoneFilter.kindOf("1", "12"))
        assertNull(PhoneFilter.kindOf(null, null))
        assertEquals(3, PhoneFilter.modeOf("tritan"))
        assertNull(PhoneFilter.modeOf("none"))
    }

    private fun raw(w: Int, h: Int, format: Int, space: Int?): ByteArray {
        val head = if (space == null) 12 else 16
        val b = ByteBuffer.allocate(head + w * h * 4).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(w).putInt(h).putInt(format)
        if (space != null) b.putInt(space)
        return b.array()
    }

    @Test fun screencapHeaderBothLayouts() {
        // The OPPO's own: 1080 by 2400, RGBA_8888, sRGB, 16-byte header.
        val h = ScreenCap.header(raw(1080, 2400, 1, 1))!!
        assertEquals(16, h.size)
        assertEquals(1080, h.width)
        assertEquals(ScreenCap.COLOUR_SPACE_SRGB, h.colourSpace)
        val old = ScreenCap.header(raw(4, 3, 2, null))!!
        assertEquals(12, old.size)
        assertEquals(ScreenCap.COLOUR_SPACE_SRGB, old.colourSpace)
        assertEquals(ScreenCap.COLOUR_SPACE_P3, ScreenCap.header(raw(4, 3, 1, 2))!!.colourSpace)
    }

    @Test fun screencapHeaderRefusesWhatItCannotRead() {
        assertNull(ScreenCap.header(raw(4, 3, 43, 1)))
        assertNull(ScreenCap.header(ByteArray(8)))
        assertNull(ScreenCap.header(raw(4, 3, 1, 1).copyOf(40)))
    }

    @Test fun quoteSurvivesQuotes() {
        assertEquals("'a'\\''b'", ShellAccess.quote("a'b"))
        assertEquals("'{\"k\":\"v w\"}'", ShellAccess.quote("{\"k\":\"v w\"}"))
    }
}
