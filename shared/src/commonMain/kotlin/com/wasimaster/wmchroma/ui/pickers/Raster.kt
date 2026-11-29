package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.platform.halfBits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

// The phone's Raster.kt over Skia.

private fun bitmapOf(bytes: ByteArray, w: Int, h: Int, type: ColorType, space: ColorSpace, pixelBytes: Int): ImageBitmap {
    val bmp = Bitmap()
    check(bmp.installPixels(ImageInfo(w, h, type, ColorAlphaType.PREMUL, space), bytes, w * pixelBytes)) { "No $w by $h bitmap" }
    return bmp.asComposeImageBitmap()
}

/**
 * RGBA bytes from the engine's renderers into a bitmap that carries the gamut's colour space.
 * Their pixels are opaque or fully transparent, so they are already premultiplied. Pictures are
 * only made in sRGB and Display P3; Rec. 2020 is drawn as outlines.
 */
fun rgbaToBitmap(bytes: ByteArray, w: Int, h: Int, gamut: Gamut): ImageBitmap {
    val space = when (gamut) {
        Gamut.SRGB -> ColorSpace.sRGB
        Gamut.DISPLAY_P3 -> ColorSpace.displayP3
        Gamut.REC2020 -> throw IllegalArgumentException("No Rec. 2020 pictures")
    }
    return bitmapOf(bytes, w, h, ColorType.RGBA_8888, space, 4)
}

/** Half-float bits (RGBA) into a linear sRGB bitmap, whose values may pass 0 and 1. */
fun halvesToBitmap(halves: ShortArray, w: Int, h: Int): ImageBitmap {
    // Skia takes bytes, low one first.
    val bytes = ByteArray(w * h * 8)
    for (i in 0 until w * h * 4) {
        val v = halves[i].toInt()
        bytes[i * 2] = v.toByte()
        bytes[i * 2 + 1] = (v shr 8).toByte()
    }
    return bitmapOf(bytes, w, h, ColorType.RGBA_F16, ColorSpace.sRGBLinear, 8)
}

/** Linear-light extended sRGB floats (RGBA) into a half-float bitmap. */
fun linearToBitmap(floats: FloatArray, w: Int, h: Int): ImageBitmap =
    halvesToBitmap(ShortArray(w * h * 4) { halfBits(floats[it]) }, w, h)

/** True when the window can show more than 8 bits a channel. */
val LocalDeepColour = staticCompositionLocalOf { false }

/**
 * Renders [key] off the main thread where there is another, always the latest key and never more
 * than one at a time: while one render runs, newer keys are conflated into the next.
 */
@Composable
fun <K, T : Any> rememberRendered(key: K, render: (K) -> T?): State<T?> {
    val keyState = remember { mutableStateOf(key) }
    keyState.value = key
    val out = remember { mutableStateOf<T?>(null) }
    LaunchedEffect(Unit) {
        snapshotFlow { keyState.value }.conflate().collect { k ->
            out.value = withContext(Dispatchers.Default) { runCatching { render(k) }.getOrNull() } ?: out.value
        }
    }
    return out
}
