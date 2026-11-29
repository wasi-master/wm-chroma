package com.wasimaster.wmchroma.engine.parse

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.names.CssNames
import com.wasimaster.wmchroma.engine.normHue
import kotlin.concurrent.Volatile

/** A colour found in a longer text, with where it was. */
data class Found(val colour: Colour, val start: Int, val end: Int, val text: String)

/**
 * Reads colours the way people paste them: CSS (hex, every Color 4 function, names), Android
 * and Compose ARGB literals, SwiftUI and UIKit initialisers, `hsv()`, `cmyk()`, and a bare
 * "255, 0, 0". Never throws; anything it does not understand is null.
 */
object Parse {
    private const val MAX = 400

    fun colour(input: String): Colour? {
        if (input.length > MAX) return null
        val s = input.trim().trimEnd(';', ',').trim()
        if (s.isEmpty()) return null
        return runCatching { one(s) }.getOrNull()?.takeIf { it.isValid }
    }

    private fun one(s: String): Colour? {
        val low = s.lowercase()
        hex(low)?.let { return it }
        CssNames.all[low.replace(" ", "")]?.let { return Colour.fromArgb(0xFF000000.toInt() or it) }
        if (low == "transparent") return Colour.srgb(0.0, 0.0, 0.0, 0.0)
        ARGB_LITERAL.matchEntire(low)?.let { return argbLiteral(it.groupValues[1]) }
        COMPOSE.matchEntire(low)?.let { return argbLiteral(it.groupValues[1]) }
        SWIFT.matchEntire(s)?.let { return swift(it.groupValues[1]) }
        FUNC.matchEntire(low)?.let { return function(it.groupValues[1], it.groupValues[2]) }
        TRIPLE.matchEntire(low)?.let { m ->
            val v = m.groupValues.drop(1).filter { it.isNotEmpty() }.map { it.toDouble() }
            if (v.take(3).all { it in 0.0..255.0 }) return Colour.srgb(v[0] / 255, v[1] / 255, v[2] / 255, v.getOrNull(3)?.let { if (it > 1) it / 255 else it } ?: 1.0)
        }
        return null
    }

    /** Every colour written in [text], in order. Bare words and bare hex are left alone, so prose does not turn into colours. */
    fun all(text: String, limit: Int = 2000): List<Found> {
        val out = ArrayList<Found>()
        val taken = BooleanArray(text.length)
        for (re in listOf(FIND_FUNC, FIND_COMPOSE, FIND_SWIFT, FIND_ARGB, FIND_HEX)) {
            for (m in re.findAll(text)) {
                if (out.size >= limit) break
                val r = m.range
                if ((r.first..r.last).any { taken[it] }) continue
                val c = colour(m.value) ?: continue
                for (i in r) taken[i] = true
                out += Found(c, r.first, r.last + 1, m.value)
            }
        }
        return out.sortedBy { it.start }
    }

    // ---- pieces ----
    private val HEX = Regex("#?([0-9a-f]{3}|[0-9a-f]{4}|[0-9a-f]{6}|[0-9a-f]{8})")
    private val ARGB_LITERAL = Regex("0x([0-9a-f]{6}|[0-9a-f]{8})u?l?")
    private val COMPOSE = Regex("color\\(\\s*0x([0-9a-f]{6}|[0-9a-f]{8})u?l?\\s*\\)")
    private val SWIFT = Regex("(?:UI|NS)?Color\\s*\\((.*(?:red|r)\\s*:.*)\\)", RegexOption.IGNORE_CASE)
    private val FUNC = Regex("([a-z]+)\\s*\\((.*)\\)")
    private val TRIPLE = Regex("(\\d+(?:\\.\\d+)?)[\\s,]+(\\d+(?:\\.\\d+)?)[\\s,]+(\\d+(?:\\.\\d+)?)(?:[\\s,/]+(\\d*(?:\\.\\d+)?))?")

    private val FIND_FUNC = Regex("(?i)\\b(?:rgba?|hsla?|hwb|lab|lch|oklab|oklch|color|hsv|cmyk)\\s*\\([^()]{1,120}\\)")
    private val FIND_COMPOSE = Regex("\\bColor\\s*\\(\\s*0x[0-9A-Fa-f]{6,8}[uUlL]{0,2}\\s*\\)")
    private val FIND_SWIFT = Regex("\\b(?:UI|NS)?Color\\s*\\([^()]*red\\s*:[^()]{1,120}\\)")
    private val FIND_ARGB = Regex("\\b0x(?:[0-9A-Fa-f]{8}|[0-9A-Fa-f]{6})\\b")
    private val FIND_HEX = Regex("#(?:[0-9A-Fa-f]{8}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{4}|[0-9A-Fa-f]{3})\\b")

    private fun hex(s: String): Colour? {
        val m = HEX.matchEntire(s) ?: return null
        val h = m.groupValues[1]
        // Bare three- and four-digit hex reads as a number too often ("123"), so it needs a #.
        if (!s.startsWith("#") && h.length < 6) return null
        val full = when (h.length) {
            3, 4 -> h.map { "$it$it" }.joinToString("")
            else -> h
        }
        val r = full.substring(0, 2).toInt(16); val g = full.substring(2, 4).toInt(16); val b = full.substring(4, 6).toInt(16)
        val a = if (full.length == 8) full.substring(6, 8).toInt(16) else 255
        return Colour.srgb(r / 255.0, g / 255.0, b / 255.0, a / 255.0)
    }

    /** Android's order: 8 digits are AARRGGBB. */
    private fun argbLiteral(h: String): Colour {
        val v = h.toLong(16)
        val argb = if (h.length == 6) (0xFF000000L or v) else v
        return Colour.fromArgb(argb.toInt())
    }

    private fun swift(args: String): Colour? {
        val named = args.split(',').mapNotNull { part ->
            val kv = part.split(':')
            if (kv.size != 2) null else kv[0].trim().lowercase() to kv[1].trim().removeSuffix("f").toDoubleOrNull()
        }.toMap()
        val r = named["red"] ?: return null
        val g = named["green"] ?: return null
        val b = named["blue"] ?: return null
        val a = named["opacity"] ?: named["alpha"] ?: 1.0
        val space = if (args.contains("displayP3", ignoreCase = true)) Space.DISPLAY_P3 else Space.SRGB
        return Colour(space, r, g, b, a)
    }

    /** One CSS argument: a number, a percentage, an angle, or `none`. */
    private sealed interface Arg {
        data class Num(val v: Double) : Arg
        data class Pct(val v: Double) : Arg
        data class Deg(val v: Double) : Arg
        data object None : Arg
    }

    private fun arg(t: String): Arg? {
        if (t == "none") return Arg.None
        val units = listOf("deg" to 1.0, "grad" to 0.9, "rad" to 180 / kotlin.math.PI, "turn" to 360.0)
        for ((u, k) in units) if (t.endsWith(u)) return t.removeSuffix(u).toDoubleOrNull()?.let { Arg.Deg(it * k) }
        if (t.endsWith("%")) return t.removeSuffix("%").toDoubleOrNull()?.let { Arg.Pct(it) }
        return t.toDoubleOrNull()?.let { Arg.Num(it) }
    }

    /** [a] as a plain number where 100% is [hundred]. `none` is zero. */
    private fun num(a: Arg?, hundred: Double): Double = when (a) {
        is Arg.Num -> a.v
        is Arg.Pct -> a.v / 100 * hundred
        is Arg.Deg -> a.v
        Arg.None, null -> 0.0
    }

    private fun hue(a: Arg?): Double = when (a) {
        is Arg.Num -> normHue(a.v)
        is Arg.Deg -> normHue(a.v)
        Arg.None -> Double.NaN
        else -> 0.0
    }

    private fun alpha(a: Arg?): Double = when (a) {
        null, Arg.None -> 1.0
        is Arg.Pct -> (a.v / 100).coerceIn(0.0, 1.0)
        is Arg.Num -> a.v.coerceIn(0.0, 1.0)
        is Arg.Deg -> 1.0
    }

    private fun function(name: String, body: String): Colour? {
        // Split "a b c / d" and "a, b, c, d" alike.
        val slash = body.split('/')
        val main = slash[0].trim().split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
        val rest = slash.getOrNull(1)?.trim()
        if (name == "color") return colorFunction(main, rest)
        val parts = main.map { arg(it) ?: return null }
        // Legacy syntax carries alpha as a fourth comma-separated value.
        val third = parts.getOrNull(3)
        val a = when {
            rest != null -> alpha(arg(rest))
            name == "cmyk" -> 1.0
            else -> alpha(third)
        }
        if (parts.size < 3) return null
        val (p0, p1, p2) = Triple(parts[0], parts[1], parts[2])
        return when (name) {
            "rgb", "rgba" -> Colour.srgb(num(p0, 255.0) / 255, num(p1, 255.0) / 255, num(p2, 255.0) / 255, a)
            "hsl", "hsla" -> Colour(Space.HSL, hue(p0), num(p1, 100.0) / 100, num(p2, 100.0) / 100, a)
            "hwb" -> Colour(Space.HWB, hue(p0), num(p1, 100.0) / 100, num(p2, 100.0) / 100, a)
            "hsv", "hsb" -> Colour(Space.HSV, hue(p0), fraction(p1), fraction(p2), a)
            "lab" -> Colour(Space.LAB, num(p0, 100.0), num(p1, 125.0), num(p2, 125.0), a)
            "lch" -> Colour(Space.LCH, num(p0, 100.0), num(p1, 150.0), hue(p2), a)
            "oklab" -> Colour(Space.OKLAB, num(p0, 1.0), num(p1, 0.4), num(p2, 0.4), a)
            "oklch" -> Colour(Space.OKLCH, num(p0, 1.0), num(p1, 0.4), hue(p2), a)
            "cmyk", "device-cmyk" -> {
                val k = parts.getOrNull(3) ?: return null
                Cmyk.toColour(fraction(p0), fraction(p1), fraction(p2), fraction(k))
            }
            else -> null
        }
    }

    /** A percentage, or a number read as a fraction when it is at most 1 and as a percentage above. */
    private fun fraction(a: Arg): Double = when (a) {
        is Arg.Pct -> a.v / 100
        is Arg.Num -> if (a.v > 1) a.v / 100 else a.v
        else -> 0.0
    }

    private fun colorFunction(main: List<String>, rest: String?): Colour? {
        if (main.size < 4) return null
        val space = when (main[0]) {
            "srgb" -> Space.SRGB
            "srgb-linear" -> Space.SRGB_LINEAR
            "display-p3" -> Space.DISPLAY_P3
            "rec2020" -> Space.REC2020
            "xyz", "xyz-d65" -> Space.XYZ_D65
            "xyz-d50" -> Space.XYZ_D50
            else -> return null
        }
        val v = main.drop(1).take(3).map { num(arg(it) ?: return null, 1.0) }
        return Colour(space, v[0], v[1], v[2], alpha(rest?.let { arg(it) }))
    }
}

/**
 * CMYK as the app writes and reads it. With a printer's [profile] it goes through that profile,
 * relative colorimetric; without one it is the naive formula every web tool uses, labelled
 * approximate wherever it is shown.
 */
object Cmyk {
    /** The printer's profile the person chose, or null for the plain formula. Set by the app. */
    @Volatile var profile: com.wasimaster.wmchroma.engine.icc.IccProfile? = null

    /** What ink amounts [c], [m], [y] and [k], each 0 to 1, print as. */
    fun toColour(c: Double, m: Double, y: Double, k: Double): Colour =
        profile?.toColour(c, m, y, k) ?: plainColour(c, m, y, k)

    /** c, m, y, k from 0 to 1 for [colour]. */
    fun of(colour: Colour): DoubleArray = profile?.cmykOf(colour) ?: plainOf(colour)

    /** The naive formula: each ink takes its share of red, green or blue away, and black the rest. */
    fun plainColour(c: Double, m: Double, y: Double, k: Double): Colour =
        Colour.srgb((1 - c) * (1 - k), (1 - m) * (1 - k), (1 - y) * (1 - k))

    /** The naive formula's c, m, y, k from 0 to 1, from a colour mapped into sRGB. */
    fun plainOf(colour: Colour): DoubleArray {
        val s = colour.mapped()
        val r = s.c1; val g = s.c2; val b = s.c3
        val k = 1 - maxOf(r, g, b)
        if (k >= 1 - 1e-9) return doubleArrayOf(0.0, 0.0, 0.0, 1.0)
        return doubleArrayOf((1 - r - k) / (1 - k), (1 - g - k) / (1 - k), (1 - b - k) / (1 - k), k)
    }
}
