package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.image.PlaneRenderer
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.checker
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlin.math.abs

private data class TrackKey(val base: Colour, val channel: Int, val gamut: Gamut, val deep: Boolean)

private const val TRACK_PX = 120

/**
 * One coordinate of one space, as a slider whose track shows what each position would look
 * like. [colour] must be in the slider's space. [channel] 3 is alpha.
 *
 * [detents] are values the thumb settles on when it comes within [detentPull] of them, with a
 * tick; [fenceAt] is where the track leaves sRGB, marked with a notch.
 *
 * [trackColour] supplies the other coordinates the track is drawn with, when [colour]'s own
 * would make it useless: a hue track for black is black from end to end.
 */
@Composable
fun ChannelSlider(
    colour: Colour,
    channel: Int,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    detents: List<Double> = emptyList(),
    detentPull: Double = 0.0,
    trackColour: Colour = colour,
    onChange: (Colour) -> Unit,
    onCommit: (Colour) -> Unit,
) {
    val space = colour.space
    val isAlpha = channel == 3
    val min = if (isAlpha) 0.0 else space.channels[channel].min
    val max = if (isAlpha) 1.0 else space.channels[channel].max
    val display = LocalGamut.current
    val cc = LocalChromaColors.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    // The track depends on the other coordinates only: normalise this one away so a drag along it does not re-render it.
    val trackBase = if (isAlpha) trackColour.copy(alpha = 1.0) else trackColour.with(channel, min)
    val image by rememberRendered(TrackKey(trackBase, channel, display, LocalDeepColour.current)) { k ->
        when {
            k.channel == 3 -> null
            k.deep -> FloatArray(TRACK_PX * 4).also { PlaneRenderer.trackLinear(k.base, k.channel, TRACK_PX, k.gamut, it) }.let { linearToBitmap(it, TRACK_PX, 1) }
            else -> ByteArray(TRACK_PX * 4).also { PlaneRenderer.track(k.base, k.channel, TRACK_PX, k.gamut, it) }.let { rgbaToBitmap(it, TRACK_PX, 1, k.gamut) }
        }
    }
    val solid = colour.copy(alpha = 1.0).shown()
    val fill = colour.shown()
    val raw = colour[channel]
    val current = if (raw.isNaN()) min else raw
    val t = ((current - min) / (max - min)).toFloat().coerceIn(0f, 1f)
    var pressed by remember { mutableStateOf(false) }
    val grow by animateFloatAsState(if (pressed) 1.15f else 1f, motion.release(), label = "thumb")
    val latest by rememberUpdatedState(colour)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    val stops by rememberUpdatedState(detents)

    fun at(x: Float, width: Float, inDetent: BooleanArray): Colour {
        var v = min + (x / width).toDouble().coerceIn(0.0, 1.0) * (max - min)
        val near = stops.minByOrNull { abs(it - v) }
        val snapped = near != null && abs(near - v) <= detentPull
        if (snapped) v = near
        if (snapped && !inDetent[0]) haptics.detent()
        inDetent[0] = snapped
        return latest.with(channel, v)
    }

    Row(modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(28.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            Modifier
                .weight(1f)
                .height(44.dp)
                .semantics {
                    contentDescription = label
                    stateDescription = value
                    progressBarRangeInfo = ProgressBarRangeInfo(current.toFloat(), min.toFloat()..max.toFloat())
                    setProgress { target ->
                        val c = latest.with(channel, target.toDouble().coerceIn(min, max))
                        commit(c); true
                    }
                }
                .pointerInput(channel, min, max) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val w = size.width.toFloat()
                        val inDetent = booleanArrayOf(false)
                        pressed = true
                        var c = at(down.position.x, w, inDetent)
                        change(c)
                        var moved = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!p.pressed) break
                            if (p.positionChange() != Offset.Zero) {
                                moved = true
                                p.consume()
                                c = at(p.position.x, w, inDetent)
                                change(c)
                            }
                        }
                        pressed = false
                        if (!moved) haptics.click()
                        commit(c)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                val r = size.height / 2
                val track = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
                clipPath(track) {
                    if (isAlpha) {
                        checker(cc.checkerA, cc.checkerB, 7.dp.toPx())
                        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(solid.copy(alpha = 0f), solid)))
                    } else {
                        drawRect(cc.surround)
                        image?.let { drawImage(it, srcOffset = IntOffset.Zero, srcSize = IntSize(TRACK_PX, 1), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Low) }
                    }
                }
                for (d in detents) {
                    val x = ((d - min) / (max - min)).toFloat() * size.width
                    drawLine(cc.fence.copy(alpha = 0.35f), Offset(x, size.height * 0.15f), Offset(x, size.height * 0.85f), 1.dp.toPx())
                }
                val cx = r + t * (size.width - 2 * r)
                val tr = (r + 2.dp.toPx()) * grow
                drawCircle(fill, tr - 2.dp.toPx(), Offset(cx, size.height / 2))
                drawCircle(Color.White, tr - 2.dp.toPx(), Offset(cx, size.height / 2), style = Stroke(3.dp.toPx()))
                drawCircle(Color.Black.copy(alpha = 0.4f), tr - 0.5.dp.toPx(), Offset(cx, size.height / 2), style = Stroke(1.dp.toPx()))
                // While held, the colour being made floats above the thumb, clear of the finger.
                val shownFor = ((grow - 1f) / 0.15f).coerceIn(0f, 1f)
                if (shownFor > 0.01f) {
                    val bw = 52.dp.toPx(); val bh = 36.dp.toPx(); val lift = 10.dp.toPx()
                    val left = (cx - bw / 2).coerceIn(0f, size.width - bw)
                    val top = -bh - lift
                    val corner = CornerRadius(12.dp.toPx())
                    val body = androidx.compose.ui.geometry.RoundRect(left, top, left + bw, top + bh, corner)
                    val tip = Path().apply { moveTo(cx - 7.dp.toPx(), top + bh - 1); lineTo(cx, top + bh + 7.dp.toPx()); lineTo(cx + 7.dp.toPx(), top + bh - 1); close() }
                    val outline = Path().apply { addRoundRect(body); addPath(tip) }
                    drawPath(outline, Color.Black.copy(alpha = 0.35f * shownFor), style = Stroke(4.dp.toPx()))
                    // Filled by its own outline: the bubble sits above this canvas, where a plain
                    // rectangle fill would not reach.
                    if (fill.alpha < 0.999f) drawPath(outline, cc.checkerA.copy(alpha = shownFor))
                    drawPath(outline, fill.copy(alpha = fill.alpha * shownFor))
                    drawPath(outline, Color.White.copy(alpha = shownFor), style = Stroke(2.dp.toPx()))
                }
            }
        }
        Text(
            value,
            Modifier.width(64.dp).padding(start = 8.dp),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}
