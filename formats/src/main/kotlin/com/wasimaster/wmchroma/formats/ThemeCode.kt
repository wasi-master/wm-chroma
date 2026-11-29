package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.m3.Role
import com.wasimaster.wmchroma.engine.m3.Scheme
import com.wasimaster.wmchroma.engine.platform.hexDigits

/** A way to write a Material 3 theme for a project. */
enum class ThemeFormat(val id: String, val label: String, val fileName: String) {
    COMPOSE_COLORS("compose-colors", "Compose Color.kt", "Color.kt"),
    COMPOSE_THEME("compose-theme", "Compose Theme.kt", "Theme.kt"),
    XML_COLORS("xml-colors", "colors.xml", "colors.xml"),
    XML_THEMES("xml-themes", "themes.xml", "themes.xml"),
    FLUTTER("flutter", "Flutter ColorScheme", "color_schemes.dart"),
    JSON("json", "JSON", "theme.json"),
}

/**
 * Material 3 theme code from a light and a dark [Scheme], in the shapes Material Theme Builder
 * gives, so it drops into an existing project.
 */
object ThemeCode {
    /** The roles Compose's ColorScheme constructor takes. */
    private val COMPOSE_ROLES = Role.entries.filter { !it.id.contains("Fixed") }

    private fun hex(argb: Int) = hexDigits(argb, 8, upper = true)
    private fun web(argb: Int) = "#" + hexDigits(argb and 0xFFFFFF, 6, upper = true)
    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }
    private fun snake(s: String) = s.replace(Regex("([a-z])([A-Z])"), "$1_$2").lowercase()

    fun write(f: ThemeFormat, light: Scheme, dark: Scheme, name: String = "App"): String {
        val theme = CodeExport.pascal(name).ifEmpty { "App" }
        return when (f) {
            ThemeFormat.COMPOSE_COLORS -> buildString {
                append("package com.example.ui.theme\n\nimport androidx.compose.ui.graphics.Color\n\n")
                for (r in COMPOSE_ROLES) append("val ${r.id}Light = Color(0x${hex(light[r])})\n")
                append('\n')
                for (r in COMPOSE_ROLES) append("val ${r.id}Dark = Color(0x${hex(dark[r])})\n")
            }
            ThemeFormat.COMPOSE_THEME -> buildString {
                append("package com.example.ui.theme\n\n")
                append("import androidx.compose.foundation.isSystemInDarkTheme\nimport androidx.compose.material3.MaterialTheme\nimport androidx.compose.material3.darkColorScheme\nimport androidx.compose.material3.lightColorScheme\nimport androidx.compose.runtime.Composable\n\n")
                append("private val lightScheme = lightColorScheme(\n")
                for (r in COMPOSE_ROLES) append("    ${r.id} = ${r.id}Light,\n")
                append(")\n\nprivate val darkScheme = darkColorScheme(\n")
                for (r in COMPOSE_ROLES) append("    ${r.id} = ${r.id}Dark,\n")
                append(")\n\n@Composable\nfun ${theme}Theme(\n    darkTheme: Boolean = isSystemInDarkTheme(),\n    content: @Composable () -> Unit,\n) {\n")
                append("    MaterialTheme(\n        colorScheme = if (darkTheme) darkScheme else lightScheme,\n        content = content,\n    )\n}\n")
            }
            ThemeFormat.XML_COLORS -> buildString {
                append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n")
                for (r in Role.entries) append("    <color name=\"md_theme_${snake(r.id)}\">${web(light[r])}</color>\n")
                append("    <!-- Dark: put these in values-night/colors.xml with the names above. -->\n")
                for (r in Role.entries) append("    <color name=\"md_theme_${snake(r.id)}_dark\">${web(dark[r])}</color>\n")
                append("</resources>\n")
            }
            ThemeFormat.XML_THEMES -> buildString {
                append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n")
                append("    <style name=\"Theme.$theme\" parent=\"Theme.Material3.DayNight.NoActionBar\">\n")
                for (r in Role.entries) append("        <item name=\"color${cap(r.id)}\">@color/md_theme_${snake(r.id)}</item>\n")
                append("    </style>\n</resources>\n")
            }
            ThemeFormat.FLUTTER -> buildString {
                append("import 'package:flutter/material.dart';\n\n")
                for ((label, s) in listOf("light" to light, "dark" to dark)) {
                    append("const ${label}ColorScheme = ColorScheme(\n  brightness: Brightness.$label,\n")
                    for (r in COMPOSE_ROLES) {
                        if (r == Role.SURFACE_VARIANT || r == Role.BACKGROUND || r == Role.ON_BACKGROUND) continue
                        append("  ${r.id}: Color(0x${hex(s[r])}),\n")
                    }
                    append(");\n\n")
                }
            }
            ThemeFormat.JSON -> Json.write(
                mapOf(
                    "seed" to name,
                    "variant" to light.variant.label,
                    "schemes" to mapOf(
                        "light" to Role.entries.associate { it.id to web(light[it]) },
                        "dark" to Role.entries.associate { it.id to web(dark[it]) },
                    ),
                ),
            ) + "\n"
        }
    }
}
