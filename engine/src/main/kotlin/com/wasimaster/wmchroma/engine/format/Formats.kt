package com.wasimaster.wmchroma.engine.format

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.engine.platform.hexDigits
import com.wasimaster.wmchroma.engine.platform.roundLong
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

enum class AlphaMode { AUTO, ALWAYS, NEVER }

/** How the person likes values written. */
data class FormatOptions(
    val precision: Int = 3,
    val hexUpper: Boolean = false,
    val hexHash: Boolean = true,
    val legacy: Boolean = false,
    val alpha: AlphaMode = AlphaMode.AUTO,
)

/**
 * One way of writing a colour. [wide] formats keep colours outside sRGB as they are; the rest
 * map into sRGB first, by chroma reduction, so a vivid P3 red becomes the nearest sRGB red and
 * not a clipped orange.
 */
interface Format {
    val id: String
    val label: String
    val wide: Boolean get() = false
    fun write(c: Colour, o: FormatOptions = FormatOptions()): String
}

/** A number with at most [places] decimals, trailing zeros dropped, never "-0". */
fun num(v: Double, places: Int): String {
    if (v.isNaN()) return "0"
    val p = places.coerceIn(0, 8)
    val f = 10.0.pow(p)
    val r = roundLong(v * f) / f
    var s = fixed(if (r == 0.0) 0.0 else r, p)
    if (s.contains('.')) s = s.trimEnd('0').trimEnd('.')
    return if (s == "-0") "0" else s
}

private fun byte(v: Double) = (v.coerceIn(0.0, 1.0) * 255).roundToInt()

private fun showAlpha(c: Colour, o: FormatOptions) = when (o.alpha) {
    AlphaMode.ALWAYS -> true
    AlphaMode.NEVER -> false
    AlphaMode.AUTO -> c.alpha < 0.9995
}

private fun pct(v: Double, places: Int) = num(v * 100, places) + "%"

object Formats {
    val Hex = object : Format {
        override val id = "hex"
        override val label = "Hex"
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.mapped(Gamut.SRGB)
            var h = hexDigits(byte(s.c1), 2) + hexDigits(byte(s.c2), 2) + hexDigits(byte(s.c3), 2)
            if (showAlpha(c, o)) h += hexDigits(byte(c.alpha), 2)
            if (o.hexUpper) h = h.uppercase()
            return if (o.hexHash) "#$h" else h
        }
    }

    val Rgb = object : Format {
        override val id = "rgb"
        override val label = "RGB"
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.mapped(Gamut.SRGB)
            val r = byte(s.c1); val g = byte(s.c2); val b = byte(s.c3)
            val a = showAlpha(c, o)
            return when {
                o.legacy && a -> "rgba($r, $g, $b, ${num(c.alpha, 3)})"
                o.legacy -> "rgb($r, $g, $b)"
                a -> "rgb($r $g $b / ${pct(c.alpha, 1)})"
                else -> "rgb($r $g $b)"
            }
        }
    }

    private fun hueish(id: String, label: String, space: Space, name: String) = object : Format {
        override val id = id
        override val label = label
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.mapped(Gamut.SRGB).to(space)
            val p = (o.precision - 2).coerceAtLeast(0)
            val h = num(if (s.c1.isNaN()) 0.0 else s.c1, p)
            val x = pct(s.c2, p); val y = pct(s.c3, p)
            val a = showAlpha(c, o)
            return when {
                o.legacy && a && name != "hwb" -> "${name}a($h, $x, $y, ${num(c.alpha, 3)})"
                o.legacy && name != "hwb" -> "$name($h, $x, $y)"
                a -> "$name($h $x $y / ${pct(c.alpha, 1)})"
                else -> "$name($h $x $y)"
            }
        }
    }

    val Hsl = hueish("hsl", "HSL", Space.HSL, "hsl")
    val Hwb = hueish("hwb", "HWB", Space.HWB, "hwb")

    val Hsv = object : Format {
        override val id = "hsv"
        override val label = "HSV"
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.mapped(Gamut.SRGB).to(Space.HSV)
            val p = (o.precision - 2).coerceAtLeast(0)
            return "hsv(${num(if (s.c1.isNaN()) 0.0 else s.c1, p)}, ${pct(s.c2, p)}, ${pct(s.c3, p)})"
        }
    }

    private fun slash(c: Colour, o: FormatOptions) = if (showAlpha(c, o)) " / ${pct(c.alpha, 1)}" else ""

    val Oklch = object : Format {
        override val id = "oklch"
        override val label = "OKLCH"
        override val wide = true
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.oklch
            val p = o.precision
            val h = if (s.c3.isNaN()) "none" else num(s.c3, (p - 1).coerceAtLeast(0))
            return "oklch(${pct(s.c1, (p - 1).coerceAtLeast(0))} ${num(s.c2, p + 1)} $h${slash(c, o)})"
        }
    }

    val Oklab = object : Format {
        override val id = "oklab"
        override val label = "OKLab"
        override val wide = true
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.oklab
            val p = o.precision
            return "oklab(${pct(s.c1, (p - 1).coerceAtLeast(0))} ${num(s.c2, p + 1)} ${num(s.c3, p + 1)}${slash(c, o)})"
        }
    }

    val Lab = object : Format {
        override val id = "lab"
        override val label = "CIE Lab"
        override val wide = true
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.to(Space.LAB)
            val p = (o.precision - 1).coerceAtLeast(0)
            return "lab(${num(s.c1, p)}% ${num(s.c2, p)} ${num(s.c3, p)}${slash(c, o)})"
        }
    }

    val Lch = object : Format {
        override val id = "lch"
        override val label = "CIE LCH"
        override val wide = true
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.to(Space.LCH)
            val p = (o.precision - 1).coerceAtLeast(0)
            val h = if (s.c3.isNaN()) "none" else num(s.c3, p)
            return "lch(${num(s.c1, p)}% ${num(s.c2, p)} $h${slash(c, o)})"
        }
    }

    val P3 = object : Format {
        override val id = "p3"
        override val label = "Display P3"
        override val wide = true
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.mapped(Gamut.DISPLAY_P3)
            val p = o.precision + 1
            return "color(display-p3 ${num(s.c1, p)} ${num(s.c2, p)} ${num(s.c3, p)}${slash(c, o)})"
        }
    }

    private fun argbHex(c: Colour) = hexDigits(c.toArgb(), 8, upper = true)

    val Compose = object : Format {
        override val id = "compose"
        override val label = "Jetpack Compose"
        override fun write(c: Colour, o: FormatOptions) = "Color(0x${argbHex(c)})"
    }

    val Android = object : Format {
        override val id = "android"
        override val label = "Android int"
        override fun write(c: Colour, o: FormatOptions) = "0x${argbHex(c)}"
    }

    val AndroidXml = object : Format {
        override val id = "xml"
        override val label = "Android XML"
        override fun write(c: Colour, o: FormatOptions) = "#${argbHex(c)}"
    }

    val Flutter = object : Format {
        override val id = "flutter"
        override val label = "Flutter"
        override fun write(c: Colour, o: FormatOptions) = "Color(0x${argbHex(c)})"
    }

    val SwiftUI = object : Format {
        override val id = "swiftui"
        override val label = "SwiftUI"
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.mapped(Gamut.SRGB)
            val p = o.precision
            val a = if (showAlpha(c, o)) ", opacity: ${num(c.alpha, p)}" else ""
            return "Color(red: ${num(s.c1, p)}, green: ${num(s.c2, p)}, blue: ${num(s.c3, p)}$a)"
        }
    }

    val Cmyk = object : Format {
        override val id = "cmyk"
        override val label: String get() = com.wasimaster.wmchroma.engine.parse.Cmyk.profile?.let { "CMYK (${it.name})" } ?: "CMYK (approximate)"
        override fun write(c: Colour, o: FormatOptions): String {
            val v = com.wasimaster.wmchroma.engine.parse.Cmyk.of(c)
            val p = (o.precision - 2).coerceAtLeast(0)
            return "cmyk(${pct(v[0], p)}, ${pct(v[1], p)}, ${pct(v[2], p)}, ${pct(v[3], p)})"
        }
    }

    val builtIn: List<Format> = listOf(Hex, Rgb, Hsl, Hwb, Hsv, Oklch, Oklab, Lab, Lch, P3, Compose, Android, AndroidXml, Flutter, SwiftUI, Cmyk)

    fun byId(id: String): Format? = builtIn.firstOrNull { it.id == id }

    /**
     * A person's own format. Tokens: {hex} {HEX} {r} {g} {b} (0 to 255) {a} (0 to 1) {h} {s} {l}
     * (HSL, percent) {L} {C} {H} (OKLCH) and {name}, filled by [name] when given.
     */
    fun template(pattern: String, name: ((Colour) -> String)? = null): Format = object : Format {
        override val id = "custom"
        override val label = pattern
        override fun write(c: Colour, o: FormatOptions): String {
            val s = c.mapped(Gamut.SRGB)
            val hsl = s.to(Space.HSL)
            val ok = c.oklch
            val p = o.precision
            val hex = hexDigits(byte(s.c1), 2) + hexDigits(byte(s.c2), 2) + hexDigits(byte(s.c3), 2)
            val values = mapOf(
                "hex" to hex, "HEX" to hex.uppercase(),
                "r" to byte(s.c1).toString(), "g" to byte(s.c2).toString(), "b" to byte(s.c3).toString(), "a" to num(c.alpha, p),
                "h" to num(if (hsl.c1.isNaN()) 0.0 else hsl.c1, (p - 2).coerceAtLeast(0)), "s" to num(hsl.c2 * 100, (p - 2).coerceAtLeast(0)), "l" to num(hsl.c3 * 100, (p - 2).coerceAtLeast(0)),
                "L" to num(ok.c1, p), "C" to num(ok.c2, p + 1), "H" to num(if (ok.c3.isNaN()) 0.0 else ok.c3, (p - 1).coerceAtLeast(0)),
            )
            return TOKEN.replace(pattern) { m ->
                val key = m.groupValues[1]
                if (key == "name") name?.invoke(c) ?: "" else values[key] ?: m.value
            }
        }
    }

    private val TOKEN = Regex("\\{([A-Za-z]+)\\}")
}

/** True when [a] and [b] agree to within what 8 bits can show. */
fun sameIn8Bit(a: Colour, b: Colour): Boolean {
    val x = a.toArgb(); val y = b.toArgb()
    return (0..3).all { abs(((x shr (it * 8)) and 0xFF) - ((y shr (it * 8)) and 0xFF)) <= 1 }
}
