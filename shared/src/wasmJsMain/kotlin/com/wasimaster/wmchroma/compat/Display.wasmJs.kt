@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.wasimaster.wmchroma.compat

import kotlin.math.roundToInt

// Some browsers count the page's zoom in devicePixelRatio, and do not say how much of it that is.
private fun screenWidth(): Double = js("window.screen.width * window.devicePixelRatio")

private fun screenHeight(): Double = js("window.screen.height * window.devicePixelRatio")

internal actual fun displayPixels(): Pair<Int, Int>? = screenWidth().roundToInt() to screenHeight().roundToInt()
