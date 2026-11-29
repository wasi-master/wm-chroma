package com.wasimaster.wmsuite.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** How an app in the suite picks its light or dark look. */
enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

/** The suite's theme without what only Android has: wallpaper colours and television focus. */
@Composable
fun SuiteTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    lightColors: ColorScheme = WmLightColors,
    darkColors: ColorScheme = WmDarkColors,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    // Remembered: a scheme built afresh counts as a change and redraws every screen.
    val scheme = remember(dark, themeMode, lightColors, darkColors) {
        val base = if (dark) darkColors else lightColors
        if (themeMode == ThemeMode.AMOLED) base.amoled() else base
    }
    MaterialTheme(colorScheme = scheme, typography = WmTypography, shapes = WmShapes, content = content)
}
