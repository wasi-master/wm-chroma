// Copied from ui/pickers/src/main/java/com/wasimaster/wmchroma/ui/pickers/Bubble.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * The colour being made, in a bubble that floats above a held thumb at [at], clear of the finger
 * that covers the thumb itself. [shown] fades it in and out (0 to 1); [checker] backs it when the
 * colour is see-through. Kept inside [minX]..[maxX] across. Drawn outside the caller's bounds.
 */
fun DrawScope.colourBubble(at: Offset, fill: Color, shown: Float, checker: Color, minX: Float = 0f, maxX: Float = size.width) {
    if (shown <= 0.01f) return
    val bw = 52.dp.toPx(); val bh = 36.dp.toPx(); val lift = 22.dp.toPx()
    val left = (at.x - bw / 2).coerceIn(minX, (maxX - bw).coerceAtLeast(minX))
    val top = at.y - lift - bh
    val body = RoundRect(left, top, left + bw, top + bh, CornerRadius(12.dp.toPx()))
    val tipX = at.x.coerceIn(left + 12.dp.toPx(), left + bw - 12.dp.toPx())
    val tip = Path().apply { moveTo(tipX - 7.dp.toPx(), top + bh - 1); lineTo(tipX, top + bh + 7.dp.toPx()); lineTo(tipX + 7.dp.toPx(), top + bh - 1); close() }
    val outline = Path().apply { addRoundRect(body); addPath(tip) }
    drawPath(outline, Color.Black.copy(alpha = 0.35f * shown), style = Stroke(4.dp.toPx()))
    if (fill.alpha < 0.999f) drawPath(outline, checker.copy(alpha = shown))
    drawPath(outline, fill.copy(alpha = fill.alpha * shown))
    drawPath(outline, Color.White.copy(alpha = shown), style = Stroke(2.dp.toPx()))
}
