package com.wasimaster.wmchroma.ui.common

import android.app.WallpaperManager
import android.content.Context
import android.os.Build

/**
 * The wallpaper's main colour, as Android reports it, or null where it cannot (before 8.1, a
 * live wallpaper that says nothing, or a work profile that hides it).
 */
fun wallpaperSeed(context: Context): Int? {
    if (Build.VERSION.SDK_INT < 27) return null
    return runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb() }.getOrNull()
}
