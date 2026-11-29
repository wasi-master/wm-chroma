package com.wasimaster.wmchroma.ui.capture

import androidx.compose.ui.graphics.asComposeImageBitmap
import com.wasimaster.wmchroma.Captured
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.capture.Snapshots
import com.wasimaster.wmchroma.compat.Bitmap
import com.wasimaster.wmchroma.compat.Context
import com.wasimaster.wmchroma.compat.Uri
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.res.OwnText
import com.wasimaster.wmchroma.ui.AppHost
import kotlinx.coroutines.CancellationException
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import kotlin.math.roundToInt

/** Reads a picture in sRGB, at no more than [maxSide] pixels on its long side; null when it cannot be read. */
fun decodePicture(bytes: ByteArray, maxSide: Int): Bitmap? = try {
    val image = Image.makeFromEncoded(bytes)
    val k = minOf(1f, maxSide.toFloat() / maxOf(image.width, image.height))
    val w = (image.width * k).roundToInt().coerceAtLeast(1)
    val h = (image.height * k).roundToInt().coerceAtLeast(1)
    val bitmap = org.jetbrains.skia.Bitmap()
    check(bitmap.allocPixels(ImageInfo(w, h, ColorType.N32, ColorAlphaType.PREMUL, ColorSpace.sRGB))) { "No room for $w by $h" }
    bitmap.erase(0)
    Canvas(bitmap).drawImageRect(
        image, Rect.makeWH(image.width.toFloat(), image.height.toFloat()), Rect.makeWH(w.toFloat(), h.toFloat()),
        FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR), null, true,
    )
    Bitmap(bitmap.asComposeImageBitmap())
} catch (_: Exception) {
    null
}

@Suppress("UNUSED_PARAMETER")
fun decodeImage(context: Context, uri: Uri?, maxSide: Int = 1600): Bitmap? = uri?.let { decodePicture(it.file.bytes, maxSide) }

/**
 * Takes a colour from the screen with the platform's own picker, for [take], or a picture of the
 * screen, which [open]s in the snapshot screen to pick from.
 */
suspend fun captureScreen(host: AppHost, open: (String) -> Unit, take: (Colour) -> Unit) {
    val failed = OwnText.captureScreenFailed
    try {
        when (val got = Wiring.platform.captureScreen()) {
            null -> {}
            is Captured.Value -> Parse.colour(got.hex)?.let { host.remember(it, Source.SCREEN); take(it) }
            is Captured.Picture -> {
                // Not made smaller: its pixels are what is being picked from.
                val picture = decodePicture(got.png, maxSide = 16384)
                if (picture == null) host.say(failed) else {
                    Snapshots.last = picture
                    open("capture/snapshot")
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        host.say(failed)
    }
}
