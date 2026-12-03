package com.wasimaster.wmchroma.ui.pickers

import android.graphics.Bitmap
import android.graphics.ColorSpace
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.wasimaster.wmchroma.engine.Gamut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * RGBA bytes from the engine's renderers into a bitmap that carries the gamut's colour space.
 * `setPixels` would treat the values as sRGB and convert them; copying the buffer keeps Display
 * P3 values as they are, and for sRGB too it is one copy with no repacking. The renderers' pixels
 * are opaque or fully transparent (all zero), so they are already premultiplied.
 */
fun rgbaToBitmap(bytes: ByteArray, w: Int, h: Int, gamut: Gamut): ImageBitmap {
    val space = when (gamut) {
        Gamut.DISPLAY_P3 -> ColorSpace.get(ColorSpace.Named.DISPLAY_P3)
        Gamut.REC2020 -> ColorSpace.get(ColorSpace.Named.BT2020)
        Gamut.SRGB -> ColorSpace.get(ColorSpace.Named.SRGB)
    }
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888, true, space)
    bmp.copyPixelsFromBuffer(ByteBuffer.wrap(bytes, 0, w * h * 4))
    // Starts the upload to the GPU now, on the render thread, instead of at the first frame that draws it.
    bmp.prepareToDraw()
    return bmp.asImageBitmap()
}

/** Half-float bits (RGBA, from [com.wasimaster.wmchroma.engine.image.PlaneRenderer.renderHalf]) into a linear extended sRGB bitmap. */
fun halvesToBitmap(halves: ShortArray, w: Int, h: Int): ImageBitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGBA_F16, true, ColorSpace.get(ColorSpace.Named.LINEAR_EXTENDED_SRGB))
    bmp.copyPixelsFromBuffer(java.nio.ShortBuffer.wrap(halves, 0, w * h * 4))
    bmp.prepareToDraw()
    return bmp.asImageBitmap()
}

/**
 * True when the window can show more than 8 bits a channel (wide colour mode gives it a 10-bit
 * or half-float surface): pickers then draw their planes and tracks as half-float images, so a
 * deep panel shows smooth ramps without steps.
 */
val LocalDeepColour = staticCompositionLocalOf { false }

/** Linear-light extended sRGB floats (RGBA, from the engine's linear renderers) into a half-float bitmap. */
fun linearToBitmap(floats: FloatArray, w: Int, h: Int): ImageBitmap {
    // Half.toHalf gives the half-float's bits as a Short, which is what the buffer holds.
    @Suppress("HalfFloat")
    val halves = ShortArray(w * h * 4) { android.util.Half.toHalf(floats[it]) }
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGBA_F16, true, ColorSpace.get(ColorSpace.Named.LINEAR_EXTENDED_SRGB))
    bmp.copyPixelsFromBuffer(java.nio.ShortBuffer.wrap(halves))
    return bmp.asImageBitmap()
}

/**
 * Renders [key] into an image (or an image with what it shows) off the main thread, always the latest key and never more than
 * one at a time: while one render runs, newer keys are conflated into the next. A drag never
 * waits for a frame, and a frame never shows a picture older than the one before it.
 */
@Composable
fun <K, T : Any> rememberRendered(key: K, render: (K) -> T?): State<T?> {
    val keyState: MutableState<K> = remember { mutableStateOf(key) }
    keyState.value = key
    val out = remember { mutableStateOf<T?>(null) }
    LaunchedEffect(Unit) {
        snapshotFlow { keyState.value }.conflate().collect { k ->
            out.value = withContext(Dispatchers.Default) { runCatching { render(k) }.getOrNull() } ?: out.value
        }
    }
    return out
}
