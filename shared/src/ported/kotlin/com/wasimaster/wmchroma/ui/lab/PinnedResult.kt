// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/PinnedResult.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.ui.common.LocalRoom
import kotlin.math.roundToInt

/** How tall a result with words on it is before it shrinks ([full]) and once it has ([least]). */
@Immutable
internal class ResultHeights(val full: Dp, val least: Dp)

/**
 * A tool in one scrolling column whose [result] stays in view: [above] scrolls away, then the
 * result holds to the top and shrinks under the finger as [controls] come up, and stays there,
 * small, while they go under it. Scrolled back, it grows again. It shrinks no further than the
 * scroll there is, so a screen that fits leaves it whole.
 *
 * The result is drawn smaller, not laid out again, so a picture keeps its proportions and what
 * can be touched on it still can. Once small it takes about [share] of the window's height, or
 * 65% of its own if that is less. A result with words on it gives [heights] instead: it keeps
 * its width and its text size and only loses height, so it has to fill the space it is given.
 *
 * Shrinking leaves space beside a scaled result. [start] and [end] slide into it from the
 * screen's edges, for what scrolled away with [above]. They are as tall as the small result at
 * most, so a longer one has to scroll by itself. Where there is too little width for them,
 * neither shows.
 *
 * In a very short window everything scrolls, as there is no room to hold the result.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PinnedResult(
    result: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    share: Float = 0.25f,
    heights: ResultHeights? = null,
    above: @Composable () -> Unit = {},
    start: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    controls: @Composable () -> Unit,
) {
    val room = LocalRoom.current
    val pins = room.height >= 480.dp
    val small = (room.height * share).coerceIn(120.dp, 320.dp)
    val scroll = rememberScrollState()
    val pin = remember(scroll) { ResultPin(scroll) }
    // What is focused by a keyboard is brought out from under the result, not only into the
    // column. Rows inside that scroll sideways keep the usual rule.
    val usual = LocalBringIntoViewSpec.current
    val aside by remember(pin) { derivedStateOf { pin.gone > ASIDE } }
    val clear = remember(pin, usual) { ClearOfResult(pin, usual) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides clear) {
        Layout(
            content = {
                CompositionLocalProvider(LocalBringIntoViewSpec provides usual) {
                    Column(Modifier.fillMaxWidth()) { above() }
                    // What the controls go under. It takes touches, so none reach them through it.
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {}
                    Box(
                        if (heights == null) Modifier.then(StaysPut(pin))
                        else Modifier.then(StaysPut(pin)).fillMaxWidth().layout { measurable, constraints ->
                            // Only this is laid out again as it shrinks; the column sees one height.
                            val full = heights.full.roundToPx()
                            val now = full - pin.cut
                            val placeable = measurable.measure(constraints.copy(minHeight = now, maxHeight = now))
                            layout(placeable.width, full) { placeable.place(0, 0) }
                        },
                        contentAlignment = Alignment.TopCenter,
                    ) { result() }
                    Column(Modifier.fillMaxWidth().padding(bottom = 32.dp)) { controls() }
                    Box(StaysPut(pin)) { if (aside) start?.invoke() }
                    Box(StaysPut(pin)) { if (aside) end?.invoke() }
                }
            },
            modifier = modifier.fillMaxSize().verticalScroll(scroll),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val across = Constraints(minWidth = width, maxWidth = width)
            val top = measurables[0].measure(across)
            pin.start = top.height
            // Set before the result is measured, which reads it.
            if (heights != null) pin.range = if (pins) (heights.full - heights.least).roundToPx().coerceAtLeast(0) else 0
            val shown = measurables[2].measure(if (heights != null) across else Constraints(maxWidth = width))
            if (heights == null) pin.range = if (pins) shown.height - minOf(small.roundToPx(), (shown.height * 0.65f).roundToInt()) else 0
            pin.covered = if (pins) shown.height - pin.range else 0
            val back = measurables[1].measure(Constraints.fixed(width, shown.height))
            val under = measurables[3].measure(across)
            // The small result's height and width, and the space that leaves on each side of it.
            val least = shown.height - pin.range
            val slim = if (heights == null && shown.height > 0) shown.width * least / shown.height else width
            val side = minOf((width - slim) / 2, 168.dp.roundToPx())
            val fits = if (pins && side >= 72.dp.roundToPx()) Constraints(minWidth = side, maxWidth = side, maxHeight = least) else null
            val before = fits?.let { measurables[4].measure(it) }
            val after = fits?.let { measurables[5].measure(it) }
            val lift = 3.dp.toPx()
            val fade = 8.dp.toPx()
            layout(width, (top.height + shown.height + under.height).coerceAtLeast(constraints.minHeight)) {
                top.place(0, 0)
                under.place(0, top.height + shown.height)
                // Read only here, so a scroll places these again and measures nothing.
                val y = if (pins) maxOf(top.height, scroll.value) else top.height
                val cut = pin.cut
                if (pins) back.placeWithLayer(0, y - cut, 1f) {
                    // A shadow once the controls start to go under it.
                    shadowElevation = lift * ((scroll.value - pin.start - pin.range) / fade).coerceIn(0f, 1f)
                }
                // In from the edges over the last of the shrinking, so they never cross the result.
                val near = ((pin.gone - ASIDE) / (1f - ASIDE)).coerceIn(0f, 1f)
                fun beside(piece: Placeable?, left: Boolean) {
                    if (piece == null) return
                    val x = if (left) (width - slim) / 2 - side else (width + slim) / 2
                    piece.placeWithLayer(x, y + (shown.height - cut - piece.height) / 2, 1.5f) {
                        alpha = near
                        translationX = (1f - near) * (if (left) -side else side)
                    }
                }
                beside(before, left = layoutDirection == LayoutDirection.Ltr)
                beside(after, left = layoutDirection == LayoutDirection.Rtl)
                if (heights != null) shown.place(0, y, 2f)
                else shown.placeWithLayer((width - shown.width) / 2, y, 2f) {
                    val k = if (shown.height > 0) (shown.height - cut) / shown.height.toFloat() else 1f
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = k
                    scaleY = k
                }
            }
        }
    }
}

/** How much of the shrinking is done before anything comes in beside the result. */
private const val ASIDE = 0.65f

/** Where a result starts in its column and how far it shrinks, in pixels. */
@Stable
private class ResultPin(private val scroll: ScrollState) {
    /** How far the column scrolls before the result holds to the top: the height of what is above it. */
    var start by mutableIntStateOf(0)

    /** How much height it loses, all told. */
    var range by mutableIntStateOf(0)

    /** How much of the top it covers once it is small. */
    var covered by mutableIntStateOf(0)

    /** How much height it has lost: as much as the column has scrolled since it was held. */
    val cut: Int get() = (scroll.value - start).coerceIn(0, range)

    /** How far through shrinking it is, from 0 to 1. One that does not shrink stays at 0. */
    val gone: Float get() = if (range > 0) cut / range.toFloat() else 0f
}

/**
 * Keeps focus on something in the small result, or beside it, from scrolling the column: it is
 * all in view there, and scrolling would only take it away. A list inside still scrolls to what
 * is focused. Until the result is small, the column scrolls to it as usual.
 */
private data class StaysPut(val pin: ResultPin) : ModifierNodeElement<StaysPutNode>() {
    override fun create() = StaysPutNode(pin)

    override fun update(node: StaysPutNode) {
        node.pin = pin
    }
}

private class StaysPutNode(var pin: ResultPin) : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        if (pin.gone >= 1f) return
        bringIntoView {
            boundsProvider()?.takeIf { childCoordinates.isAttached }?.translate(requireLayoutCoordinates().localPositionOf(childCoordinates, Offset.Zero))
        }
    }
}

/** Brings what is focused into the part of the column that the small result leaves clear. */
@OptIn(ExperimentalFoundationApi::class)
private class ClearOfResult(private val pin: ResultPin, private val usual: BringIntoViewSpec) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        usual.calculateScrollDistance(offset - pin.covered, size, containerSize - pin.covered)
}
