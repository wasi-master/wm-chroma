package com.wasimaster.wmchroma.ui.common

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats

/**
 * The wallpaper's main colour, as Android reports it, or null where it cannot (before 8.1, a
 * live wallpaper that says nothing, or a work profile that hides it).
 */
fun wallpaperSeed(context: Context): Int? {
    if (Build.VERSION.SDK_INT < 27) return null
    return runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb() }.getOrNull()
}

/**
 * Every colour the phone takes from its wallpaper: the wallpaper's own three, then on Android 12
 * and later the system's accent and neutral palettes built from it, light to dark. Empty where
 * the phone reports none.
 */
fun wallpaperColours(context: Context): List<Colour> {
    val out = ArrayList<Colour>()
    if (Build.VERSION.SDK_INT >= 27) runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.let { w ->
            listOfNotNull(w.primaryColor, w.secondaryColor, w.tertiaryColor).forEach { out += Colour.fromArgb(it.toArgb()) }
        }
    }
    if (Build.VERSION.SDK_INT >= 31) {
        val ids = listOf(
            android.R.color.system_accent1_200, android.R.color.system_accent1_500, android.R.color.system_accent1_800,
            android.R.color.system_accent2_200, android.R.color.system_accent2_500, android.R.color.system_accent2_800,
            android.R.color.system_accent3_200, android.R.color.system_accent3_500, android.R.color.system_accent3_800,
            android.R.color.system_neutral1_100, android.R.color.system_neutral1_500, android.R.color.system_neutral1_900,
        )
        for (id in ids) runCatching { out += Colour.fromArgb(context.getColor(id)) }
    }
    return out.distinctBy { Formats.Hex.write(it) }
}
