package com.wasimaster.wmchroma.ui.common

import androidx.compose.runtime.Composable

// The phone's shell access (Shizuku or root) has no equal here, so what needs it is never offered.

@Composable
fun rememberShellReady(): Boolean = false

fun openSystemSettings() = Unit
