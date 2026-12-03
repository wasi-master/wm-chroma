// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/GradientStage.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.toDegrees
import com.wasimaster.wmchroma.engine.platform.toRadians
import com.wasimaster.wmchroma.compat.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import com.wasimaster.wmchroma.compat.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import com.wasimaster.wmchroma.res.pluralStringResource
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.mix.CssGradient
import com.wasimaster.wmchroma.engine.mix.GradientKind
import com.wasimaster.wmchroma.engine.mix.GradientStop
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.checker
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// What the gradient editor keeps in view: the picture, the stops along their bar, the chosen
// stop, and the gradient tried on a card, a button and text.

/** The stops' indices in the order they sit along the line; ties keep the order they were added in, as the engine does. */
internal fun stopOrder(stops: List<GradientStop>): List<Int> = stops.indices.sortedBy { stops[it].at }

internal fun gradientKindName(kind: GradientKind): Int = when (kind) {
    GradientKind.LINEAR -> R.string.gradient_linear
    GradientKind.RADIAL -> R.string.gradient_radial
    GradientKind.CONIC -> R.string.gradient_conic
}

/** For what runs along the gradient's line: left to right in every language, as its colours do. */
@Composable
internal fun LeftToRight(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)
}

// ---- the picture ----

/** The longest side a picture on the stage is drawn at, in pixels, before it is scaled up to fit. */
private const val STAGE_DETAIL = 360

/** The same for a picture the size of a tile. */
internal const val TILE_DETAIL = 192

/**
 * [g] as a browser draws it in a box of this [size], off the main thread. One drawing finishes
 * before the next starts, so the picture keeps up with a drag instead of waiting for it to stop.
 */
@Composable
private fun rememberPicture(g: CssGradient, size: IntSize, detail: Int): ImageBitmap? {
    val now by rememberUpdatedState(g)
    val picture by produceState<ImageBitmap?>(null, size, detail) {
        if (size.width <= 0 || size.height <= 0) return@produceState
        val scale = minOf(1f, detail.toFloat() / maxOf(size.width, size.height))
        val w = (size.width * scale).roundToInt().coerceAtLeast(1)
        val h = (size.height * scale).roundToInt().coerceAtLeast(1)
        snapshotFlow { now }.collect {
            value = withContext(Dispatchers.Default) { Bitmap.createBitmap(it.render(w, h), w, h, Bitmap.Config.ARGB_8888).asImageBitmap() }
        }
    }
    return picture
}

/** A box filled with [g] as a browser would fill one this size. */
@Composable
private fun Filled(g: CssGradient, modifier: Modifier, detail: Int = STAGE_DETAIL, content: @Composable BoxScope.() -> Unit = {}) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    val picture = rememberPicture(g, box, detail)
    Box(
        modifier.onSizeChanged { box = it }.drawBehind {
            if (picture != null) drawImage(picture, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        },
        contentAlignment = Alignment.Center, content = content,
    )
}

/** [g] to look at, on a neutral grey. Where it can be seen through there is a checkerboard, or with [scene] a landscape. */
@Composable
internal fun GradientPicture(g: CssGradient, modifier: Modifier, scene: Boolean = false, detail: Int = STAGE_DETAIL) {
    val cc = LocalChromaColors.current
    val seeThrough = remember(g.stops) { g.stops.any { it.colour.alpha < 0.999 } }
    Box(modifier.background(cc.surround).drawBehind { if (seeThrough && !scene) checker(cc.checkerA, cc.checkerB, 8.dp.toPx()) }) {
        if (scene) Scenery(Modifier.fillMaxSize())
        Filled(g, Modifier.fillMaxSize(), detail)
    }
}

/**
 * The gradient as a browser draws it, with a handle for what the shape lets you move: an arrow
 * to point a linear gradient, a ring for the centre of a radial or conic one. With [scene] there
 * is a landscape behind it and light text on top, as there would be with a scrim.
 */
@Composable
internal fun GradientPreview(g: CssGradient, scene: Boolean, modifier: Modifier, onCentre: (Double, Double) -> Unit, onAngle: (Double) -> Unit) {
    val haptics = rememberHaptics()
    // Without a finger: actions turn the arrow or move the centre, and so do the arrow keys.
    val kindWord = stringResource(gradientKindName(g.kind))
    val name = pluralStringResource(R.plurals.gradient_preview_desc, g.stops.size, kindWord, g.stops.size)
    val linear = g.kind == GradientKind.LINEAR
    val state = if (linear) stringResource(R.string.gradient_angle, g.angle.roundToInt()) else stringResource(R.string.gradient_centre_at, (g.cx * 100).roundToInt(), (g.cy * 100).roundToInt())
    val turnBack = stringResource(R.string.gradient_turn_back); val turnOn = stringResource(R.string.gradient_turn_on)
    val toLeft = stringResource(R.string.gradient_centre_left); val toRight = stringResource(R.string.gradient_centre_right)
    val toUp = stringResource(R.string.gradient_centre_up); val toDown = stringResource(R.string.gradient_centre_down)
    val now by rememberUpdatedState(g)
    fun turn(by: Double) { onAngle(((now.angle + by) % 360 + 360) % 360); haptics.tick() }
    fun nudge(dx: Double, dy: Double) { onCentre((now.cx + dx).coerceIn(0.0, 1.0), (now.cy + dy).coerceIn(0.0, 1.0)); haptics.tick() }
    BoxWithConstraints(
        modifier.clip(SquircleShape(24.dp))
            .semantics {
                contentDescription = name
                stateDescription = state
                customActions = if (linear) listOf(
                    CustomAccessibilityAction(turnBack) { turn(-15.0); true },
                    CustomAccessibilityAction(turnOn) { turn(15.0); true },
                ) else listOf(
                    CustomAccessibilityAction(toLeft) { nudge(-0.05, 0.0); true },
                    CustomAccessibilityAction(toRight) { nudge(0.05, 0.0); true },
                    CustomAccessibilityAction(toUp) { nudge(0.0, -0.05); true },
                    CustomAccessibilityAction(toDown) { nudge(0.0, 0.05); true },
                )
            }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val step = if (e.isShiftPressed) 0.01 else 0.05
                when (e.key) {
                    Key.DirectionLeft -> if (now.kind == GradientKind.LINEAR) turn(if (e.isShiftPressed) -1.0 else -15.0) else nudge(-step, 0.0)
                    Key.DirectionRight -> if (now.kind == GradientKind.LINEAR) turn(if (e.isShiftPressed) 1.0 else 15.0) else nudge(step, 0.0)
                    Key.DirectionUp -> if (now.kind == GradientKind.LINEAR) return@onKeyEvent false else nudge(0.0, -step)
                    Key.DirectionDown -> if (now.kind == GradientKind.LINEAR) return@onKeyEvent false else nudge(0.0, step)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable(),
    ) {
        GradientPicture(g, Modifier.fillMaxSize(), scene)
        if (scene) SceneWords(g)
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }; val h = with(density) { maxHeight.toPx() }
        val latest by rememberUpdatedState(g)
        if (g.kind == GradientKind.LINEAR) {
            // The angle from the middle to the finger, CSS's way: 0 up, 90 right. It holds on the
            // eight compass points for a few degrees either side.
            fun point(p: Offset) {
                val dx = p.x - w / 2; val dy = p.y - h / 2
                if (hypot(dx, dy) < 12.dp.value * density.density) return
                val deg = (toDegrees(atan2(dx.toDouble(), -dy.toDouble())) + 360) % 360
                val near = (deg / 45).roundToInt() * 45.0
                val v = (if (abs(deg - near) < 4) near else deg.roundToInt().toDouble()) % 360
                if (v != latest.angle) { if (v % 45 == 0.0) haptics.detent(); onAngle(v) }
            }
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(w, h) { detectTapGestures { point(it) } }
                    .pointerInput(w, h) { detectDragGestures(onDragStart = { point(it) }) { change, _ -> change.consume(); point(change.position) } }
                    .drawBehind {
                        val a = toRadians(g.angle)
                        val c = Offset(w / 2, h / 2)
                        val len = minOf(w, h) * 0.3f
                        val dir = Offset(sin(a).toFloat(), -cos(a).toFloat())
                        val tip = c + dir * len
                        val back = Offset(-dir.x, -dir.y)
                        fun wing(t: Double) = Offset((back.x * cos(t) - back.y * sin(t)).toFloat(), (back.x * sin(t) + back.y * cos(t)).toFloat()) * 12.dp.toPx()
                        for ((col, width) in listOf(Color.Black.copy(alpha = 0.35f) to 5.dp.toPx(), Color.White to 3.dp.toPx())) {
                            drawLine(col, c, tip, width, StrokeCap.Round)
                            drawLine(col, tip, tip + wing(0.5), width, StrokeCap.Round)
                            drawLine(col, tip, tip + wing(-0.5), width, StrokeCap.Round)
                        }
                        drawCircle(Color.Black.copy(alpha = 0.35f), 6.dp.toPx(), c)
                        drawCircle(Color.White, 4.dp.toPx(), c)
                    },
            )
        } else {
            val r = with(density) { 14.dp.toPx() }
            Box(
                Modifier.fillMaxSize().pointerInput(w, h) {
                    detectDragGestures { change, d ->
                        change.consume()
                        onCentre(((latest.cx * w + d.x) / w).coerceIn(0.0, 1.0), ((latest.cy * h + d.y) / h).coerceIn(0.0, 1.0))
                    }
                }.drawBehind {
                    val p = Offset((g.cx * w).toFloat(), (g.cy * h).toFloat())
                    drawCircle(Color.Black.copy(alpha = 0.4f), r + 2.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                    drawCircle(Color.White, r, p, style = Stroke(3.dp.toPx()))
                },
            )
        }
    }
}

// ---- the stops ----

/**
 * The stops along a bar, and under it a diamond between each pair for the point where the two
 * colours are mixed half and half. Drag a stop to move it, tap the bar to add one, drag a
 * diamond to move the midpoint, double-tap it to put it back in the middle. An eased gap has no
 * midpoint: its curve is drawn there instead, and is set under Easing between stops.
 */
@Composable
internal fun StopBar(
    g: CssGradient,
    selected: Int,
    onSelect: (Int) -> Unit,
    onMove: (Int, Double) -> Unit,
    onAdd: (Double) -> Unit,
    onHint: (Int, Double?) -> Unit,
    onDuplicate: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) = LeftToRight {
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val cc = LocalChromaColors.current
    val prefs = LocalHost.current.prefs
    val selectLabel = stringResource(R.string.gradient_stop_select)
    val resetLabel = stringResource(R.string.gradient_midpoint_reset)
    val duplicateLabel = stringResource(R.string.gradient_duplicate_stop)
    val removeLabel = stringResource(R.string.gradient_remove_stop)
    val leftLabel = stringResource(R.string.move_left)
    val rightLabel = stringResource(R.string.move_right)
    val bar = remember(g) { g.copy(repeating = false).samples(48).map { it.toCompose() } }
    val order = remember(g.stops) { stopOrder(g.stops) }
    val latestStops by rememberUpdatedState(g.stops)
    val latestOrder by rememberUpdatedState(order)
    val ring = MaterialTheme.colorScheme.primary
    val tick = MaterialTheme.colorScheme.outline
    fun px(d: Dp) = with(density) { d.toPx() }
    // Stops on the bar's line (centre 24dp), midpoints in a lane of their own under it (centre
    // 62dp). Each is 48dp to touch; where the two meet, the stop is on top.
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 8.dp).height(88.dp)) {
        val w = with(density) { maxWidth.toPx() }
        Box(
            Modifier.fillMaxWidth().height(48.dp).pointerInput(w) { detectTapGestures { p -> onAdd((p.x / w).toDouble().coerceIn(0.0, 1.0)) } },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().height(28.dp).clip(SquircleShape(14.dp)).drawBehind {
                    if (bar.any { it.alpha < 1f }) checker(cc.checkerA, cc.checkerB, 7.dp.toPx())
                    drawRect(Brush.horizontalGradient(bar))
                },
            )
        }
        for (k in 0 until order.lastIndex) {
            val i = order[k]
            key(i) {
                val a = g.stops[i]; val b = g.stops[order[k + 1]]
                val ease = a.ease
                // Too close together for a handle of its own: the blend is too short to shape.
                if ((b.at - a.at) * w >= px(28.dp) && ease != null) {
                    CurveGlyph(ease.curve, Modifier.offset { IntOffset(((a.at + b.at) / 2 * w - px(10.dp)).roundToInt(), px(52.dp).roundToInt()) }.size(20.dp))
                } else if ((b.at - a.at) * w >= px(28.dp)) {
                    val h = a.hint ?: 0.5
                    val at = a.at + h * (b.at - a.at)
                    val x = (at * w).toFloat()
                    val mid = remember(g, at) { g.copy(repeating = false).colourAt(at) }.shown()
                    val label = stringResource(R.string.gradient_midpoint_desc, k + 1, k + 2, (h * 100).roundToInt())
                    Box(Modifier.offset { IntOffset((x - px(1.dp)).roundToInt(), px(38.dp).roundToInt()) }.size(2.dp, 10.dp).background(tick))
                    Box(
                        Modifier.offset { IntOffset((x - px(24.dp)).roundToInt(), px(38.dp).roundToInt()) }.size(48.dp)
                            .pointerInput(i, w) {
                                var raw = 0.5
                                detectDragGestures(
                                    onDragStart = { raw = latestStops.getOrNull(i)?.hint ?: 0.5; onSelect(i); haptics.lift() },
                                    onDragEnd = { haptics.click() },
                                ) { change, d ->
                                    change.consume()
                                    val s = latestStops; val o = latestOrder
                                    val kk = o.indexOf(i)
                                    if (kk < 0 || kk >= o.lastIndex) return@detectDragGestures
                                    val span = (s[o[kk + 1]].at - s[i].at) * w
                                    if (span < 1) return@detectDragGestures
                                    raw = (raw + d.x / span).coerceIn(0.05, 0.95)
                                    // The middle holds for a little, so it is easy to put back.
                                    val v = if (abs(raw - 0.5) < 0.03) null else (raw * 100).roundToInt() / 100.0
                                    val was = s[i].hint
                                    if (v != was) { if (v == null) haptics.detent(); onHint(i, v) }
                                }
                            }
                            .pointerInput(i) { detectTapGestures(onDoubleTap = { onHint(i, null); haptics.confirm() }, onTap = { onSelect(i) }) }
                            .semantics {
                                contentDescription = label
                                onClick(selectLabel) { onSelect(i); true }
                                progressBarRangeInfo = ProgressBarRangeInfo(h.toFloat(), 0.05f..0.95f)
                                setProgress { t ->
                                    val v = ((t * 20).roundToInt() / 20.0).coerceIn(0.05, 0.95)
                                    onHint(i, v.takeIf { abs(it - 0.5) > 1e-6 }); true
                                }
                                customActions = listOf(CustomAccessibilityAction(resetLabel) { onHint(i, null); haptics.confirm(); true })
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(if (i == selected) 16.dp else 13.dp).graphicsLayer { rotationZ = 45f }
                                .shadow(2.dp, SquircleShape(3.dp)).background(if (i == selected) ring else Color.White).padding(2.dp)
                                .clip(SquircleShape(2.dp)).background(mid),
                        )
                    }
                }
            }
        }
        g.stops.forEachIndexed { i, s ->
            key(i) {
                val x = (s.at * w).toFloat()
                val on = i == selected
                val desc = stringResource(R.string.gradient_stop_desc, order.indexOf(i) + 1, order.size, spoken(prefs, s.colour, nameOf(s.colour)))
                val where = stringResource(R.string.gradient_position, (s.at * 100).roundToInt())
                // A screen reader moves the stop by its slider steps or a point at a time; so do the arrow keys.
                fun step(by: Double) { val now = latestStops.getOrNull(i) ?: return; onMove(i, ((now.at + by) * 100).roundToInt().coerceIn(0, 100) / 100.0); haptics.tick() }
                Box(
                    // The chosen stop is on top, so of two in the same place it is the one that moves.
                    Modifier.zIndex(if (on) 1f else 0f).offset { IntOffset((x - px(24.dp)).roundToInt(), 0) }.size(48.dp)
                        .pointerInput(i, w) {
                            detectDragGestures(onDragStart = { onSelect(i); haptics.lift() }, onDragEnd = { haptics.click() }) { change, d ->
                                change.consume()
                                val now = latestStops.getOrNull(i) ?: return@detectDragGestures
                                onMove(i, (now.at + d.x / w).coerceIn(0.0, 1.0))
                            }
                        }
                        .pointerInput(i) { detectTapGestures { onSelect(i) } }
                        .semantics {
                            contentDescription = desc
                            stateDescription = where
                            this.selected = on
                            onClick(selectLabel) { onSelect(i); true }
                            progressBarRangeInfo = ProgressBarRangeInfo(s.at.toFloat(), 0f..1f)
                            setProgress { t -> onMove(i, ((t * 100).roundToInt() / 100.0).coerceIn(0.0, 1.0)); true }
                            customActions = listOfNotNull(
                                CustomAccessibilityAction(leftLabel) { step(-0.01); true },
                                CustomAccessibilityAction(rightLabel) { step(0.01); true },
                                CustomAccessibilityAction(duplicateLabel) { onDuplicate(i); true },
                                if (g.stops.size > 2) CustomAccessibilityAction(removeLabel) { onRemove(i); true } else null,
                            )
                        }
                        .onKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                            when (e.key) {
                                Key.DirectionLeft -> step(if (e.isShiftPressed) -0.1 else -0.01)
                                Key.DirectionRight -> step(if (e.isShiftPressed) 0.1 else 0.01)
                                Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> onSelect(i)
                                else -> return@onKeyEvent false
                            }
                            true
                        }
                        .focusable(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(40.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                            .background(if (on) ring else Color.White).padding(if (on) 3.dp else 4.dp)
                            .then(if (on) Modifier.clip(CircleShape).background(Color.White).padding(2.dp) else Modifier)
                            .clip(CircleShape).background(s.colour.shown()),
                    )
                }
            }
        }
    }
}

/**
 * The chosen stop: its colour (tap to change it), then its place, which opens the rest of its
 * settings, and buttons to add a stop and remove this one.
 */
@Composable
internal fun StopRow(g: CssGradient, selected: Int, canAdd: Boolean, modifier: Modifier, onColour: () -> Unit, onOpen: () -> Unit, onAdd: () -> Unit, onRemove: () -> Unit) {
    val s = g.stops.getOrNull(selected) ?: return
    val rank = stopOrder(g.stops).indexOf(selected)
    val prefs = LocalHost.current.prefs
    val said = stringResource(R.string.gradient_stop_desc, rank + 1, g.stops.size, spoken(prefs, s.colour, nameOf(s.colour)))
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(SquircleShape(14.dp))
                .clickable(onClickLabel = stringResource(R.string.lab_set_change), role = Role.Button, onClick = onColour)
                .semantics { contentDescription = said },
        ) { Swatch(s.colour, Modifier.fillMaxSize(), SquircleShape(14.dp)) }
        Row(
            Modifier.weight(1f).padding(start = 4.dp).clip(SquircleShape(14.dp))
                .clickable(onClickLabel = stringResource(R.string.bl_stop_open), role = Role.Button, onClick = onOpen)
                .heightIn(min = 56.dp).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f, fill = false)) {
                Text(stringResource(R.string.bl_stop_of, rank + 1, g.stops.size), style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(R.string.bl_stop_set, Formats.Hex.write(s.colour), (s.at * 100).roundToInt()),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.primary,
                )
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onAdd, enabled = canAdd) { Icon(Icons.Outlined.Add, stringResource(R.string.gradient_add_stop)) }
        IconButton(onClick = onRemove, enabled = g.stops.size > 2) { Icon(Icons.Outlined.Delete, stringResource(R.string.gradient_remove_stop)) }
    }
}

// ---- tried on ----

/**
 * The gradient where it would be used: a card's header, a heading, a button, a round icon and a
 * thin bar, each filled as a browser would fill it at that size. It scrolls on its own where the
 * stage is too short for all of it.
 */
@Composable
internal fun GradientSamples(g: CssGradient, modifier: Modifier) {
    val cols = remember(g) { g.copy(repeating = false).samples(24).map { it.toCompose() } }
    val ink = contentOn(remember(g) { g.colourAt(0.5) }.shown())
    val card: @Composable (Modifier) -> Unit = { sizing ->
        Card(sizing) {
            Filled(g, Modifier.fillMaxWidth().height(64.dp))
            Column(Modifier.padding(12.dp)) {
                Text(stringResource(R.string.theme_sample_card), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.theme_sample_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val rest: @Composable (Modifier) -> Unit = { sizing ->
        Column(sizing, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.gradient_sample_text),
                style = MaterialTheme.typography.headlineSmall.merge(TextStyle(brush = Brush.horizontalGradient(cols), fontWeight = FontWeight.Black)),
            )
            Filled(g, Modifier.heightIn(min = 48.dp).clip(CircleShape)) {
                Text(
                    stringResource(R.string.gradient_sample_button), Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    color = ink, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Filled(g, Modifier.size(48.dp).clip(CircleShape))
                Filled(g, Modifier.width(96.dp).height(8.dp).clip(CircleShape))
            }
        }
    }
    // Large text needs the whole width for each.
    val stacked = LocalDensity.current.fontScale >= 1.3f
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (stacked) {
            rest(Modifier.widthIn(max = 560.dp).fillMaxWidth())
            card(Modifier.widthIn(max = 560.dp).fillMaxWidth())
        } else Row(Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            card(Modifier.weight(1f))
            rest(Modifier.weight(1f))
        }
    }
}
