// Copied from ui/pickers/src/main/java/com/wasimaster/wmchroma/ui/pickers/AreaHandoff.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * What a picker's area tells the switch that swaps it for an area of another kind (the wheel for
 * a plane, say): whether it has a picture to show yet, and where its thumb is, so the thumb can
 * travel from one area to the next instead of vanishing from one and appearing on the other.
 */
@Stable
class AreaHandoff(ready: Boolean) {
    /** True once the area has something to show. A plane is not ready until it has a picture made at its own size. */
    var ready by mutableStateOf(ready)

    /** While true the area leaves its own thumb out: the switch is carrying it to its new place. */
    var carrying by mutableStateOf(false)

    /** Where the area's round thumb was last drawn, in its pixels; unspecified for an area without one. */
    var thumb: Offset = Offset.Unspecified
}

/** The round thumb the wheel and the planes share: the colour, a white ring and a thin dark rim round that. */
fun DrawScope.roundThumb(at: Offset, fill: Color, r: Float) {
    drawCircle(fill, r, at)
    drawCircle(Color.White, r, at, style = Stroke(3.dp.toPx()))
    drawCircle(Color.Black.copy(alpha = 0.45f), r + 1.5.dp.toPx(), at, style = Stroke(1.dp.toPx()))
}
