package com.wasimaster.wmchroma.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.compat.Context
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.formats.PaletteFile
import com.wasimaster.wmchroma.ui.lastHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// The phone's Files.kt: the same files and pictures, saved through the platform.

/** A file to hand over: its name, type and bytes. */
class OutFile(val name: String, val mime: String, val bytes: ByteArray)

/** True when saved, false when it could not be, null when the person cancelled. */
private suspend fun save(file: OutFile): Boolean? = try {
    if (Wiring.platform.saveFile(file.name.replace(Regex("""[/\\:*?"<>|]"""), "_"), file.mime, file.bytes)) true else null
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    false
}

/** With no share sheet, a file to share is saved. */
@Suppress("UNUSED_PARAMETER")
fun shareFile(context: Context, file: OutFile, title: String) {
    Wiring.io.launch { if (save(file) == false) lastHost?.say(context.getString(R.string.save_failed)) }
}

/** Asks where to save the file it is called with. [onDone] hears whether it was written, and nothing if the person cancels. */
@Composable
fun rememberSaver(onDone: (Boolean) -> Unit): (OutFile) -> Unit {
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    return { file -> scope.launch { save(file)?.let { done(it) } } }
}

private val INK = Color(0xFF111111)
private val SOFT = Color(0xFF555555)

/**
 * One colour as a card to send: the colour filling most of a 4:5 picture, and under it the name
 * and the values people ask for. Sized for a phone screen and for chat apps' previews.
 */
fun colourCard(c: Colour, name: String?): ByteArray {
    val w = 1080; val h = 1350; val band = 390f
    return drawPng(w, h) {
        drawRect(Color.White)
        drawRect(Color(c.toArgb()), size = Size(w.toFloat(), h - band))
        val x = 72f; var y = h - band + 108f
        line(Formats.Hex.write(c), x, y, 72f, INK, bold = true); y += 66
        if (!name.isNullOrBlank()) { line(name.take(36), x, y, 44f, Color(0xFF333333)); y += 64 }
        line(Formats.Rgb.write(c), x, y, 36f, SOFT, mono = true); y += 50
        line(Formats.Oklch.write(c), x, y, 36f, SOFT, mono = true)
    }
}

/** A swatch sheet as a PNG, drawn the same way as the SVG sheet. */
fun pngSheet(p: PaletteFile): ByteArray = sheetPicture(p).encoded()

internal fun sheetPicture(p: PaletteFile): ImageBitmap {
    val cols = minOf(6, maxOf(1, p.entries.size))
    val rows = (p.entries.size + cols - 1) / cols
    val cw = 320; val ch = 400; val pad = 48
    return drawPicture(pad * 2 + cols * cw, pad * 2 + 96 + rows * ch) {
        drawRect(Color.White)
        line(p.name, pad.toFloat(), pad + 48f, 48f, INK, bold = true)
        p.entries.forEachIndexed { i, e ->
            val x = pad + (i % cols) * cw.toFloat(); val y = pad + 96 + (i / cols) * ch.toFloat()
            drawRoundRect(Color(e.colour.toArgb()), Offset(x, y), Size(cw - 32f, ch - 144f), CornerRadius(32f))
            val hex = Formats.Hex.write(e.colour)
            line(e.name.ifBlank { hex }.take(18), x, y + ch - 96, 30f, INK, bold = true)
            line(hex, x, y + ch - 56, 26f, SOFT, mono = true)
        }
    }
}
