package com.wasimaster.wmchroma.compat

import java.awt.GraphicsEnvironment
import kotlin.math.abs
import kotlin.math.roundToInt

internal actual fun displayPixels(): Pair<Int, Int>? = runCatching {
    val device = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
    val config = device.defaultConfiguration
    // Java measures a scaled screen in its larger units, rounded. Where the display mode is
    // within that rounding it is exact; on a Mac it can be in those units itself.
    val w = (config.bounds.width * config.defaultTransform.scaleX).roundToInt()
    val h = (config.bounds.height * config.defaultTransform.scaleY).roundToInt()
    val mode = device.displayMode
    if (abs(mode.width - w) <= 2 && abs(mode.height - h) <= 2) mode.width to mode.height else w to h
}.getOrNull()
