// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/common/ChipRow.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * A row of chips that scrolls sideways. Its edges fade out while there is more to see that way,
 * so a cut-off chip reads as "more this way" rather than as the end of the row.
 */
@Composable
fun ChipRow(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    spacing: Dp = 8.dp,
    state: ScrollState = rememberScrollState(),
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val f = 32.dp.toPx().coerceAtMost(size.width / 3)
                if (state.canScrollBackward) drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, f),
                    Offset.Zero, Size(f, size.height), blendMode = BlendMode.DstIn,
                )
                if (state.canScrollForward) drawRect(
                    Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - f, size.width),
                    Offset(size.width - f, 0f), Size(f, size.height), blendMode = BlendMode.DstIn,
                )
            }
            .horizontalScroll(state)
            .padding(horizontal = padding),
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * Keeps the chosen chip of a [ChipRow] in view. Give the row [scroll] and mark each chip with
 * [chip]: when the row first shows (a sheet opening on the last picker, say) it starts with that
 * chip in sight, and when another is chosen the row glides just far enough to show it whole,
 * clear of the faded edge. Only the row moves, never the page it sits in.
 */
@Stable
class ChipFocus internal constructor(val scroll: ScrollState) {
    internal val placed = mutableStateMapOf<Any, LayoutCoordinates>()

    fun Modifier.chip(key: Any): Modifier = onPlaced { placed[key] = it }
}

@Composable
fun rememberChipFocus(selected: Any?): ChipFocus {
    val scroll = rememberScrollState()
    val focus = remember(scroll) { ChipFocus(scroll) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val margin = with(LocalDensity.current) { 32.dp.roundToPx() }
    // The first time the row lays out it jumps, so it opens already there; after that it glides.
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(focus, selected, rtl) {
        if (selected == null) return@LaunchedEffect
        val chip = snapshotFlow { focus.placed[selected]?.takeIf { it.isAttached } }.filterNotNull().first()
        val row = chip.parentLayoutCoordinates ?: return@LaunchedEffect
        val view = scroll.viewportSize
        if (view <= 0) return@LaunchedEffect
        // The row's padding is inside the scrolled content, the same on both sides.
        val pad = ((scroll.maxValue + view - row.size.width) / 2).coerceAtLeast(0)
        val x = chip.positionInParent().x.roundToInt()
        val start = pad + if (rtl) row.size.width - x - chip.size.width else x
        val end = start + chip.size.width
        val now = scroll.value
        val to = when {
            start - margin < now -> start - margin
            end + margin > now + view -> end + margin - view
            else -> now
        }.coerceIn(0, scroll.maxValue)
        if (to != now) { if (first[0]) scroll.scrollTo(to) else scroll.animateScrollTo(to) }
        first[0] = false
    }
    return focus
}
