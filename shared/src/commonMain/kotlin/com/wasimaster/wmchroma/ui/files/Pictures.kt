package com.wasimaster.wmchroma.ui.files

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** This picture as a PNG or, with [jpegQuality], a JPEG. */
fun ImageBitmap.encoded(jpegQuality: Int? = null): ByteArray {
    val image = Image.makeFromBitmap(asSkiaBitmap())
    val data = if (jpegQuality == null) image.encodeToData(EncodedImageFormat.PNG) else image.encodeToData(EncodedImageFormat.JPEG, jpegQuality)
    return checkNotNull(data) { "The picture could not be encoded" }.bytes
}

// Compose's fonts, since Skia has none of its own to fall back on in a browser. Slow to make, and
// wallpapers have no text, so only the first picture that writes something makes it.
// Pictures are drawn on several threads and its cache is for one, so it keeps none.
private val measurer by lazy { TextMeasurer(createFontFamilyResolver(), Density(1f, 1f), LayoutDirection.Ltr, cacheSize = 0) }

/** Draws a picture [w] by [h] pixels, where 1 sp is one pixel. */
internal fun drawPicture(w: Int, h: Int, draw: PictureScope.() -> Unit): ImageBitmap {
    val bitmap = ImageBitmap(w, h)
    val density = Density(1f, 1f)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bitmap), Size(w.toFloat(), h.toFloat())) {
        PictureScope(this).draw()
    }
    return bitmap
}

internal fun drawPng(w: Int, h: Int, draw: PictureScope.() -> Unit): ByteArray = drawPicture(w, h, draw).encoded()

internal class PictureScope(drawing: DrawScope) : DrawScope by drawing {
    /** [text] on one line with its baseline at [y], as Android's `drawText` places it. */
    fun line(text: String, x: Float, y: Float, size: Float, colour: Color, bold: Boolean = false, mono: Boolean = false) {
        val style = TextStyle(
            color = colour, fontSize = size.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
        )
        val laid: TextLayoutResult = measurer.measure(text, style, softWrap = false, maxLines = 1)
        drawText(laid, topLeft = Offset(x, y - laid.firstBaseline))
    }
}
