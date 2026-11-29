package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.ui.graphics.Paint
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.Slice

// The GPU's planes and graphs. Not brought over yet: [PlaneShader.make] and [SliceShader.make]
// give null, as they do on a phone that cannot make the shaders, and the pickers draw on the CPU.

internal class PlaneShader private constructor() {
    val paint = Paint()

    @Suppress("UNUSED_PARAMETER")
    fun set(
        plane: Plane, fixed: Double, span: Double, gamut: Gamut, w: Float, h: Float,
        u0: Float, v0: Float, zoom: Float,
        surround: Int, fence: Int, fenceAlpha: Float, fenceWidth: Float, dashOn: Float, dashOff: Float,
    ) = Unit

    companion object {
        @Suppress("UNUSED_PARAMETER")
        fun draws(plane: Plane): Boolean = false
        fun make(): PlaneShader? = null
    }
}

internal class SliceShader private constructor() {
    val paint = Paint()

    @Suppress("UNUSED_PARAMETER")
    fun set(
        slice: Slice, space: Space, fixed: Double, span: Double, fill: Gamut, w: Float, h: Float,
        outlines: List<Gamut>, outlineAlpha: FloatArray,
        surround: Int, fence: Int, fenceWidth: Float,
    ) = Unit

    companion object {
        fun make(): SliceShader? = null
    }
}
