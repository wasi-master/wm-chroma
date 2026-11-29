// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/Room.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How much room the window gives the app, measured where the app is drawn, so a split screen or
 * a freeform window counts, not the screen it sits on.
 */
@Immutable
data class Room(val width: Dp, val height: Dp) {
    /** A phone on its side, or a window as short: height is what runs out first. */
    val short: Boolean get() = height < 480.dp

    /** Wide enough that the tabs move to a rail down the side and a screen can split in two. */
    val wide: Boolean get() = width >= 600.dp

    /** Room for two columns of the same kind side by side: settings, a list of tools. */
    val roomy: Boolean get() = width >= 840.dp

    /**
     * A screen with a picture and its controls puts them side by side: on a phone on its side, a
     * foldable or tablet held landscape, and anything wider than a tall tablet. Held upright, a
     * foldable or tablet keeps one column, which has room enough down the screen.
     */
    val split: Boolean get() = wide && (width > height || roomy)
}

val LocalRoom = staticCompositionLocalOf { Room(400.dp, 800.dp) }

/** The longest a line of reading or a column of rows should run before it gets hard to follow. */
val READING_WIDTH = 640.dp

/**
 * Centres [content] in a column no wider than [max]: on a phone it fills the width as before, on a
 * tablet the rows stop growing past what reads well.
 */
@Composable
fun Centred(modifier: Modifier = Modifier, max: Dp = READING_WIDTH, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = max).fillMaxWidth(), content = content)
    }
}

/**
 * Two panes side by side, the window's height each: [main] takes what [side] leaves, [side] is
 * [sideWidth] wide (or [sideFraction] of the width) and scrolls on its own.
 */
@Composable
fun SidePanes(
    modifier: Modifier = Modifier,
    sideWidth: Dp = Dp.Unspecified,
    sideFraction: Float = 0.5f,
    sideScroll: Boolean = true,
    main: @Composable BoxScope.() -> Unit,
    side: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    androidx.compose.foundation.layout.Row(modifier.fillMaxSize()) {
        Box(Modifier.weight(if (sideWidth == Dp.Unspecified) 1f - sideFraction else 1f).fillMaxHeight(), content = main)
        androidx.compose.foundation.layout.Column(
            (if (sideWidth == Dp.Unspecified) Modifier.weight(sideFraction) else Modifier.width(sideWidth)).fillMaxHeight()
                .then(if (sideScroll) Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier),
            content = side,
        )
    }
}

/**
 * Holds a picture of shape [aspect] (width over height) to [maxHeight], centred, so it fits a
 * short pane and leaves its controls in view. Unbounded when [maxHeight] is unspecified.
 */
fun Modifier.fitHeight(maxHeight: Dp, aspect: Float): Modifier =
    if (maxHeight == Dp.Unspecified) this
    else this.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = maxHeight * aspect)

/** Side padding that centres a column [max] wide within [width], or [min] when the window is narrower. */
fun sideGutter(width: Dp, max: Dp = READING_WIDTH, min: Dp = 0.dp): Dp = maxOf(min, (width - max) / 2)
