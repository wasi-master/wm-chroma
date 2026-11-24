package com.wasimaster.wmchroma.ui.common

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A row of chips that scrolls sideways. Its edges fade out while there is more to see that way,
 * so a cut-off chip reads as "more this way" rather than as the end of the row.
 */
@Composable
fun ChipRow(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    spacing: Dp = 8.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val state = rememberScrollState()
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
