// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/Folds.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection

/** A hinge or a half-open fold across the window, [bounds] in the window's pixels. */
data class Hinge(val upright: Boolean, val bounds: IntRect)

/**
 * The hinge or half-open fold that parts this window in two, or null. A fold opened flat does not
 * part it: the screen runs straight across.
 */
@Composable
fun rememberHinge(): Hinge? = null

/** The [Room] for the Lab's tools, with the fold that parts their screens, or null outside the app's own window. */
val LocalToolRoom = compositionLocalOf<Room?> { null }

/** Where this parts a screen that takes up [area] of the window, or null when it misses it. */
fun Hinge.across(area: IntRect, density: Density, direction: LayoutDirection): Fold? {
    val before = if (upright) bounds.left - area.left else bounds.top - area.top
    val after = if (upright) area.right - bounds.right else area.bottom - bounds.bottom
    if (before <= 0 || after <= 0) return null
    // Read from right to left, the right side comes first.
    val turned = upright && direction == LayoutDirection.Rtl
    return with(density) {
        Fold(
            upright,
            start = (if (turned) after else before).toDp(),
            gap = (if (upright) bounds.width else bounds.height).toDp(),
            end = (if (turned) before else after).toDp(),
        )
    }
}
