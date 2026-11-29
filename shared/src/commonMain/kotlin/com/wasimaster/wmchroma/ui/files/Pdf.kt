package com.wasimaster.wmchroma.ui.files

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.formats.PaletteFile
import kotlin.math.roundToInt

// The phone's PDF swatch sheet. Android draws its pages with its own PDF library; here one
// layout is written out as PDF and drawn for the preview.

private const val PAGE_W = 595
private const val PAGE_H = 842
private const val MARGIN = 40f
private const val BOX_H = 100f
private const val ROUND = 10f

private enum class Face(val size: Float, val grey: Int) { TITLE(18f, 0x11), LABEL(10f, 0x11), MONO(7.5f, 0x55) }

/** One page's marks, in points from the top left; text sits on the baseline at its y. */
private class Marks {
    class Words(val text: String, val x: Float, val y: Float, val face: Face)
    class Box(val argb: Int, val x: Float, val y: Float, val w: Float)

    val words = ArrayList<Words>()
    val boxes = ArrayList<Box>()
}

private fun pagesOf(p: PaletteFile): List<Marks> {
    val cols = 4
    val cellW = (PAGE_W - MARGIN * 2) / cols
    val cellH = 176f
    val first = ((PAGE_H - MARGIN * 2 - 36) / cellH).toInt() * cols
    val rest = ((PAGE_H - MARGIN * 2) / cellH).toInt() * cols
    val pages = ArrayList<Marks>()
    var i = 0
    do {
        val page = Marks()
        var top = MARGIN
        if (pages.isEmpty()) {
            page.words += Marks.Words(p.name, MARGIN, MARGIN + 18, Face.TITLE)
            top += 36
        }
        for (k in 0 until if (pages.isEmpty()) first else rest) {
            val e = p.entries.getOrNull(i++) ?: break
            val x = MARGIN + (k % cols) * cellW
            val y = top + (k / cols) * cellH
            val hex = Formats.Hex.write(e.colour)
            page.boxes += Marks.Box(e.colour.toArgb(), x, y, cellW - 12)
            page.words += Marks.Words(e.name.ifBlank { hex }.take(24), x, y + 116, Face.LABEL)
            page.words += Marks.Words(hex, x, y + 130, Face.MONO)
            page.words += Marks.Words(Formats.Rgb.write(e.colour), x, y + 142, Face.MONO)
            page.words += Marks.Words(Formats.Oklch.write(e.colour), x, y + 154, Face.MONO)
        }
        pages += page
    } while (i < p.entries.size)
    return pages
}

/** The sheet's pages as pictures, at most [limit] of them, each [width] pixels wide. */
internal fun pdfPages(p: PaletteFile, limit: Int = 12, width: Int = 1080): List<ImageBitmap> {
    val k = width.toFloat() / PAGE_W
    return pagesOf(p).take(limit).map { page ->
        drawPicture(width, (PAGE_H * k).roundToInt()) {
            drawRect(Color.White)
            for (b in page.boxes) {
                val at = Offset(b.x * k, b.y * k)
                val size = Size(b.w * k, BOX_H * k)
                drawRoundRect(Color(b.argb), at, size, CornerRadius(ROUND * k))
                drawRoundRect(Color(0xFFDDDDDD), at, size, CornerRadius(ROUND * k), style = Stroke(0.5f * k))
            }
            for (w in page.words) {
                line(inWinAnsi(w.text), w.x * k, w.y * k, w.face.size * k, Color(w.face.grey, w.face.grey, w.face.grey), bold = w.face != Face.MONO, mono = w.face == Face.MONO)
            }
        }
    }
}

// A PDF's built-in fonts have the Windows Latin letters and no others. These are the ones it
// keeps away from where Unicode has them.
private const val WIN_ANSI = "€\u0000‚ƒ„…†‡ˆ‰Š‹Œ\u0000Ž\u0000\u0000‘’“”•–—˜™š›œ\u0000žŸ"

private fun winAnsi(c: Char): Int = when (c.code) {
    in 0x20..0x7E, in 0xA0..0xFF -> c.code
    0 -> -1
    else -> WIN_ANSI.indexOf(c).let { if (it < 0) -1 else it + 0x80 }
}

/** [text] as the sheet can write it: anything else becomes a question mark. */
private fun inWinAnsi(text: String): String = buildString { for (c in text) append(if (winAnsi(c) >= 0) c else '?') }

private fun n(v: Float): String = fixed(v.toDouble(), 2)

private fun Marks.content(): String = buildString {
    fun up(y: Float) = PAGE_H - y
    for (b in boxes) {
        append(n((b.argb shr 16 and 0xFF) / 255f)).append(' ').append(n((b.argb shr 8 and 0xFF) / 255f)).append(' ').append(n((b.argb and 0xFF) / 255f)).append(" rg\n")
        append("0.87 G 0.5 w\n")
        // How far a quarter circle's control points sit from its ends.
        val c = ROUND * 0.4477f
        val l = b.x; val r = b.x + b.w; val t = b.y; val e = b.y + BOX_H
        fun to(x: Float, y: Float) = n(x) + " " + n(up(y))
        append(to(l + ROUND, t)).append(" m ").append(to(r - ROUND, t)).append(" l ")
        append(to(r - c, t)).append(' ').append(to(r, t + c)).append(' ').append(to(r, t + ROUND)).append(" c ")
        append(to(r, e - ROUND)).append(" l ")
        append(to(r, e - c)).append(' ').append(to(r - c, e)).append(' ').append(to(r - ROUND, e)).append(" c ")
        append(to(l + ROUND, e)).append(" l ")
        append(to(l + c, e)).append(' ').append(to(l, e - c)).append(' ').append(to(l, e - ROUND)).append(" c ")
        append(to(l, t + ROUND)).append(" l ")
        append(to(l, t + c)).append(' ').append(to(l + c, t)).append(' ').append(to(l + ROUND, t)).append(" c b\n")
    }
    for (w in words) {
        val grey = n(w.face.grey / 255f)
        append("BT /").append(if (w.face == Face.MONO) "F2" else "F1").append(' ').append(n(w.face.size)).append(" Tf ")
        append(grey).append(" g ").append(n(w.x)).append(' ').append(n(up(w.y))).append(" Td (")
        for (c in w.text) {
            val code = winAnsi(c).let { if (it < 0) '?'.code else it }
            when {
                c == '(' || c == ')' || c == '\\' -> append('\\').append(c)
                code in 0x20..0x7E -> append(code.toChar())
                else -> append('\\').append(code.toString(8).padStart(3, '0'))
            }
        }
        append(") Tj ET\n")
    }
}

/** A swatch sheet as a PDF, A4, for printing or sending. */
fun pdfSheet(p: PaletteFile): ByteArray {
    val pages = pagesOf(p)
    val objects = ArrayList<String>()
    // 1 and 2 are the catalogue and the page list, 3 and 4 the fonts, then two for each page.
    objects += "<< /Type /Catalog /Pages 2 0 R >>"
    objects += "<< /Type /Pages /Count ${pages.size} /Kids [${pages.indices.joinToString(" ") { "${5 + it * 2} 0 R" }}] >>"
    objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"
    objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>"
    pages.forEachIndexed { i, page ->
        objects += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_W $PAGE_H] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents ${6 + i * 2} 0 R >>"
        val content = page.content()
        objects += "<< /Length ${content.length} >>\nstream\n${content}endstream"
    }
    // All of it is ASCII, so a place in the text is a place in the file.
    val out = StringBuilder("%PDF-1.4\n")
    val at = objects.mapIndexed { i, o ->
        out.length.also { out.append(i + 1).append(" 0 obj\n").append(o).append("\nendobj\n") }
    }
    val table = out.length
    out.append("xref\n0 ").append(objects.size + 1).append("\n0000000000 65535 f \n")
    for (o in at) out.append(o.toString().padStart(10, '0')).append(" 00000 n \n")
    out.append("trailer\n<< /Size ").append(objects.size + 1).append(" /Root 1 0 R >>\nstartxref\n").append(table).append("\n%%EOF\n")
    return out.toString().encodeToByteArray()
}
