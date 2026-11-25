package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.format.sameIn8Bit
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

/**
 * A palette as one short line, for a QR code or a message:
 * `https://wmchroma.pages.dev/p#1/Name/c96b4a,e3c9a0`. The page there shows the palette to
 * anyone without the app and opens it in WM Chroma for those with it; the palette rides in the
 * fragment, which a browser never sends, so no server sees it. The older `wmchroma:1/...` form
 * is still read.
 *
 * Each colour is six hex digits (eight with alpha), or, when it lies outside sRGB, `o` and its
 * OKLCH coordinates joined by `_`, so a wide-gamut colour survives the trip. Swatch names are
 * left out to keep the code small enough to scan.
 */
object ShareCode {
    const val PREFIX = "wmchroma:"

    /** The web page that shows a shared palette; the code follows the `#`. */
    const val WEB = "https://wmchroma.pages.dev/p#"

    /** Where the code starts in a link to [WEB], with or without its scheme or a slash before the `#`. */
    private val WEB_MARK = Regex("""wmchroma\.pages\.dev/p/?#""")

    /** The palette as a link to the web page. */
    fun encode(name: String, colours: List<Colour>): String = WEB + body(name, colours)

    /** The palette as a `wmchroma:` code, for apps that will not open web links. */
    fun encodeCode(name: String, colours: List<Colour>): String = PREFIX + body(name, colours)

    private fun body(name: String, colours: List<Colour>): String {
        val list = colours.take(64).joinToString(",") { token(it) }
        return "1/${URLEncoder.encode(name.take(60), "UTF-8").replace("+", "%20")}/$list"
    }

    /** True when [text] holds a share code or link somewhere in it. */
    fun mentions(text: String): Boolean = text.contains(PREFIX) || WEB_MARK.containsMatchIn(text)

    private fun token(c: Colour): String {
        val argb = c.toArgb()
        val back = Colour.fromArgb(argb)
        val exact = c.inGamut(com.wasimaster.wmchroma.engine.Gamut.SRGB, 1e-4) && sameIn8Bit(c, back)
        if (exact) {
            val rgb = "%06x".format(Locale.ROOT, argb and 0xFFFFFF)
            val a = (argb ushr 24) and 0xFF
            return if (a == 255) rgb else rgb + "%02x".format(Locale.ROOT, a)
        }
        val o = c.to(Space.OKLCH)
        fun n(v: Double, d: Int) = "%.${d}f".format(Locale.ROOT, v).trimEnd('0').trimEnd('.')
        val parts = mutableListOf(n(o.c1, 4), n(o.c2, 4), if (o.c3.isNaN()) "n" else n(o.c3, 2))
        if (c.alpha < 1) parts += n(c.alpha, 3)
        return "o" + parts.joinToString("_")
    }

    /** The palette in a code, or null when [text] is not one. Accepts the code anywhere in the text. */
    fun decode(text: String): PaletteFile? {
        val web = WEB_MARK.find(text)
        val at = text.indexOf(PREFIX)
        val start = when {
            web != null && (at < 0 || web.range.first < at) -> web.range.last + 1
            at >= 0 -> at + PREFIX.length
            else -> return null
        }
        val code = text.substring(start).takeWhile { !it.isWhitespace() }
        val parts = code.split('/')
        if (parts.size < 3 || parts[0] != "1") return null
        val name = runCatching { URLDecoder.decode(parts[1], "UTF-8") }.getOrDefault("Shared").take(Limits.MAX_NAME)
        val colours = parts[2].split(',').take(256).mapNotNull { colourOf(it) }
        if (colours.isEmpty()) return null
        return PaletteFile(name.ifBlank { "Shared" }, colours.map { Entry("", it) })
    }

    private fun colourOf(t: String): Colour? {
        if (t.startsWith("o")) {
            val v = t.drop(1).split('_')
            if (v.size !in 3..4) return null
            val l = v[0].toDoubleOrNull() ?: return null
            val c = v[1].toDoubleOrNull() ?: return null
            val h = if (v[2] == "n") Double.NaN else v[2].toDoubleOrNull() ?: return null
            val a = v.getOrNull(3)?.toDoubleOrNull() ?: 1.0
            if (l !in 0.0..1.0 || c !in 0.0..0.5 || a !in 0.0..1.0) return null
            return Colour(Space.OKLCH, l, c, h, a)
        }
        if (t.length != 6 && t.length != 8) return null
        val v = t.toLongOrNull(16) ?: return null
        val argb = if (t.length == 6) (0xFF000000L or v).toInt() else (((v and 0xFF) shl 24) or (v ushr 8)).toInt()
        return Colour.fromArgb(argb)
    }
}
