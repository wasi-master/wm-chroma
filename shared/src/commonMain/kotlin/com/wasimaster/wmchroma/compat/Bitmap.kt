package com.wasimaster.wmchroma.compat

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.wasimaster.wmchroma.ui.files.encoded
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/** Android's Bitmap as the screens use it: a picture made whole from its pixels, read back and kept. */
class Bitmap(internal val image: ImageBitmap) {
    val width: Int get() = image.width
    val height: Int get() = image.height

    /** Fills [into] with ARGB pixels, not premultiplied, as Android does. */
    fun getPixels(into: IntArray, offset: Int, stride: Int, x: Int, y: Int, width: Int, height: Int) =
        image.readPixels(into, x, y, width, height, offset, stride)

    fun png(): ByteArray = image.encoded()

    /** Android frees a bitmap's pixels early; here the garbage collector does it. */
    fun recycle() {}
    fun jpeg(quality: Int): ByteArray = image.encoded(quality)

    enum class Config { ARGB_8888 }

    companion object {
        /** A picture of [pixels], ARGB and not premultiplied. */
        @Suppress("UNUSED_PARAMETER")
        fun createBitmap(pixels: IntArray, width: Int, height: Int, config: Config): Bitmap {
            val bytes = ByteArray(width * height * 4)
            for (i in 0 until width * height) {
                val p = pixels[i]
                val a = p ushr 24
                // Skia wants the colours already multiplied by the alpha.
                fun channel(shift: Int): Byte = ((((p shr shift) and 0xFF) * a + 127) / 255).toByte()
                bytes[i * 4] = channel(16)
                bytes[i * 4 + 1] = channel(8)
                bytes[i * 4 + 2] = channel(0)
                bytes[i * 4 + 3] = a.toByte()
            }
            val bitmap = org.jetbrains.skia.Bitmap()
            check(bitmap.installPixels(ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB), bytes, width * 4)) {
                "No $width by $height bitmap"
            }
            return Bitmap(bitmap.asComposeImageBitmap())
        }
    }
}

fun Bitmap.asImageBitmap(): ImageBitmap = image
