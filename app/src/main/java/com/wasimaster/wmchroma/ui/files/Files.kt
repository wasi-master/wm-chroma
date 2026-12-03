package com.wasimaster.wmchroma.ui.files

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.formats.Limits
import com.wasimaster.wmchroma.formats.PaletteFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** A file to hand over: its name, type and bytes. */
class OutFile(val name: String, val mime: String, val bytes: ByteArray)

/** Bytes behind [uri], or null when they cannot be read or are larger than a palette file should be. */
fun readUri(context: Context, uri: Uri): Pair<String, ByteArray>? = runCatching {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    } ?: uri.lastPathSegment.orEmpty()
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > Limits.MAX_BYTES * 4) return null
        }
        name to out.toByteArray()
    }
}.getOrNull()

/** Shares [file] through the system sheet, from the app's cache, readable only by the app chosen. */
fun shareFile(context: Context, file: OutFile, title: String) {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val f = File(dir, file.name.replace(Regex("[/\\\\:*?\"<>|]"), "_"))
    f.writeBytes(file.bytes)
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
    val send = Intent(Intent.ACTION_SEND).setType(file.mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, uri)
    context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/**
 * Asks where to save a file and writes it there. Call the returned function with the file;
 * [onDone] hears whether it was written.
 */
@Composable
fun rememberSaver(onDone: (Boolean) -> Unit): (OutFile) -> Unit {
    // The bytes wait in the cache, and only their path in the saved state: the app can be
    // recreated, or its process ended, while the system's picker is open, and a backup is too
    // large for saved state.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val f = pending?.let(::File)
        pending = null
        if (uri == null) { f?.delete(); return@rememberLauncherForActivityResult }
        val resolver = context.contentResolver
        // On the app's own scope, so leaving the screen does not cut the write short.
        Wiring.io.launch {
            val ok = f != null && runCatching { resolver.openOutputStream(uri, "wt")?.use { out -> f.inputStream().use { it.copyTo(out) } } != null }.getOrDefault(false)
            f?.delete()
            // The picker made an empty document; with nothing in it, it should not stay behind.
            if (!ok) runCatching { DocumentsContract.deleteDocument(resolver, uri) }
            withContext(Dispatchers.Main) { onDone(ok) }
        }
    }
    return { f ->
        scope.launch {
            val dir = File(context.cacheDir, "save")
            val path = withContext(Dispatchers.IO) {
                runCatching {
                    dir.mkdirs()
                    dir.listFiles()?.forEach { it.delete() }
                    File.createTempFile("save", null, dir).apply { writeBytes(f.bytes) }.path
                }.getOrNull()
            }
            if (path == null) onDone(false) else { pending = path; launcher.launch(f.name) }
        }
    }
}

/**
 * A swatch sheet as a PDF for printing or sending: A4 pages, four swatches across, each with
 * its name, hex, rgb() and oklch(). As many pages as the palette needs.
 */
fun pdfSheet(p: PaletteFile): ByteArray {
    val pageW = 595; val pageH = 842; val margin = 40f
    val cols = 4; val cellW = (pageW - margin * 2) / cols; val cellH = 176f
    val doc = android.graphics.pdf.PdfDocument()
    val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF555555.toInt(); textSize = 7.5f; typeface = Typeface.MONOSPACE }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22000000; style = Paint.Style.STROKE; strokeWidth = 0.5f }
    val first = ((pageH - margin * 2 - 36) / cellH).toInt() * cols
    val rest = ((pageH - margin * 2) / cellH).toInt() * cols
    var i = 0; var page = 1
    while (i < p.entries.size || page == 1) {
        val pg = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, page).create())
        val c = pg.canvas
        var top = margin
        if (page == 1) { c.drawText(p.name, margin, margin + 18, title); top += 36 }
        val n = if (page == 1) first else rest
        for (k in 0 until n) {
            val e = p.entries.getOrNull(i) ?: break
            val x = margin + (k % cols) * cellW; val y = top + (k / cols) * cellH
            val r = RectF(x, y, x + cellW - 12, y + 100)
            fill.color = e.colour.toArgb()
            c.drawRoundRect(r, 10f, 10f, fill); c.drawRoundRect(r, 10f, 10f, edge)
            val hex = Formats.Hex.write(e.colour)
            c.drawText(e.name.ifBlank { hex }.take(24), x, y + 116, label)
            c.drawText(hex, x, y + 130, mono)
            c.drawText(Formats.Rgb.write(e.colour), x, y + 142, mono)
            c.drawText(Formats.Oklch.write(e.colour), x, y + 154, mono)
            i++
        }
        doc.finishPage(pg)
        page++
        if (p.entries.isEmpty()) break
    }
    return ByteArrayOutputStream().also { doc.writeTo(it); doc.close() }.toByteArray()
}

/**
 * One colour as a card to send: the colour filling most of a 4:5 picture, and under it the name
 * and the values people ask for. Sized for a phone screen and for chat apps' previews.
 */
fun colourCard(c: com.wasimaster.wmchroma.engine.Colour, name: String?): ByteArray {
    val w = 1080; val h = 1350; val band = 390f
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val cv = Canvas(bmp)
    cv.drawColor(android.graphics.Color.WHITE)
    cv.drawRect(0f, 0f, w.toFloat(), h - band, Paint().apply { color = c.toArgb() })
    val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); textSize = 72f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val mid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF333333.toInt(); textSize = 44f }
    val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF555555.toInt(); textSize = 36f; typeface = Typeface.MONOSPACE }
    val x = 72f; var y = h - band + 108f
    val hex = Formats.Hex.write(c)
    cv.drawText(hex, x, y, big); y += 66
    if (!name.isNullOrBlank()) { cv.drawText(name.take(36), x, y, mid); y += 64 }
    cv.drawText(Formats.Rgb.write(c), x, y, mono); y += 50
    cv.drawText(Formats.Oklch.write(c), x, y, mono)
    return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}

/** A swatch sheet as a PNG, drawn the same way as the SVG sheet. */
fun pngSheet(p: PaletteFile): ByteArray {
    val cols = minOf(6, maxOf(1, p.entries.size))
    val rows = (p.entries.size + cols - 1) / cols
    val cw = 320; val ch = 400; val pad = 48
    val w = pad * 2 + cols * cw; val h = pad * 2 + 96 + rows * ch
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(android.graphics.Color.WHITE)
    val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); textSize = 48f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt(); textSize = 30f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF555555.toInt(); textSize = 26f; typeface = Typeface.MONOSPACE }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    c.drawText(p.name, pad.toFloat(), pad + 48f, title)
    p.entries.forEachIndexed { i, e ->
        val x = pad + (i % cols) * cw.toFloat(); val y = pad + 96 + (i / cols) * ch.toFloat()
        fill.color = e.colour.toArgb()
        c.drawRoundRect(RectF(x, y, x + cw - 32, y + ch - 144), 32f, 32f, fill)
        val hex = Formats.Hex.write(e.colour)
        c.drawText(e.name.ifBlank { hex }.take(18), x, y + ch - 96, label)
        c.drawText(hex, x, y + ch - 56, mono)
    }
    return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
