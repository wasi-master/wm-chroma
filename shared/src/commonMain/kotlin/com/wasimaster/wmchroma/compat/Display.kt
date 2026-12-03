package com.wasimaster.wmchroma.compat

/** The screen's width and height in its own pixels, or null where that cannot be read. */
internal expect fun displayPixels(): Pair<Int, Int>?
