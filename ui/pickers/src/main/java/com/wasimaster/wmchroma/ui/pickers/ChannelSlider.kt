package com.wasimaster.wmchroma.ui.pickers

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import com.wasimaster.wmchroma.engine.Space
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.abs

private data class TrackKey(val base: Colour, val channel: Int, val gamut: Gamut, val deep: Boolean)

/**
 * A track's picture and where it is not the real colour: [outside] holds the stretches (as
 * fractions of the width) that the screen cannot show, drawn with a stand-in and hatched over;
 * [srgbEdges] the points where a wider screen's track crosses out of sRGB, which hex and rgb() give.
 */
private class TrackImage(val image: ImageBitmap?, val outside: List<Pair<Float, Float>>, val srgbEdges: List<Float>, val space: Space, val channel: Int)

/**
 * What a slider keeps so it can turn into another coordinate in place, as when the picker above
 * changes model and H of HSV becomes L of OKLCH: the coordinate it was last drawn for, where its
 * thumb was, which track it showed, and where the change set out from. [seen] is read in drawing,
 * so it is state: the track must redraw when a change starts, even one that has nothing to animate.
 */
private class SliderMorph(seen: Any) {
    var seen by mutableStateOf(seen)
    var lastT = Float.NaN
    var lastImage: TrackImage? = null
    var fromT = Float.NaN
    var outImage: TrackImage? = null
}

/** A track's picture, stretched along the track, with its hatching. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.trackPicture(t: TrackImage) {
    t.image?.let { drawImage(it, srcOffset = IntOffset.Zero, srcSize = IntSize(TRACK_PX, 1), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Low) }
    hatch(t)
}

/** The stretches of [inside] that are false, as fractions of its length, each pixel a whole step wide. */
private fun runsOutside(inside: BooleanArray): List<Pair<Float, Float>> {
    val out = ArrayList<Pair<Float, Float>>()
    var start = -1
    for (x in 0..inside.size) {
        val outHere = x < inside.size && !inside[x]
        if (outHere && start < 0) start = x
        if (!outHere && start >= 0) { out += start.toFloat() / inside.size to x.toFloat() / inside.size; start = -1 }
    }
    return out
}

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
 * [label] is the letter shown; [spokenLabel] the whole name a screen reader says ("Hue", not
 * "H"), and [editLabel] the action of typing a value. With focus, the arrow keys move the thumb
 * a hundredth of the range, a tenth with Shift.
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
    spokenLabel: String = label,
    editLabel: String = spokenLabel,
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
    val rendered by rememberRendered(TrackKey(trackBase, channel, display, LocalDeepColour.current)) { k ->
        if (k.channel == 3) return@rememberRendered null
        val image = when {
            k.deep -> FloatArray(TRACK_PX * 4).also { PlaneRenderer.trackLinear(k.base, k.channel, TRACK_PX, k.gamut, it) }.let { linearToBitmap(it, TRACK_PX, 1) }
            else -> ByteArray(TRACK_PX * 4).also { PlaneRenderer.track(k.base, k.channel, TRACK_PX, k.gamut, it) }.let { rgbaToBitmap(it, TRACK_PX, 1, k.gamut) }
        }
        val shown = BooleanArray(TRACK_PX).also { PlaneRenderer.trackInside(k.base, k.channel, TRACK_PX, k.gamut, it) }
        val edges = if (k.gamut == Gamut.SRGB) emptyList() else {
            val srgb = BooleanArray(TRACK_PX).also { PlaneRenderer.trackInside(k.base, k.channel, TRACK_PX, Gamut.SRGB, it) }
            // Only where both sides are real: past the screen's own edge the hatching says enough.
            (1 until TRACK_PX).filter { x -> srgb[x] != srgb[x - 1] && shown[x] && shown[x - 1] }.map { it.toFloat() / TRACK_PX }
        }
        TrackImage(image, runsOutside(shown), edges, k.base.space, k.channel)
    }
    val solid = colour.copy(alpha = 1.0).shown()
    val fill = colour.shown()
    val raw = colour[channel]
    val current = if (raw.isNaN()) min else raw
    val t = ((current - min) / (max - min)).toFloat().coerceIn(0f, 1f)
    // When the slider turns into another coordinate (a picker of another model above), its thumb
    // travels from where it was to its place on the new one, and the old track fades into the new.
    val identity: Any = if (isAlpha) "alpha" else space to channel
    val morphing = remember { SliderMorph(identity) }
    val morph = remember { Animatable(1f) }
    LaunchedEffect(identity) {
        if (identity == morphing.seen) return@LaunchedEffect
        morphing.seen = identity
        morphing.fromT = morphing.lastT
        morphing.outImage = morphing.lastImage
        if (motion.still) { morph.snapTo(1f); return@LaunchedEffect }
        morph.snapTo(0f)
        morph.animateTo(1f, motion.glide())
    }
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

    val keys = remember { MutableInteractionSource() }
    val focused by keys.collectIsFocusedAsState()
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        // The letter is for the eye; the track below says the whole name.
        androidx.compose.animation.Crossfade(label, Modifier.widthIn(min = 28.dp).clearAndSetSemantics {}, animationSpec = motion.tween(220), label = "letter") { letter ->
            Text(letter, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Box(
            Modifier
                .weight(1f)
                .height(48.dp)
                .semantics {
                    contentDescription = spokenLabel
                    stateDescription = value
                    progressBarRangeInfo = ProgressBarRangeInfo(current.toFloat(), min.toFloat()..max.toFloat())
                    setProgress { target ->
                        val c = latest.with(channel, target.toDouble().coerceIn(min, max))
                        commit(c); true
                    }
                }
                .onKeyEvent { e ->
                    val dir = when (e.key) {
                        Key.DirectionRight -> 1; Key.DirectionUp -> 1
                        Key.DirectionLeft -> -1; Key.DirectionDown -> -1
                        else -> return@onKeyEvent false
                    }
                    if (e.type != KeyEventType.KeyDown) return@onKeyEvent true
                    val step = (max - min) * (if (e.isShiftPressed) 0.1 else 0.01)
                    val now = latest[channel].let { if (it.isNaN()) min else it }
                    commit(latest.with(channel, (now + dir * step).coerceIn(min, max)))
                    true
                }
                .focusable(interactionSource = keys)
                .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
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
                // The frame the coordinate changes in still shows the old one; the effect then starts the change.
                val pending = identity != morphing.seen
                val k = if (pending) 0f else morph.value.coerceIn(0f, 1f)
                val from = if (pending) morphing.lastT else morphing.fromT
                val shownT = if (k >= 1f || from.isNaN()) t else from + (t - from) * k
                morphing.lastT = shownT
                val track = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
                clipPath(track) {
                    if (isAlpha) {
                        checker(cc.checkerA, cc.checkerB, 7.dp.toPx())
                        drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(solid.copy(alpha = 0f), solid)))
                    } else {
                        drawRect(cc.surround)
                        // The new coordinate's track once it is made, faded in over the old one's.
                        val now = rendered?.takeIf { it.space == trackBase.space && it.channel == channel }
                        val out = (if (pending) morphing.lastImage else morphing.outImage)?.takeIf { now == null || k < 1f }
                        out?.let { trackPicture(it) }
                        now?.let { im ->
                            if (out == null) trackPicture(im)
                            else drawContext.canvas.run {
                                saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), androidx.compose.ui.graphics.Paint().apply { alpha = k })
                                trackPicture(im)
                                restore()
                            }
                        }
                        morphing.lastImage = now ?: out
                    }
                }
                for (d in detents) {
                    val x = ((d - min) / (max - min)).toFloat() * size.width
                    drawLine(cc.fence.copy(alpha = 0.35f * k), Offset(x, size.height * 0.15f), Offset(x, size.height * 0.85f), 1.dp.toPx())
                }
                val cx = r + shownT * (size.width - 2 * r)
                val tr = (r + 2.dp.toPx()) * grow
                drawCircle(fill, tr - 2.dp.toPx(), Offset(cx, size.height / 2))
                drawCircle(Color.White, tr - 2.dp.toPx(), Offset(cx, size.height / 2), style = Stroke(3.dp.toPx()))
                drawCircle(Color.Black.copy(alpha = 0.4f), tr - 0.5.dp.toPx(), Offset(cx, size.height / 2), style = Stroke(1.dp.toPx()))
                // While held, the colour being made floats above the thumb, clear of the finger.
                colourBubble(Offset(cx, size.height / 2), fill, ((grow - 1f) / 0.15f).coerceIn(0f, 1f), cc.checkerA)
            }
        }
        ValueField(value, spokenLabel, editLabel, Modifier.widthIn(min = 64.dp).padding(start = 8.dp), identity) { typed ->
            val n = typed.filter { it.isDigit() || it == '.' || it == '-' || it == ',' }.replace(',', '.').toDoubleOrNull() ?: return@ValueField
            val unit = if (isAlpha) 100.0 else scale
            commit(latest.with(channel, (n / unit).coerceIn(min, max)))
        }
    }
}

/**
 * The number at the end of a slider; a tap turns it into a field to type a value into. When the
 * slider becomes another coordinate ([coordinate] changes), the old number fades into the new
 * one, as the letter at the start does; a drag only changes the number.
 */
@Composable
private fun ValueField(value: String, label: String, editLabel: String, modifier: Modifier, coordinate: Any, onDone: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val motion = LocalMotion.current
    val style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurface)
    // Each coordinate's last number, so the one fading out keeps showing its own.
    val last = remember { HashMap<Any, String>() }
    last[coordinate] = value
    if (!editing) {
        androidx.compose.animation.AnimatedContent(
            coordinate,
            modifier
                .minimumInteractiveComponentSize()
                .clickable(role = Role.Button, onClickLabel = editLabel) { editing = true }
                .semantics { contentDescription = label; stateDescription = value },
            transitionSpec = {
                androidx.compose.animation.ContentTransform(
                    androidx.compose.animation.fadeIn(motion.tween(220)),
                    androidx.compose.animation.fadeOut(motion.tween(160)),
                    sizeTransform = androidx.compose.animation.SizeTransform(clip = false),
                )
            },
            contentAlignment = Alignment.CenterEnd,
            label = "number",
        ) { shownFor ->
            Text(last[shownFor] ?: value, style = style, maxLines = 1, overflow = TextOverflow.Visible)
        }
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
            .semantics { contentDescription = label }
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

/**
 * Diagonal lines over the stretches of a track the screen cannot show, light over dark so they
 * read on any colour, and a dashed tick where a wide screen's track leaves sRGB. The lines keep
 * one pitch along the whole track, so two stretches never look out of step.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.hatch(t: TrackImage) {
    val h = size.height
    val pitch = 5.dp.toPx()
    val shade = Color.Black.copy(alpha = 0.35f)
    val light = Color.White.copy(alpha = 0.75f)
    for ((a, b) in t.outside) {
        val x0 = a * size.width; val x1 = b * size.width
        clipRect(x0, 0f, x1, h) {
            drawRect(Color.Black.copy(alpha = 0.12f))
            var x = kotlin.math.floor((x0 - h) / pitch) * pitch
            while (x < x1) {
                drawLine(shade, Offset(x + 1.dp.toPx(), h), Offset(x + h + 1.dp.toPx(), 0f), 1.5.dp.toPx())
                drawLine(light, Offset(x, h), Offset(x + h, 0f), 1.dp.toPx())
                x += pitch
            }
        }
    }
    val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))
    for (e in t.srgbEdges) {
        val x = e * size.width
        drawLine(shade, Offset(x + 1.dp.toPx(), h * 0.12f), Offset(x + 1.dp.toPx(), h * 0.88f), 1.5.dp.toPx(), pathEffect = dash)
        drawLine(light, Offset(x, h * 0.12f), Offset(x, h * 0.88f), 1.5.dp.toPx(), pathEffect = dash)
    }
}
