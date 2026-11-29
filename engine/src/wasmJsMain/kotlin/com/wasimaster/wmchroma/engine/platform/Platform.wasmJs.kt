package com.wasimaster.wmchroma.engine.platform

import kotlin.time.Clock

actual fun fixed(v: Double, places: Int): String = fixedPortable(v, places)

/** A page has one thread. */
actual fun forBands(n: Int, band: (Int) -> Unit) {
    for (i in 0 until n) band(i)
}

actual val cores: Int get() = 1

actual fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
