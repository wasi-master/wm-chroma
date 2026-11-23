package com.wasimaster.wmchroma.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wasimaster.wmchroma.engine.Colour

/**
 * What the person is working on, shared by every screen: the colour in the editor and the last
 * one they settled on. [colour] moves with a finger; [committed] moves when the finger lifts,
 * and the theme follows [committed] so the chrome does not flicker through a drag.
 */
@Stable
class Session {
    var colour by mutableStateOf(DEFAULT)
        private set
    var committed by mutableStateOf(DEFAULT)
        private set

    /** A change in progress. */
    fun preview(c: Colour) {
        colour = c
    }

    /** A change the person meant: the end of a drag, a typed value, a swatch opened. */
    fun commit(c: Colour = colour) {
        colour = c
        committed = c
    }

    companion object {
        val DEFAULT = Colour.oklch(0.62, 0.14, 40.0)
    }
}
