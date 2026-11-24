package com.wasimaster.wmchroma.shell

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A picture of the screen without the screen-share prompt, through `screencap` as the shell
 * user (Shizuku) or root. No status-bar chip, nothing left on disk: the pixels stream straight
 * back. Windows marked secure come out black, as in any screenshot.
 */
object ScreenCap {

    /** What `screencap` without `-p` puts before the pixels. */
    data class Header(val width: Int, val height: Int, val format: Int, val colourSpace: Int, val size: Int)

    /**
     * Reads the raw header: width, height and pixel format as little-endian ints, then (from
     * Android 9) a colour-space int, 1 for sRGB and 2 for Display P3. Its length is whatever is
     * left once the pixels are counted, so either layout reads. Null when [bytes] is not a
     * 4-byte-per-pixel picture this can take.
     */
    fun header(bytes: ByteArray): Header? {
        if (bytes.size < 12) return null
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val w = b.getInt(0)
        val h = b.getInt(4)
        val f = b.getInt(8)
        if (w <= 0 || h <= 0 || w > 16384 || h > 16384) return null
        if (f != FORMAT_RGBA_8888 && f != FORMAT_RGBX_8888) return null
        val pixels = w.toLong() * h * 4
        val size = bytes.size - pixels
        if (size !in 12..16) return null
        val space = if (size >= 16) b.getInt(12) else COLOUR_SPACE_SRGB
        return Header(w, h, f, space, size.toInt())
    }

    /** Takes the picture; null when no shell door is open or the capture failed. */
    suspend fun take(context: Context, display: Int? = null): Bitmap? {
        val arg = display?.let { " -d $it" }.orEmpty()
        val raw = ShellAccess.execBytes(context, "screencap$arg")
        return withContext(Dispatchers.Default) {
            raw?.let { decodeRaw(it) }
                // A format this cannot read raw (a 10-bit panel's, say): let screencap encode it.
                ?: ShellAccess.execBytes(context, "screencap -p$arg")?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        }
    }

    private fun decodeRaw(bytes: ByteArray): Bitmap? = runCatching {
        val h = header(bytes) ?: return null
        val space = ColorSpace.get(if (h.colourSpace == COLOUR_SPACE_P3) ColorSpace.Named.DISPLAY_P3 else ColorSpace.Named.SRGB)
        val bmp = Bitmap.createBitmap(h.width, h.height, Bitmap.Config.ARGB_8888, h.format == FORMAT_RGBA_8888, space)
        // ARGB_8888 is laid out R, G, B, A in memory, which is what screencap sends.
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(bytes, h.size, bytes.size - h.size))
        if (h.format == FORMAT_RGBX_8888) bmp.setHasAlpha(false)
        bmp
    }.getOrNull()

    /** Every sampled pixel black: protected content, which Android hides from screenshots. */
    fun blank(b: Bitmap): Boolean {
        val stepX = maxOf(1, b.width / 24)
        val stepY = maxOf(1, b.height / 48)
        var y = 0
        while (y < b.height) {
            var x = 0
            while (x < b.width) {
                if (b.getPixel(x, y) and 0xFFFFFF != 0) return false
                x += stepX
            }
            y += stepY
        }
        return true
    }

    const val FORMAT_RGBA_8888 = 1
    const val FORMAT_RGBX_8888 = 2
    const val COLOUR_SPACE_SRGB = 1
    const val COLOUR_SPACE_P3 = 2
}
