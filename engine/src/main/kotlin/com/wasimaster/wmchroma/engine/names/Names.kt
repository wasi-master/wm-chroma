package com.wasimaster.wmchroma.engine.names

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import java.nio.ByteBuffer

/** A named colour and how far it is from what was asked for (OKLab distance × 100). */
data class Named(val name: String, val colour: Colour, val distance: Double)

/**
 * Nearest-name lookup over the packed table that tools/gen_color_names.py writes. Thirty
 * thousand OKLab points in three float arrays: a linear scan is a few hundred microseconds,
 * which needs no tree.
 *
 * The table holds meodai's three lists at once: the full one is what [load] gives, and [bestOf]
 * and [short] are made from it the first time they are asked for.
 */
class Names private constructor(
    private val names: Array<String>,
    private val rgb: IntArray,
    private val l: FloatArray,
    private val a: FloatArray,
    private val b: FloatArray,
    /** Which names are on the best-of list; null for a list that has no smaller ones. */
    private val best: BooleanArray? = null,
    /** The longest best-of name that is also on the short list, in UTF-16 units. */
    private val shortLimit: Int = 0,
) {
    val size: Int get() = names.size

    /** About 5,000 names meodai's editors marked as good. A list with no marks is its own best of. */
    val bestOf: Names by lazy { best?.let { m -> only { m[it] } } ?: this }

    /** The best-of names no longer than the table's short limit (12 characters today), about 3,100. */
    val short: Names by lazy { best?.let { m -> only { m[it] && names[it].length <= shortLimit } } ?: this }

    private fun only(keep: (Int) -> Boolean): Names {
        val ix = names.indices.filter(keep).toIntArray()
        return Names(
            Array(ix.size) { names[ix[it]] }, IntArray(ix.size) { rgb[ix[it]] },
            FloatArray(ix.size) { l[ix[it]] }, FloatArray(ix.size) { a[ix[it]] }, FloatArray(ix.size) { b[ix[it]] },
        )
    }

    fun nearest(c: Colour, k: Int = 1): List<Named> {
        if (names.isEmpty()) return emptyList()
        val ok = c.oklab
        val x = ok.c1.toFloat(); val y = ok.c2.toFloat(); val z = ok.c3.toFloat()
        val n = k.coerceIn(1, 20)
        val bestI = IntArray(n) { -1 }
        val bestD = FloatArray(n) { Float.MAX_VALUE }
        for (i in names.indices) {
            val dl = l[i] - x; val da = a[i] - y; val db = b[i] - z
            val d = dl * dl + da * da + db * db
            if (d >= bestD[n - 1]) continue
            var j = n - 1
            while (j > 0 && bestD[j - 1] > d) { bestD[j] = bestD[j - 1]; bestI[j] = bestI[j - 1]; j-- }
            bestD[j] = d; bestI[j] = i
        }
        return (0 until n).filter { bestI[it] >= 0 }.map { j ->
            val i = bestI[j]
            Named(names[i], Colour.fromArgb(rgb[i]), kotlin.math.sqrt(bestD[j].toDouble()) * 100)
        }
    }

    /** Names containing every word of [query], shortest first, then in alphabetical order. */
    fun search(query: String, limit: Int = 50): List<Named> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return names.indices.asSequence()
            .filter { i -> val n = names[i].lowercase(); words.all { n.contains(it) } }
            .sortedWith(compareBy<Int> { names[it].length }.thenBy { names[it].lowercase() })
            .take(limit)
            .map { Named(names[it], Colour.fromArgb(rgb[it]), 0.0) }
            .toList()
    }

    companion object {
        val Empty = Names(emptyArray(), IntArray(0), FloatArray(0), FloatArray(0), FloatArray(0))

        /** Reads the packed table; a damaged table gives [Empty] rather than an error. */
        fun load(bytes: ByteArray): Names = runCatching { parse(bytes) }.getOrDefault(Empty)

        /**
         * Only the CSS names, for when the person asks for those: as keywords ("rebeccapurple"),
         * or [spaced] into words ("Rebecca Purple").
         */
        fun css(spaced: Boolean = false): Names {
            val list = CssNames.all.entries.filter { it.key != "grey" && !it.key.endsWith("grey") }
            return from(list.map { (if (spaced) CssNames.spaced(it.key) else it.key) to (0xFF000000.toInt() or it.value) })
        }

        fun from(entries: List<Pair<String, Int>>): Names = build(entries.map { it.first }.toTypedArray(), entries.map { it.second }.toIntArray())

        private fun build(names: Array<String>, rgb: IntArray, best: BooleanArray? = null, shortLimit: Int = 0): Names {
            val n = names.size
            val l = FloatArray(n); val a = FloatArray(n); val b = FloatArray(n)
            for (i in 0 until n) {
                val ok = Colour.fromArgb(rgb[i]).to(Space.OKLAB)
                l[i] = ok.c1.toFloat(); a[i] = ok.c2.toFloat(); b[i] = ok.c3.toFloat()
            }
            return Names(names, rgb, l, a, b, best, shortLimit)
        }

        /** See tools/gen_color_names.py for the layout. */
        private fun parse(bytes: ByteArray): Names {
            val buf = ByteBuffer.wrap(bytes)
            val magic = ByteArray(4).also { buf.get(it) }
            require(String(magic, Charsets.US_ASCII) == "WMCN")
            require(buf.short.toInt() == 3)
            val count = buf.int
            val shortLimit = buf.get().toInt() and 0xFF
            require(count in 0..200_000)
            // The colours along a Morton curve, each the gap from the one before.
            var key = 0
            val rgb = IntArray(count) {
                var gap = 0
                var shift = 0
                while (true) {
                    val x = buf.get().toInt() and 0xFF
                    gap = gap or ((x and 0x7F) shl shift)
                    if (x < 0x80) break
                    shift += 7
                    require(shift <= 21)
                }
                key += gap
                require(key in 0..0xFFFFFF)
                0xFF000000.toInt() or unmorton(key)
            }
            val marks = ByteArray((count + 7) / 8).also { buf.get(it) }
            val best = BooleanArray(count) { (marks[it shr 3].toInt() shr (it and 7)) and 1 == 1 }
            val text = String(bytes, buf.position(), buf.remaining(), Charsets.UTF_8)
            var at = 0
            val names = Array(count) {
                val end = text.indexOf('\n', at).let { e -> if (e < 0) text.length else e }
                text.substring(at, end).also { at = end + 1 }
            }
            require(at == text.length + 1)
            return build(names, rgb, best, shortLimit)
        }

        /** The colour whose channel bits [key] interleaves, red highest: r7 g7 b7 r6 g6 b6 and so on. */
        private fun unmorton(key: Int): Int {
            var r = 0; var g = 0; var b = 0
            for (i in 0 until 8) {
                r = r or (((key shr (3 * i + 2)) and 1) shl i)
                g = g or (((key shr (3 * i + 1)) and 1) shl i)
                b = b or (((key shr (3 * i)) and 1) shl i)
            }
            return (r shl 16) or (g shl 8) or b
        }
    }
}

/**
 * Colours described in plain words, "dark muted teal", for TalkBack and for the simple-names
 * setting. Hue words follow OKLCH hue bands; the lightness and chroma words are graded so the
 * description changes when a person could see a change.
 */
object Describe {
    /** Says "gray" for "grey". The app sets it once from the phone's language; the words here are English either way. */
    @Volatile var american = false
    private val grey get() = if (american) "gray" else "grey"

    private val HUES = listOf(
        12.0 to "pink", 30.0 to "red", 50.0 to "orange", 75.0 to "brown-orange", 100.0 to "yellow", 125.0 to "olive",
        150.0 to "green", 175.0 to "green", 200.0 to "teal", 225.0 to "cyan", 250.0 to "blue", 275.0 to "blue",
        300.0 to "violet", 330.0 to "purple", 350.0 to "magenta", 360.0 to "pink",
    )

    fun plain(c: Colour): String {
        val ok = c.oklch
        val l = ok.c1; val ch = ok.c2
        val light = when {
            l < 0.25 -> "very dark"
            l < 0.42 -> "dark"
            l < 0.68 -> ""
            l < 0.84 -> "light"
            else -> "very light"
        }
        if (ch < 0.025) {
            val word = when {
                l < 0.12 -> "black"
                l > 0.96 -> "white"
                else -> listOf(light, grey).filter { it.isNotEmpty() }.joinToString(" ")
            }
            return if (ch > 0.008) "$word, slightly ${hueWord(ok.c3)}" else word
        }
        val sat = when {
            ch < 0.06 -> grey + "ish"
            ch < 0.11 -> "muted"
            ch < 0.20 -> ""
            else -> "vivid"
        }
        var hue = hueWord(ok.c3)
        // Dark orange and yellow read as brown to almost everyone.
        if (hue in setOf("orange", "brown-orange", "yellow") && l < 0.55) hue = "brown"
        if (hue == "brown-orange") hue = "orange"
        return listOf(light, sat, hue).filter { it.isNotEmpty() }.joinToString(" ")
    }

    private fun hueWord(h: Double): String {
        if (h.isNaN()) return grey
        return HUES.first { h <= it.first }.second
    }
}
