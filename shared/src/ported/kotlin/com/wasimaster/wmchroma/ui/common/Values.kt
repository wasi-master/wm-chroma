// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/Values.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.AlphaMode
import com.wasimaster.wmchroma.engine.format.Format
import com.wasimaster.wmchroma.engine.format.FormatOptions
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.names.Names
import com.wasimaster.wmchroma.prefs.PrefStore
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost

/** How the person likes values written, from their settings. */
fun formatOptions(p: PrefStore) = FormatOptions(
    precision = p[S.precision],
    hexUpper = p[S.hexUpper],
    hexHash = p[S.hexHash],
    legacy = p[S.cssLegacy],
    alpha = when (p[S.alphaHex]) {
        "always" -> AlphaMode.ALWAYS
        "never" -> AlphaMode.NEVER
        else -> AlphaMode.AUTO
    },
)

/** The person's own template, when they have written one. */
fun customFormat(p: PrefStore, names: Names): Format? =
    p[S.customFormat].takeIf { it.isNotBlank() }?.let { pattern -> Formats.template(pattern) { c -> names.nearest(c).firstOrNull()?.name.orEmpty() } }

/** The formats shown in a colour's detail, in the person's order, their own last. */
fun shownFormats(p: PrefStore, names: Names): List<Format> =
    p[S.formatsShown].mapNotNull { Formats.byId(it) } + listOfNotNull(customFormat(p, names))

/** The format a tap on a swatch copies. */
fun copyFormat(p: PrefStore): Format = Formats.byId(p[S.copyFormat]) ?: Formats.Hex

/** The name list in force, or null when names are off. */
@Composable
fun rememberNames(): Names? {
    val p = LocalHost.current.prefs
    val full by Wiring.names.collectAsState()
    return Wiring.namesFor(Wiring.nameChoice(p), full)
}

/**
 * The nearest name to the colour as shown, or null when names are off or not loaded yet. Shown,
 * not authored: a colour beyond the screen's gamut is named for what the person sees.
 */
@Composable
fun nameOf(c: Colour): String? {
    val names = rememberNames() ?: return null
    val argb = c.toArgb()
    return remember(names, argb) { names.nearest(Colour.fromArgb(argb)).firstOrNull()?.name }
}

/** What TalkBack says for a colour, as the accessibility settings ask. */
fun spoken(p: PrefStore, c: Colour, name: String?): String = when (p[S.describe]) {
    "name" -> name ?: Describe.plain(c)
    "value" -> Formats.Hex.write(c)
    else -> Describe.plain(c)
}

/** The whole name of a coordinate, for a screen reader: the sliders show only its letter. Channel 3 is opacity. */
@Composable
fun channelName(space: Space, i: Int): String {
    if (i == 3) return com.wasimaster.wmchroma.res.stringResource(com.wasimaster.wmchroma.R.string.ch_name_alpha)
    val id = when (space.channels[i].id) {
        "h" -> com.wasimaster.wmchroma.R.string.ch_name_hue
        "s" -> com.wasimaster.wmchroma.R.string.ch_name_saturation
        "l" -> com.wasimaster.wmchroma.R.string.ch_name_lightness
        "v" -> com.wasimaster.wmchroma.R.string.ch_name_value
        "w" -> com.wasimaster.wmchroma.R.string.ch_name_whiteness
        "b" -> if (space == Space.HWB) com.wasimaster.wmchroma.R.string.ch_name_blackness else if (space.channels[i].label == "Blue") com.wasimaster.wmchroma.R.string.ch_name_blue else com.wasimaster.wmchroma.R.string.ch_name_b
        "r" -> com.wasimaster.wmchroma.R.string.ch_name_red
        "g" -> com.wasimaster.wmchroma.R.string.ch_name_green
        "c" -> com.wasimaster.wmchroma.R.string.ch_name_chroma
        "t" -> com.wasimaster.wmchroma.R.string.ch_name_tone
        "a" -> com.wasimaster.wmchroma.R.string.ch_name_a
        "x" -> com.wasimaster.wmchroma.R.string.ch_name_x
        "y" -> com.wasimaster.wmchroma.R.string.ch_name_y
        "z" -> com.wasimaster.wmchroma.R.string.ch_name_z
        else -> return space.channels[i].label
    }
    return com.wasimaster.wmchroma.res.stringResource(id)
}

/** A coordinate as a person reads it: 0 to 255 for RGB, percent for fractions, degrees for hue. */
fun channelText(space: Space, i: Int, v: Double, precision: Int = 2): String {
    if (i == 3) return "${num(v * 100, 0)}%"
    if (v.isNaN()) return "—"
    val ch = space.channels[i]
    return when {
        ch.hue -> "${num(v, 1)}°"
        space == Space.SRGB -> num(v * 255, 0)
        space == Space.DISPLAY_P3 || space == Space.SRGB_LINEAR || space == Space.REC2020 -> num(v, precision + 1)
        ch.percent -> "${num(v * 100, 1)}%"
        space == Space.OKLCH || space == Space.OKLAB -> num(v, precision + 1)
        else -> num(v, 1)
    }
}

/** How the number [channelText] shows relates to the stored value: 255 for sRGB, 100 for percentages. */
fun channelScale(space: Space, i: Int): Double = when {
    i == 3 -> 100.0
    space.channels[i].hue -> 1.0
    space == Space.SRGB -> 255.0
    space == Space.DISPLAY_P3 || space == Space.SRGB_LINEAR || space == Space.REC2020 -> 1.0
    space.channels[i].percent -> 100.0
    else -> 1.0
}

/** Which gamut a colour first fits. */
fun fits(c: Colour): Gamut? = Gamut.entries.firstOrNull { c.inGamut(it, 1e-5) }
