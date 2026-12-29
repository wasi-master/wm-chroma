package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.engine.platform.hexDigits
import com.wasimaster.wmchroma.engine.platform.roundLong

/** A way to write a palette as code someone pastes into a project. */
enum class CodeFormat(val id: String, val label: String, val extension: String) {
    CSS("css", "CSS variables", "css"),
    CSS_OKLCH("css-oklch", "CSS variables (OKLCH)", "css"),
    SCSS("scss", "SCSS", "scss"),
    TAILWIND3("tailwind3", "Tailwind v3", "js"),
    TAILWIND4("tailwind4", "Tailwind v4", "css"),
    COMPOSE("compose", "Jetpack Compose", "kt"),
    ANDROID_XML("android-xml", "Android colors.xml", "xml"),
    SWIFTUI("swiftui", "SwiftUI", "swift"),
    FLUTTER("flutter", "Flutter", "dart"),
    TOKENS("tokens", "Design tokens (JSON)", "json"),
    SVG("svg", "SVG swatch sheet", "svg"),
    TEXT("text", "Hex list", "txt"),
}

/**
 * Turns a palette into code. Names become identifiers in each language's own style, made
 * unique; a colour with no name is numbered. Wide-gamut colours keep their gamut where the
 * target can say it (CSS and Tailwind v4 in OKLCH, SwiftUI in Display P3, design tokens with
 * a colour space) and are mapped into sRGB where it cannot.
 */
object CodeExport {
    private fun words(name: String): List<String> =
        name.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    fun kebab(name: String) = words(name).joinToString("-")
    fun snake(name: String) = words(name).joinToString("_")
    fun camel(name: String) = words(name).mapIndexed { i, w -> if (i == 0) w else w.replaceFirstChar { it.uppercase() } }.joinToString("")
    fun pascal(name: String) = words(name).joinToString("") { w -> w.replaceFirstChar { it.uppercase() } }

    /** Words a colour cannot be called in Swift, Dart or Java, the last of which Android's resource names must fit. */
    private val KEYWORDS = (
        "abstract as assert associatedtype boolean break byte case catch char class const continue default defer deinit do double else enum extends extension " +
            "fallthrough false fileprivate final finally float for func goto guard if implements import in init inout instanceof int interface internal is let long " +
            "native new nil null open operator package precedencegroup private protected protocol public repeat rethrow rethrows return self short static strictfp " +
            "struct subscript super switch synchronized this throw throws transient true try typealias var void volatile where while with"
        ).split(' ').toSet()

    /** In Kotlin a colour called Color would hide the class that makes it. */
    private val COMPOSE_TAKEN = setOf("Color")

    /** The palette's name for a class or an object, with [fallback] before it when it cannot stand alone. */
    fun typeName(name: String, fallback: String): String {
        val n = pascal(name)
        return if (n.isEmpty() || n.first().isDigit() || n in COMPOSE_TAKEN) fallback + n else n
    }

    /** Identifiers for each entry in [style], numbered where blank, suffixed where repeated and kept off the [taken] words. */
    fun names(p: PaletteFile, style: (String) -> String, prefix: String = "color", taken: Set<String> = emptySet()): List<String> {
        val used = HashSet<String>()
        val counts = HashMap<String, Int>()
        val sep = style("a b").let { if (it.contains('-')) "-" else if (it.contains('_')) "_" else "" }
        return p.entries.mapIndexed { i, e ->
            var n = style(e.name).ifEmpty { style("$prefix ${i + 1}") }
            if (n.first().isDigit()) n = style("$prefix $n")
            if (n in taken) n = style("$n $prefix")
            // Counted on past any number another colour already has: New, New and New 2 are three names.
            var k = counts[n] ?: 1
            var out = n
            while (!used.add(out)) out = "$n$sep${++k}"
            counts[n] = k
            out
        }
    }

    private fun hex(c: Colour) = Formats.Hex.write(c)
    private fun argbHex(c: Colour) = hexDigits(c.toArgb(), 8, upper = true)
    private fun f(v: Double, d: Int = 4) = fixed(v, d).trimEnd('0').trimEnd('.').ifEmpty { "0" }
    private fun wide(c: Colour) = !c.inGamut(Gamut.SRGB, 1e-4)
    private fun oklch(c: Colour): String {
        val o = c.to(Space.OKLCH)
        val h = if (o.c3.isNaN()) "none" else f(o.c3, 2)
        val a = if (c.alpha < 1) " / ${f(c.alpha, 3)}" else ""
        return "oklch(${f(o.c1 * 100, 2)}% ${f(o.c2)} $h$a)"
    }

    fun write(format: CodeFormat, p: PaletteFile): String = when (format) {
        CodeFormat.CSS -> buildString {
            append(":root {\n")
            names(p, ::kebab).zip(p.entries).forEach { (n, e) ->
                append("  --$n: ${hex(e.colour)};")
                if (wide(e.colour)) append(" /* wider than sRGB: ${oklch(e.colour)} */")
                append('\n')
            }
            append("}\n")
            if (p.entries.any { wide(it.colour) }) {
                append("\n@media (color-gamut: p3) {\n  :root {\n")
                names(p, ::kebab).zip(p.entries).filter { wide(it.second.colour) }.forEach { (n, e) -> append("    --$n: ${oklch(e.colour)};\n") }
                append("  }\n}\n")
            }
        }
        CodeFormat.CSS_OKLCH -> buildString {
            append(":root {\n")
            names(p, ::kebab).zip(p.entries).forEach { (n, e) -> append("  --$n: ${oklch(e.colour)};\n") }
            append("}\n")
        }
        CodeFormat.SCSS -> buildString {
            names(p, ::kebab).zip(p.entries).forEach { (n, e) -> append("\$$n: ${hex(e.colour)};\n") }
            append("\n\$${kebab(p.name).let { if (it.isEmpty()) "palette" else if (it.first().isDigit()) "palette-$it" else it }}: (\n")
            names(p, ::kebab).zip(p.entries).forEach { (n, e) -> append("  \"$n\": ${hex(e.colour)},\n") }
            append(");\n")
        }
        CodeFormat.TAILWIND3 -> buildString {
            append("/** @type {import('tailwindcss').Config} */\nmodule.exports = {\n  theme: {\n    extend: {\n      colors: {\n")
            append("        '${kebab(p.name).ifEmpty { "palette" }}': {\n")
            names(p, ::kebab).zip(p.entries).forEach { (n, e) -> append("          '$n': '${hex(e.colour)}',\n") }
            append("        },\n      },\n    },\n  },\n};\n")
        }
        CodeFormat.TAILWIND4 -> buildString {
            append("@import \"tailwindcss\";\n\n@theme {\n")
            val group = kebab(p.name).ifEmpty { "palette" }
            names(p, ::kebab).zip(p.entries).forEach { (n, e) -> append("  --color-$group-$n: ${oklch(e.colour)};\n") }
            append("}\n")
        }
        CodeFormat.COMPOSE -> buildString {
            append("import androidx.compose.ui.graphics.Color\n\n")
            append("object ${typeName(p.name, "Palette")} {\n")
            names(p, ::pascal, taken = COMPOSE_TAKEN).zip(p.entries).forEach { (n, e) -> append("    val $n = Color(0x${argbHex(e.colour)})\n") }
            append("}\n")
        }
        CodeFormat.ANDROID_XML -> buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n")
            names(p, ::snake, taken = KEYWORDS).zip(p.entries).forEach { (n, e) -> append("    <color name=\"$n\">#${argbHex(e.colour)}</color>\n") }
            append("</resources>\n")
        }
        CodeFormat.SWIFTUI -> buildString {
            append("import SwiftUI\n\nextension Color {\n")
            names(p, ::camel, taken = KEYWORDS).zip(p.entries).forEach { (n, e) ->
                val wideOne = wide(e.colour)
                val s = e.colour.mapped(if (wideOne) Gamut.DISPLAY_P3 else Gamut.SRGB).to(if (wideOne) Space.DISPLAY_P3 else Space.SRGB)
                val space = if (wideOne) ".displayP3" else ".sRGB"
                append("    static let $n = Color($space, red: ${f(s.c1)}, green: ${f(s.c2)}, blue: ${f(s.c3)}, opacity: ${f(e.colour.alpha, 3)})\n")
            }
            append("}\n")
        }
        CodeFormat.FLUTTER -> buildString {
            append("import 'package:flutter/material.dart';\n\nclass ${typeName(p.name, "Palette")} {\n")
            names(p, ::camel, taken = KEYWORDS).zip(p.entries).forEach { (n, e) -> append("  static const Color $n = Color(0x${argbHex(e.colour)});\n") }
            append("}\n")
        }
        CodeFormat.TOKENS -> Json.write(mapOf(camel(p.name).ifEmpty { "palette" } to LinkedHashMap<String, Any?>().also { m ->
            names(p, ::camel).zip(p.entries).forEach { (n, e) ->
                val wideOne = wide(e.colour)
                val s = e.colour.mapped(if (wideOne) Gamut.DISPLAY_P3 else Gamut.SRGB).to(if (wideOne) Space.DISPLAY_P3 else Space.SRGB)
                m[n] = mapOf(
                    "\$type" to "color",
                    "\$value" to mapOf(
                        "colorSpace" to if (wideOne) "display-p3" else "srgb",
                        "components" to listOf(r4(s.c1), r4(s.c2), r4(s.c3)),
                        "alpha" to r4(e.colour.alpha),
                        "hex" to hex(e.colour.mapped()),
                    ),
                )
            }
        })) + "\n"
        CodeFormat.SVG -> svg(p)
        CodeFormat.TEXT -> p.entries.joinToString("\n") { e -> if (e.name.isBlank()) hex(e.colour) else "${hex(e.colour)}  ${e.name}" } + "\n"
    }

    private fun r4(v: Double) = roundLong(v * 10000) / 10000.0

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** A sheet of swatches with their names and hex values, as SVG. */
    fun svg(p: PaletteFile): String {
        val cols = minOf(6, maxOf(1, p.entries.size))
        val rows = (p.entries.size + cols - 1) / cols
        val cw = 160; val ch = 200; val pad = 24
        val w = pad * 2 + cols * cw; val h = pad * 2 + 48 + rows * ch
        return buildString {
            append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$w\" height=\"$h\" viewBox=\"0 0 $w $h\">\n")
            append("  <rect width=\"$w\" height=\"$h\" fill=\"#ffffff\"/>\n")
            append("  <text x=\"$pad\" y=\"${pad + 24}\" font-family=\"sans-serif\" font-size=\"24\" font-weight=\"600\" fill=\"#111111\">${esc(p.name)}</text>\n")
            p.entries.forEachIndexed { i, e ->
                val x = pad + (i % cols) * cw; val y = pad + 48 + (i / cols) * ch
                val fill = if (wide(e.colour)) "${hex(e.colour.mapped())}\" style=\"fill: color(display-p3 ${e.colour.mapped(Gamut.DISPLAY_P3).to(Space.DISPLAY_P3).let { "${f(it.c1)} ${f(it.c2)} ${f(it.c3)}" }})" else hex(e.colour)
                append("  <rect x=\"$x\" y=\"$y\" width=\"${cw - 16}\" height=\"${ch - 72}\" rx=\"16\" fill=\"$fill\"/>\n")
                append("  <text x=\"$x\" y=\"${y + ch - 48}\" font-family=\"sans-serif\" font-size=\"15\" font-weight=\"600\" fill=\"#111111\">${esc(e.name.ifBlank { hex(e.colour) })}</text>\n")
                append("  <text x=\"$x\" y=\"${y + ch - 28}\" font-family=\"monospace\" font-size=\"13\" fill=\"#555555\">${hex(e.colour)}</text>\n")
            }
            append("</svg>\n")
        }
    }
}
