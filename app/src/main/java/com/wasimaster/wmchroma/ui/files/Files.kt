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
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.formats.Limits
import com.wasimaster.wmchroma.formats.PaletteFile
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
    var pending by remember { mutableStateOf<OutFile?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val f = pending
        pending = null
        if (uri == null || f == null) return@rememberLauncherForActivityResult
        val ok = runCatching { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(f.bytes) } != null }.getOrDefault(false)
        onDone(ok)
    }
    return { f -> pending = f; launcher.launch(f.name) }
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
