// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/BlendTools.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.mix.Bezier
import com.wasimaster.wmchroma.engine.mix.CssGradient
import com.wasimaster.wmchroma.engine.mix.Ease
import com.wasimaster.wmchroma.engine.mix.EaseKind
import com.wasimaster.wmchroma.engine.mix.GradientStop
import com.wasimaster.wmchroma.engine.mix.HuePath
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalVision
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.checker
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// What the gradient editor and the Generator's path share, and the parts of the gradient editor
// that stand on their own: easing, the scene behind a scrim, and the spaces side by side.

internal fun easeName(kind: EaseKind): Int = when (kind) {
    EaseKind.IN -> R.string.bl_ease_in
    EaseKind.OUT -> R.string.bl_ease_out
    EaseKind.IN_OUT -> R.string.bl_ease_in_out
    EaseKind.CUSTOM -> R.string.bl_ease_custom
}

/** [curve] as a line across a box [w] by [h], up from its bottom left; straight when there is none. */
private fun pathOf(curve: Bezier?, w: Float, h: Float, left: Float = 0f, top: Float = 0f) = Path().apply {
    moveTo(left, top + h)
    if (curve == null) lineTo(left + w, top)
    else cubicTo(
        left + curve.x1.toFloat() * w, top + h - curve.y1.toFloat() * h,
        left + curve.x2.toFloat() * w, top + h - curve.y2.toFloat() * h,
        left + w, top,
    )
}

/** A curve the size of an icon. */
@Composable
internal fun CurveGlyph(curve: Bezier?, modifier: Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier.padding(2.dp)) { drawPath(pathOf(curve, size.width, size.height), ink, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)) }
}

/**
 * Easings to choose from, each drawn beside its name and the one in force ticked. Null among
 * [kinds] is no easing, which goes by the name [none].
 */
@Composable
internal fun EaseChips(chosen: EaseKind?, kinds: List<EaseKind?>, none: Int, padding: Dp, onPick: (EaseKind?) -> Unit) {
    val haptics = rememberHaptics()
    ChipRow(Modifier.selectableGroup(), padding = padding) {
        for (kind in kinds) {
            val on = kind == chosen
            FilterChip(
                on, { if (!on) { haptics.tick(); onPick(kind) } }, label = { Text(stringResource(if (kind == null) none else easeName(kind))) },
                leadingIcon = {
                    if (on) Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize))
                    else CurveGlyph(kind?.curve, Modifier.size(FilterChipDefaults.IconSize))
                },
            )
        }
    }
}

/** How one gap blends, with its curve to see, and to bend when it is a custom one. Null is linear, which leaves the gap to its midpoint. */
@Composable
internal fun GapEase(ease: Ease?, onChange: (Ease?) -> Unit) {
    EaseChips(ease?.kind, listOf<EaseKind?>(null) + EaseKind.entries, R.string.bl_ease_linear, padding = 16.dp) { kind ->
        // Custom starts on the curve already there, so nothing changes until it is bent.
        onChange(if (kind == null) null else if (kind == EaseKind.CUSTOM && ease != null) Ease(kind, ease.curve) else Ease(kind))
    }
    if (ease != null) {
        val custom = ease.kind == EaseKind.CUSTOM
        val bend: (Bezier) -> Unit = { onChange(Ease(EaseKind.CUSTOM, it)) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CurveBox(ease.curve, Modifier.widthIn(max = if (custom) 264.dp else 144.dp).fillMaxWidth(), if (custom) bend else null)
            if (custom) CurveNumbers(ease.curve, bend)
        }
        if (custom) ToolNote(stringResource(R.string.bl_curve_reading))
    }
}

/**
 * A curve in its square, with the straight blend behind it to judge it against. With [onChange]
 * its two handles can be dragged, or moved by a screen reader's actions or the arrow keys.
 */
@Composable
private fun CurveBox(curve: Bezier, modifier: Modifier, onChange: ((Bezier) -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val said = stringResource(R.string.bl_curve_desc, curve.text)
    // A gradient runs left to right in every language, and so does its curve.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.aspectRatio(1f)) {
            // Room round the square for a handle in its corner to be whole and easy to touch.
            val inset = with(LocalDensity.current) { (if (onChange != null) 24.dp else 4.dp).toPx() }
            val span = with(LocalDensity.current) { maxWidth.toPx() } - 2 * inset
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = said }) {
                fun at(x: Double, y: Double) = Offset(inset + (x * span).toFloat(), inset + ((1 - y) * span).toFloat())
                drawRect(scheme.outlineVariant, at(0.0, 1.0), Size(span, span), style = Stroke(1.dp.toPx()))
                drawLine(scheme.outlineVariant, at(0.0, 0.0), at(1.0, 1.0), 1.dp.toPx())
                if (onChange != null) {
                    drawLine(scheme.outline, at(0.0, 0.0), at(curve.x1, curve.y1), 2.dp.toPx())
                    drawLine(scheme.outline, at(1.0, 1.0), at(curve.x2, curve.y2), 2.dp.toPx())
                }
                drawPath(pathOf(curve, span, span, inset, inset), scheme.primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            if (onChange != null) {
                key(1) { CurveHandle(curve, true, inset, span, onChange) }
                key(2) { CurveHandle(curve, false, inset, span, onChange) }
            }
        }
    }
}

/** One handle of a curve: round for the first and square for the second, so they can be told apart. */
@Composable
private fun CurveHandle(curve: Bezier, first: Boolean, inset: Float, span: Float, onChange: (Bezier) -> Unit) {
    val haptics = rememberHaptics()
    val half = with(LocalDensity.current) { 24.dp.toPx() }
    val now by rememberUpdatedState(curve)
    val change by rememberUpdatedState(onChange)
    val x = if (first) curve.x1 else curve.x2
    val y = if (first) curve.y1 else curve.y2
    fun move(toX: Double, toY: Double) {
        fun hundredth(v: Double) = (v.coerceIn(0.0, 1.0) * 100).roundToInt() / 100.0
        val next = if (first) now.copy(x1 = hundredth(toX), y1 = hundredth(toY)) else now.copy(x2 = hundredth(toX), y2 = hundredth(toY))
        if (next != now) change(next)
    }
    fun nudge(dx: Double, dy: Double) {
        val c = now
        move((if (first) c.x1 else c.x2) + dx, (if (first) c.y1 else c.y2) + dy)
        haptics.tick()
    }
    val name = stringResource(if (first) R.string.bl_curve_handle_1 else R.string.bl_curve_handle_2)
    val where = stringResource(R.string.bl_curve_handle_at, (x * 100).roundToInt(), (y * 100).roundToInt())
    val left = stringResource(R.string.move_left); val right = stringResource(R.string.move_right)
    val up = stringResource(R.string.mesh_move_up); val down = stringResource(R.string.mesh_move_down)
    val shape: Shape = if (first) CircleShape else SquircleShape(5.dp)
    Box(
        Modifier.offset { IntOffset((inset + x * span - half).roundToInt(), (inset + (1 - y) * span - half).roundToInt()) }.size(48.dp)
            .pointerInput(first, span) {
                var dragX = 0.0
                var dragY = 0.0
                detectDragGestures(
                    onDragStart = { dragX = if (first) now.x1 else now.x2; dragY = if (first) now.y1 else now.y2; haptics.lift() },
                    onDragEnd = { haptics.click() },
                ) { event, d ->
                    event.consume()
                    dragX = (dragX + d.x / span).coerceIn(0.0, 1.0)
                    dragY = (dragY - d.y / span).coerceIn(0.0, 1.0)
                    move(dragX, dragY)
                }
            }
            .semantics {
                contentDescription = name
                stateDescription = where
                customActions = listOf(
                    CustomAccessibilityAction(left) { nudge(-0.05, 0.0); true },
                    CustomAccessibilityAction(right) { nudge(0.05, 0.0); true },
                    CustomAccessibilityAction(up) { nudge(0.0, 0.05); true },
                    CustomAccessibilityAction(down) { nudge(0.0, -0.05); true },
                )
            }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val step = if (e.isShiftPressed) 0.01 else 0.05
                when (e.key) {
                    Key.DirectionLeft -> nudge(-step, 0.0)
                    Key.DirectionRight -> nudge(step, 0.0)
                    Key.DirectionUp -> nudge(0.0, step)
                    Key.DirectionDown -> nudge(0.0, -step)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(22.dp).shadow(2.dp, shape).background(MaterialTheme.colorScheme.surface, shape).border(3.dp, MaterialTheme.colorScheme.primary, shape))
    }
}

/** A curve's four numbers in one field, so a cubic-bezier( ) from elsewhere can be pasted in whole. */
@Composable
private fun CurveNumbers(curve: Bezier, onChange: (Bezier) -> Unit) {
    var text by remember { mutableStateOf(curve.text) }
    // The field follows the handles, and leaves alone numbers being typed that already say this curve.
    LaunchedEffect(curve) { if (Bezier.parse(text) != curve) text = curve.text }
    val bad = Bezier.parse(text) == null
    val help = stringResource(if (bad) R.string.bl_curve_bad else R.string.bl_curve_help)
    OutlinedTextField(
        text, { t -> text = t.take(60); Bezier.parse(text)?.let(onChange) },
        Modifier.fillMaxWidth().semantics { if (bad) error(help) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
        label = { Text(stringResource(R.string.bl_curve_numbers)) },
        supportingText = { Text(help) },
        isError = bad,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
    )
}

// ---- the scene ----

/** A bright, flat landscape to go behind a see-through gradient: light text does not read on it without one. */
@Composable
internal fun Scenery(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(Color(0xFFD5E6EC))
        drawCircle(Color(0xFFFFF3CF), h * 0.1f, Offset(w * 0.72f, h * 0.24f))
        fun hills(colour: Color, from: Float, a: Float, b: Float, to: Float) = drawPath(
            Path().apply {
                moveTo(0f, h * from)
                cubicTo(w * 0.3f, h * a, w * 0.6f, h * b, w, h * to)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            },
            colour,
        )
        hills(Color(0xFFA9C3C0), 0.56f, 0.28f, 0.66f, 0.42f)
        hills(Color(0xFF86AD93), 0.5f, 0.74f, 0.4f, 0.62f)
        drawRect(Color(0xFFBBD9E2), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
        hills(Color(0xFFDCCFA2), 0.84f, 0.8f, 0.98f, 0.9f)
    }
}

/** Light text over the [Scenery], at whichever of the top and bottom [g] covers more, and no more of it than fits. */
@Composable
internal fun SceneWords(g: CssGradient) {
    val ink = Color(0xFFFAFBFC)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 1.dp || maxHeight < 1.dp) return@BoxWithConstraints
        val wide = (maxWidth / maxHeight).toDouble()
        val bottom = remember(g, wide) {
            g.colourAt(g.positionAt(wide / 4, 0.85, wide, 1.0)).alpha >= g.colourAt(g.positionAt(wide / 4, 0.15, wide, 1.0)).alpha
        }
        // One line of each is 48sp high, and their margins 32dp.
        val line = 48.dp * LocalDensity.current.fontScale
        val lines = if (maxHeight >= line * 2 + 32.dp) 2 else 1
        val both = maxHeight >= line + 32.dp
        Column(Modifier.align(if (bottom) Alignment.BottomStart else Alignment.TopStart).padding(16.dp)) {
            Text(stringResource(R.string.bl_scene_title), color = ink, style = MaterialTheme.typography.titleLarge, maxLines = lines, overflow = TextOverflow.Ellipsis)
            if (both) Text(stringResource(R.string.bl_scene_body), color = ink, style = MaterialTheme.typography.bodyMedium, maxLines = lines, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---- spaces side by side ----

/** The step count that stands for a smooth blend: the notch before the first real one. */
internal const val SMOOTH_STRIP = 2
private const val MOST_STEPS = 12

/** How many colours a smooth strip is drawn from. */
private const val SMOOTH_SAMPLES = 64

private val EXAMPLE = listOf(GradientStop(Colour.srgb(0.0, 0.0, 1.0), 0.0), GradientStop(Colour.White, 1.0))

/** A gradient's colours in one space, left to right, and the colour at its middle. */
private class SpaceStrip(val colours: List<Color>, val middle: Colour)

@Composable
internal fun spaceName(space: Space): String = if (space == Space.SRGB) stringResource(R.string.gradient_srgb_default) else space.label

/** Which way round the hues a blend goes, in a space that has them. */
internal fun huePathName(path: HuePath): Int = when (path) {
    HuePath.SHORTER -> R.string.hue_shorter
    HuePath.LONGER -> R.string.hue_longer
    HuePath.INCREASING -> R.string.hue_increasing
    HuePath.DECREASING -> R.string.hue_decreasing
}

/**
 * The spaces to mix [g] in, each a strip of its stops mixed that way, smooth or in [count]
 * steps. The one in force is ticked, with its hue paths under it when it has them; choosing a
 * strip changes it. Blue to white, the pair that tells the spaces apart best, can stand in for
 * the stops as an [example], here alone.
 */
@Composable
internal fun SpaceCompare(
    g: CssGradient,
    spaces: List<Space>,
    count: Int,
    example: Boolean,
    onCount: (Int) -> Unit,
    onExample: (Boolean) -> Unit,
    onPath: (HuePath) -> Unit,
    onPick: (Space) -> Unit,
) {
    val haptics = rememberHaptics()
    val prefs = LocalHost.current.prefs
    val gamut = LocalGamut.current
    val vision = LocalVision.current
    // Only what the strips are drawn from, so choosing another space does not draw them all again.
    val stops = if (example) EXAMPLE else g.stops
    val path = g.path
    val samples = if (count == SMOOTH_STRIP) SMOOTH_SAMPLES else count
    val strips by produceState<Map<Space, SpaceStrip>>(emptyMap(), stops, path, samples, gamut to vision) {
        // A burst of changes, as while a stop is dragged, draws once.
        delay(16)
        value = withContext(Dispatchers.Default) {
            spaces.associateWith { s ->
                val mixed = CssGradient(stops, space = s, path = path)
                SpaceStrip(mixed.samples(samples).map { it.toCompose(gamut, vision) }, mixed.colourAt(0.5))
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        ChipRow(Modifier.selectableGroup()) {
            for ((isExample, label) in listOf(false to R.string.bl_compare_yours, true to R.string.bl_compare_example)) {
                val on = example == isExample
                FilterChip(
                    on, { if (!on) { haptics.tick(); onExample(isExample) } }, label = { Text(stringResource(label)) },
                    leadingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                )
            }
        }
        // The strips stop being the person's own colours, so that is said where it happens.
        if (example) ToolNote(stringResource(R.string.bl_compare_note_example))
        SliderRow(
            stringResource(R.string.bl_compare_steps), if (count == SMOOTH_STRIP) stringResource(R.string.bl_compare_smooth) else stringResource(R.string.steps_n, count),
            count.toFloat(), SMOOTH_STRIP.toFloat()..MOST_STEPS.toFloat(), Modifier.padding(top = 8.dp), steps = MOST_STEPS - SMOOTH_STRIP - 1,
        ) { v -> val n = v.roundToInt(); if (n != count) { haptics.detent(); onCount(n) } }
        val cc = LocalChromaColors.current
        Column(Modifier.padding(horizontal = 4.dp).selectableGroup()) {
            for (s in spaces) {
                val on = s == g.space
                val strip = strips[s]
                val label = spaceName(s)
                // What a strip shows best, its middle, is said with its name.
                val said = strip?.middle?.let { stringResource(R.string.bl_compare_said, label, spoken(prefs, it, nameOf(it))) } ?: label
                Column(Modifier.fillMaxWidth().clip(SquircleShape(14.dp)).background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)) {
                    Column(
                        Modifier.fillMaxWidth().selectable(on, role = Role.RadioButton) { if (!on) { haptics.tick(); onPick(s) } }
                            .semantics { contentDescription = said }.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                            if (on) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                        }
                        Box(
                            Modifier.padding(top = 4.dp).fillMaxWidth().height(32.dp).clip(SquircleShape(10.dp)).background(cc.surround)
                                .drawBehind {
                                    val colours = strip?.colours.orEmpty()
                                    if (colours.any { it.alpha < 1f }) checker(cc.checkerA, cc.checkerB, 8.dp.toPx())
                                    // Left to right, as the stops are on their bar.
                                    if (colours.size == SMOOTH_SAMPLES) drawRect(Brush.horizontalGradient(colours))
                                    else colours.forEachIndexed { i, c ->
                                        // Edges on whole pixels, so no line shows between two steps.
                                        val from = (size.width * i / colours.size).roundToInt().toFloat()
                                        val to = (size.width * (i + 1) / colours.size).roundToInt().toFloat()
                                        drawRect(c, Offset(from, 0f), Size(to - from, size.height))
                                    }
                                },
                        )
                    }
                    // Only a space with hues has a way round them, so the ways sit under its strip.
                    if (on && s.hueIndex >= 0) ChipRow(Modifier.padding(bottom = 4.dp).selectableGroup(), padding = 12.dp) {
                        for (p in HuePath.entries) {
                            val chosen = p == path
                            FilterChip(
                                chosen, { if (!chosen) { haptics.tick(); onPath(p) } }, label = { Text(stringResource(huePathName(p))) },
                                leadingIcon = if (chosen) ({ Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                            )
                        }
                    }
                }
            }
        }
    }
}
