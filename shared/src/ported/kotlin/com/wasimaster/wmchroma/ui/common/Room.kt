// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/Room.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
 * A hinge, or a fold held part open, that parts a screen in two. [start] of the screen comes
 * before it (above it, or on the side reading starts from), [end] comes after it, and [gap] is
 * what it hides between them. It is [upright] when it runs from top to bottom.
 */
@Immutable
data class Fold(val upright: Boolean, val start: Dp, val gap: Dp, val end: Dp)

/**
 * How much room the window gives the app, measured where the app is drawn, so a split screen or
 * a freeform window counts, not the screen it sits on. A Lab tool also gets the [fold] that parts
 * its screen, if there is one.
 */
@Immutable
data class Room(val width: Dp, val height: Dp, val fold: Fold? = null) {
    /** A phone on its side, or a window as short: height is what runs out first. */
    val short: Boolean get() = height < 480.dp

    /** Wide enough that the tabs move to a rail down the side and a screen can split in two. */
    val wide: Boolean get() = width >= 600.dp

    /** Room for two columns of the same kind side by side: settings, a list of tools. */
    val roomy: Boolean get() = width >= 840.dp

    /**
     * A screen with a picture and its controls puts them side by side: on a phone on its side, a
     * foldable or tablet held landscape, and anything wider than a tall tablet. Held upright, a
     * foldable or tablet keeps one column, which has room enough down the screen. Held like a
     * book, part open, it has a pane on each side of the fold.
     */
    val split: Boolean get() = book != null || wide && (width > height || roomy)

    /** The fold between two sides, held like a book, when each has room for a pane. */
    val book: Fold? get() = fold?.takeIf { it.upright && it.start >= 280.dp && it.end >= 280.dp }

    /** The fold with a half above it and one below, stood like a small laptop, when each has room. */
    val tabletop: Fold? get() = fold?.takeIf { !it.upright && it.start >= 300.dp && it.end >= 280.dp }

    /** A tool's result and its controls are side by side. Stood like a laptop, they are above and below. */
    val beside: Boolean get() = split && tabletop == null

    /** A tool's result has a pane to itself, beside its controls or above them. */
    val apart: Boolean get() = split || tabletop != null

    /**
     * How wide a tool's controls are beside its result: nearly half of a small window. On a big
     * one they stop growing, and the result gets the rest.
     */
    val side: Dp get() = book?.end ?: (width * 0.46f).coerceAtMost(440.dp)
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
 * [sideWidth] wide (or [sideFraction] of the width) and scrolls on its own. Held like a book,
 * they meet at the fold instead. It takes a screen's full width, which the fold is measured from.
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
    val book = LocalRoom.current.book
    androidx.compose.foundation.layout.Row(modifier.fillMaxSize()) {
        val mainWidth = when {
            book != null -> Modifier.width(book.start)
            sideWidth == Dp.Unspecified -> Modifier.weight(1f - sideFraction)
            else -> Modifier.weight(1f)
        }
        val besideIt = when {
            book != null -> Modifier.weight(1f)
            sideWidth == Dp.Unspecified -> Modifier.weight(sideFraction)
            else -> Modifier.width(sideWidth)
        }
        Box(mainWidth.fillMaxHeight(), content = main)
        Spacer(Modifier.width(book?.gap ?: 0.dp))
        androidx.compose.foundation.layout.Column(
            besideIt.fillMaxHeight()
                .then(if (sideScroll) Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier),
            content = side,
        )
    }
}

/**
 * [above] and [below] a [fold] that is stood like a small laptop. It reaches the foot of the
 * screen, which the fold is measured from, and keeps [below] clear of the navigation bar itself.
 */
@Composable
fun FoldPanes(
    fold: Fold,
    modifier: Modifier = Modifier,
    above: @Composable BoxScope.() -> Unit,
    below: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    androidx.compose.foundation.layout.Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), content = above)
        Spacer(Modifier.height(fold.gap))
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().height(fold.end).navigationBarsPadding(), content = below)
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
