package com.wasimaster.wmchroma.engine.platform

import java.util.Locale
import java.util.stream.IntStream

actual fun fixed(v: Double, places: Int): String = String.format(Locale.ROOT, "%.${places}f", v)

actual fun forBands(n: Int, band: (Int) -> Unit) = IntStream.range(0, n).parallel().forEach { band(it) }

actual val cores: Int get() = Runtime.getRuntime().availableProcessors()

actual fun nowMillis(): Long = System.currentTimeMillis()
