package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.abs

private data class TrackKey(val base: Colour, val channel: Int, val gamut: Gamut, val deep: Boolean)

private const val TRACK_PX = 120

/** How fast the thumb follows the finger at each distance from the track: whole, half, quarter, tenth. */
private val FINE = floatArrayOf(1f, 0.5f, 0.25f, 0.1f)

/**
 * One coordinate of one space, as a slider whose track shows what each position would look
 * like. [colour] must be in the slider's space. [channel] 3 is alpha.
 *
 * [detents] are values the thumb stops at as it passes them, with a tick, until the finger has
 * gone [detentPull] beyond; every value either side stays reachable, approaching from that side.
 * With the finger held away from the track for fine movement, there are no detents.
 *
 * Tapping the value at the end edits it as a number; [scale] is how the shown number relates to
 * the stored one (255 for sRGB channels, 100 for percentages).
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
    scale: Double = 1.0,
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

    /**
     * The value for finger position [x]. A detent catches the thumb when the finger crosses it,
     * and lets go once the finger is [detentPull] past; [hold] carries the caught detent and the
     * last raw value between moves.
     */
    fun at(x: Float, width: Float, hold: DoubleArray, fine: Boolean): Colour {
        val v = min + (x / width).toDouble().coerceIn(0.0, 1.0) * (max - min)
        val prev = hold[1]
        hold[1] = v
        var out = v
        if (fine || prev.isNaN()) {
            hold[0] = Double.NaN
        } else if (!hold[0].isNaN()) {
            if (abs(v - hold[0]) <= detentPull) out = hold[0] else hold[0] = Double.NaN
        } else {
            val crossed = stops.firstOrNull { d -> (prev < d && d <= v) || (prev > d && d >= v) }
            if (crossed != null) { hold[0] = crossed; out = crossed; haptics.detent() }
        }
        return latest.with(channel, out)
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
                        val hold = doubleArrayOf(Double.NaN, Double.NaN)
                        pressed = true
                        var c = at(down.position.x, w, hold, fine = false)
                        change(c)
                        var moved = false
                        // Fine adjustment: the farther the finger strays from the track, the
                        // slower the thumb follows it, in four steps, with a tick at each change.
                        var x = down.position.x
                        var tier = 0
                        val step = 48.dp.toPx()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val p = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!p.pressed) break
                            // Read the movement before consuming it: once consumed it reads as zero.
                            val delta = p.positionChange()
                            if (delta != Offset.Zero) {
                                moved = true
                                p.consume()
                                val away = abs(p.position.y - size.height / 2f)
                                val t = (away / step).toInt().coerceIn(0, 3)
                                if (t != tier) { tier = t; haptics.tick() }
                                x = (x + delta.x * FINE[tier]).coerceIn(0f, w)
                                c = at(x, w, hold, fine = tier > 0)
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
                colourBubble(Offset(cx, size.height / 2), fill, ((grow - 1f) / 0.15f).coerceIn(0f, 1f), cc.checkerA)
            }
        }
        ValueField(value, label, Modifier.width(64.dp).padding(start = 8.dp)) { typed ->
            val n = typed.filter { it.isDigit() || it == '.' || it == '-' || it == ',' }.replace(',', '.').toDoubleOrNull() ?: return@ValueField
            val unit = if (isAlpha) 100.0 else scale
            commit(latest.with(channel, (n / unit).coerceIn(min, max)))
        }
    }
}

/** The number at the end of a slider; a tap turns it into a field to type a value into. */
@Composable
private fun ValueField(value: String, label: String, modifier: Modifier, onDone: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurface)
    if (!editing) {
        Text(
            value,
            modifier.clickable(onClickLabel = label) { editing = true },
            style = style,
            maxLines = 1,
        )
        return
    }
    val number = value.filter { it.isDigit() || it == '.' || it == '-' }
    var field by remember { mutableStateOf(TextFieldValue(number, TextRange(0, number.length))) }
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    fun finish() { if (editing) { editing = false; onDone(field.text) } }
    BasicTextField(
        field, { field = it },
        modifier
            .focusRequester(focus)
            .onFocusChanged { if (it.isFocused) focused = true else if (focused) finish() },
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finish() }),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { inner() }
        },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}
