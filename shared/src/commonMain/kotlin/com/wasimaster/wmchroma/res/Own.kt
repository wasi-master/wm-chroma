package com.wasimaster.wmchroma.res

import com.wasimaster.wmchroma.PlatformKind
import com.wasimaster.wmchroma.Wiring

/** Text the phone has no use for; everything else comes from its resources. */
object OwnText {
    /** Under "Pick from screen". */
    val captureScreen: String get() = when (Wiring.platform.kind) {
        PlatformKind.DESKTOP -> "Takes a picture of the screen, without this window, to place pins on"
        PlatformKind.WEB -> "Point at any ${if (Strings.american) "color" else "colour"} on the screen, even outside the browser"
    }
    val captureScreenFailed: String get() = "The screen could not be captured"
}
