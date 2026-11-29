package com.wasimaster.wmchroma.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** Whether the system asks for less motion (a browser's `prefers-reduced-motion`). Each app provides it. */
val LocalSystemAnimationsOff = compositionLocalOf { false }

@Composable
fun rememberSystemAnimationsOff(): Boolean = LocalSystemAnimationsOff.current
