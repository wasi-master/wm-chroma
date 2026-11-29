// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/GeneratorModes.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.compat.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import com.wasimaster.wmchroma.compat.asImageBitmap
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.make.Anchor
import com.wasimaster.wmchroma.engine.make.ColourPath
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.engine.make.Ramp
import com.wasimaster.wmchroma.engine.make.RampOrder
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.make.Slot
import com.wasimaster.wmchroma.engine.mix.EaseKind
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Remove
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The Generator's rules that are not harmonies, by the ids its setting keeps beside theirs: a
 * ramp, whose id says its order, and a path.
 */
internal object ExtraRule {
    const val PATH = "path"
    private const val RAMP = "ramp-"

    fun of(order: RampOrder): String = RAMP + order.id

    /** The order of the ramp [id] stands for, or null when it is another rule. */
    fun order(id: String?): RampOrder? = if (id != null && id.startsWith(RAMP)) RampOrder.of(id.removePrefix(RAMP)) else null
}

/** The name of any of the Generator's rules; null is none in particular. An id from nowhere is named for the rule it falls back to. */
internal fun ruleLabel(id: String?): Int = when {
    id == null -> R.string.rule_any
    id == ExtraRule.PATH -> R.string.bl_path
    ExtraRule.order(id) != null -> R.string.bl_ramp
    else -> Rule.of(id).let { rule -> RULE_LABELS.first { it.first == rule }.second }
}

/** What a rule that is not a harmony does, in a line; null for the others. */
internal fun extraWords(id: String?): Int? = when {
    id == ExtraRule.PATH -> R.string.bl_path_sum
    ExtraRule.order(id) != null -> R.string.bl_ramp_sum
    else -> null
}

/** A palette each of them could make, starting from the hue of [from]. */
internal fun extraSamples(from: Colour): Map<String?, List<Colour>> {
    val hue = from.oklch.hueOr(30.0)
    val ramps: Map<String?, List<Colour>> = RampOrder.entries.associate { o -> ExtraRule.of(o) to Ramp.next(List(5) { Slot(from) }, o, 0.5, Random(7), hue).map { it.colour } }
    return ramps + (ExtraRule.PATH to ColourPath.around(hue).colours(5))
}

/** One of the Generator's steps: its palette, and the path it was taken from if it came from one. */
internal data class Rolled(val slots: List<Slot>, val path: ColourPath? = null) {

    /** The path to show and shape: its own, or one drawn through its colours when it came another way. */
    val line: ColourPath get() = path ?: ColourPath.through(slots.map { it.colour })

    /** The step after this by [rule], its locked colours kept. A ramp or path starts on [hue] when nothing is locked. */
    fun next(rule: String?, generator: Generator, random: Random, variety: Double = 0.5, hue: Double? = null): Rolled {
        val order = ExtraRule.order(rule)
        return when {
            order != null -> Rolled(Ramp.next(slots, order, variety, random, hue))
            rule == ExtraRule.PATH -> {
                val kept = slots.firstOrNull { it.locked }?.colour?.oklch?.c3?.takeUnless { it.isNaN() }
                val next = line.next(variety, random, kept ?: hue)
                Rolled(next.fill(slots), next)
            }
            else -> Rolled(generator.next(slots, rule?.let { Rule.of(it) }, variety))
        }
    }
}

/**
 * A step as one line of text and back, for keeping the Generator's steps: the palette as
 * [PaletteText] writes it, then a bar and the path if there is one. Steps kept before there were
 * paths have no bar, and read as they always did.
 */
internal object RolledText {
    fun write(step: Rolled): String = PaletteText.write(step.slots) + step.path?.let { "|" + it.text() }.orEmpty()

    /** The step [text] says, or null if its palette cannot be read. A path that cannot be read is left out. */
    fun read(text: String): Rolled? {
        val slots = PaletteText.read(text.substringBefore('|')) ?: return null
        return Rolled(slots, ColourPath.parse(text.substringAfter('|', "")))
    }
}

/** The orders a ramp can be in, the one in force ticked. */
@Composable
internal fun RampOrders(order: RampOrder, onPick: (RampOrder) -> Unit) {
    ChipRow(Modifier.selectableGroup()) {
        for (o in RampOrder.entries) {
            val on = o == order
            val label = when (o) {
                RampOrder.RISING -> R.string.bl_ramp_rising
                RampOrder.FALLING -> R.string.bl_ramp_falling
                RampOrder.DARK_MIDDLE -> R.string.bl_ramp_dark_middle
                RampOrder.LIGHT_MIDDLE -> R.string.bl_ramp_light_middle
            }
            FilterChip(
                on, { if (!on) onPick(o) }, label = { Text(stringResource(label)) },
                leadingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
            )
        }
    }
}

/** The path's controls on a sheet, with the palette held above them as the screen's own is covered. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PathSheet(colours: List<Colour>, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            Text(stringResource(R.string.bl_path_shape), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            ColourStrip(colours, Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { content() }
        }
    }
}

/**
 * Everything that shapes [path]: the disc with its anchors, the chosen anchor's hue and lightness,
 * the chroma and the spacing. [onChange] is told whether more of the same change is coming, as
 * from a drag or a slider; [onDone] says it has ended.
 */
@Composable
internal fun PathPanel(path: ColourPath, slots: List<Slot>, onChange: (path: ColourPath, live: Boolean) -> Unit, onDone: () -> Unit) {
    val haptics = rememberHaptics()
    var picked by rememberSaveable { mutableIntStateOf(0) }
    val at = picked.coerceIn(0, path.anchors.lastIndex)
    val anchor = path.anchors[at]
    fun remove(i: Int) { onChange(path.without(i), false); picked = (if (i < at) at - 1 else at).coerceAtMost(path.anchors.size - 2); haptics.confirm() }
    Column(Modifier.fillMaxWidth()) {
        ToolNote(stringResource(R.string.bl_path_reading))
        PathDisc(
            path, slots, at, onSelect = { if (it != at) haptics.tick(); picked = it }, onChange = onChange, onDone = onDone, onRemove = { remove(it) },
            modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 360.dp).padding(horizontal = 8.dp).fillMaxWidth(),
        )
        ChipRow(Modifier.selectableGroup()) {
            for (i in path.anchors.indices) {
                val on = i == at
                FilterChip(
                    on, { if (!on) haptics.tick(); picked = i }, label = { Text(stringResource(R.string.bl_path_anchor, i + 1)) },
                    leadingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                )
            }
        }
        val hueSaid = stringResource(R.string.bl_path_degrees, anchor.hue.roundToInt() % 360)
        PathSlider(stringResource(R.string.ch_name_hue), hueSaid, anchor.hue.toFloat(), 0f..360f, onDone) { v ->
            // The two ends are the same hue; the far one stops just short, so the thumb stays where it is.
            val hue = v.roundToInt().coerceAtMost(359).toDouble()
            if (hue != anchor.hue) onChange(path.moved(at, anchor.copy(hue = hue)), true)
        }
        val lightSaid = stringResource(R.string.bl_path_percent, (anchor.light * 100).roundToInt())
        PathSlider(stringResource(R.string.ch_name_lightness), lightSaid, anchor.light.toFloat(), 0f..1f, onDone) { v ->
            val light = (v * 100).roundToInt() / 100.0
            if (light != anchor.light) onChange(path.moved(at, anchor.copy(light = light)), true)
        }
        ChipRow(Modifier.padding(top = 4.dp)) {
            AssistChip(
                { val (next, i) = path.oneMore(); onChange(next, false); picked = i; haptics.click() }, { Text(stringResource(R.string.bl_path_add)) }, enabled = path.anchors.size < ColourPath.MAX,
                leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(AssistChipDefaults.IconSize)) },
            )
            AssistChip(
                { remove(at) }, { Text(stringResource(R.string.bl_path_remove)) }, enabled = path.anchors.size > ColourPath.MIN,
                leadingIcon = { Icon(Icons.Outlined.Remove, null, Modifier.size(AssistChipDefaults.IconSize)) },
            )
        }
        PathSlider(stringResource(R.string.ch_name_chroma), num(path.chroma, 2), path.chroma.toFloat(), 0f..ColourPath.MAX_CHROMA.toFloat(), onDone) { v ->
            val chroma = ((v * 100).roundToInt() / 100.0).coerceIn(0.0, ColourPath.MAX_CHROMA)
            if (chroma != path.chroma) onChange(path.copy(chroma = chroma), true)
        }
        ToolNote(stringResource(R.string.bl_path_chroma_note))
        Text(stringResource(R.string.bl_path_spacing), Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), style = MaterialTheme.typography.labelLarge)
        EaseChips(path.ease, listOf(null, EaseKind.IN, EaseKind.OUT, EaseKind.IN_OUT), R.string.bl_path_even, padding = 16.dp) { onChange(path.copy(ease = it), false) }
    }
}

/** A slider under its [name] and value, both of which it says itself. */
@Composable
private fun PathSlider(name: String, said: String, value: Float, range: ClosedFloatingPointRange<Float>, onDone: () -> Unit, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp).clearAndSetSemantics {}) {
        Text(name, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.weight(1f))
        Text(said, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
    }
    Slider(
        value.coerceIn(range.start, range.endInclusive), onChange,
        Modifier.padding(horizontal = 16.dp).semantics { contentDescription = name; stateDescription = said },
        valueRange = range, onValueChangeFinished = onDone,
    )
}

/**
 * The disc a path is drawn on: hue round it and lightness out from the centre, as the app's other
 * wheels turn, at the path's chroma. The anchors are numbered and can be dragged; a screen reader
 * or the arrow keys move them too. A dot marks where each colour that is not locked comes from.
 */
@Composable
private fun PathDisc(
    path: ColourPath,
    slots: List<Slot>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onChange: (path: ColourPath, live: Boolean) -> Unit,
    onDone: () -> Unit,
    onRemove: (Int) -> Unit,
    modifier: Modifier,
) {
    val picture by produceState<ImageBitmap?>(null, path.chroma) {
        // A burst of slider steps draws once.
        delay(24)
        value = withContext(Dispatchers.Default) { Bitmap.createBitmap(ColourPath.disc(path.chroma, DISC), DISC, DISC, Bitmap.Config.ARGB_8888).asImageBitmap() }
    }
    val points = remember(path, slots.size) { path.points(slots.size) }
    val fills = points.map { path.colourAt(it).shown() }
    val said = stringResource(R.string.bl_path_disc, path.anchors.size)
    val rim = MaterialTheme.colorScheme.outlineVariant
    // Angles on the disc are the same in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.aspectRatio(1f).semantics { contentDescription = said }) {
            // Room round the disc for an anchor on its rim to be whole and easy to touch.
            val side = with(LocalDensity.current) { maxWidth.toPx() }
            val radius = side / 2 - with(LocalDensity.current) { MARGIN.toPx() }
            picture?.let { Image(it, null, Modifier.fillMaxSize().padding(MARGIN).clip(CircleShape)) }
            Canvas(Modifier.fillMaxSize()) {
                fun place(a: Anchor) = Offset(center.x + (a.x * radius).toFloat(), center.y - (a.y * radius).toFloat())
                drawCircle(rim, radius, center, style = Stroke(1.dp.toPx()))
                // Dark under light, so the line shows on any colour.
                for ((ink, width) in listOf(Color.Black.copy(alpha = 0.45f) to 5.dp.toPx(), Color.White to 2.5.dp.toPx())) {
                    for (i in 0 until path.anchors.lastIndex) drawLine(ink, place(path.anchors[i]), place(path.anchors[i + 1]), width, StrokeCap.Round)
                }
                points.forEachIndexed { i, p ->
                    if (slots[i].locked) return@forEachIndexed
                    drawCircle(Color.Black.copy(alpha = 0.45f), 8.5.dp.toPx(), place(p))
                    drawCircle(Color.White, 7.5.dp.toPx(), place(p))
                    drawCircle(fills[i], 5.5.dp.toPx(), place(p))
                }
            }
            for (i in path.anchors.indices) key(i) {
                AnchorHandle(path, i, i == selected, side / 2, radius, onSelect, onChange, onDone, onRemove)
            }
        }
    }
}

/** The disc's picture, in pixels a side: its colours change slowly, so it is drawn small and stretched. */
private const val DISC = 320

/** Half a touch target, so one centred on the rim stays inside the picture. */
private val MARGIN = 24.dp

/** One numbered anchor: a circle of the colour it stands on, ringed more heavily when it is chosen. */
@Composable
private fun AnchorHandle(
    path: ColourPath,
    i: Int,
    on: Boolean,
    centre: Float,
    radius: Float,
    onSelect: (Int) -> Unit,
    onChange: (path: ColourPath, live: Boolean) -> Unit,
    onDone: () -> Unit,
    onRemove: (Int) -> Unit,
) {
    val haptics = rememberHaptics()
    val half = with(LocalDensity.current) { MARGIN.toPx() }
    val now by rememberUpdatedState(path)
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val select by rememberUpdatedState(onSelect)
    val remove by rememberUpdatedState(onRemove)
    val anchor = path.anchors[i]
    val colour = path.colourAt(anchor)
    val fill = colour.shown()
    val name = stringResource(R.string.bl_path_anchor_desc, i + 1, path.anchors.size, spoken(LocalHost.current.prefs, colour, nameOf(colour)))
    val where = stringResource(R.string.bl_path_anchor_at, anchor.hue.roundToInt() % 360, (anchor.light * 100).roundToInt())
    val selectLabel = stringResource(R.string.bl_path_select)
    val hueOn = stringResource(R.string.wheel_hue_up); val hueBack = stringResource(R.string.wheel_hue_down)
    val lighter = stringResource(R.string.plane_lighter); val darker = stringResource(R.string.plane_darker)
    val removeLabel = stringResource(R.string.bl_path_remove)
    fun nudge(hue: Double, light: Double) {
        val a = now.anchors.getOrNull(i) ?: return
        select(i)
        change(now.moved(i, Anchor(normHue(a.hue + hue), (a.light + light).coerceIn(0.0, 1.0))), false)
        haptics.tick()
    }
    Box(
        // The chosen one is on top, so it can be dragged clear of another in the same place.
        Modifier.zIndex(if (on) 1f else 0f)
            .offset { IntOffset((centre + anchor.x * radius - half).roundToInt(), (centre - anchor.y * radius - half).roundToInt()) }
            .size(48.dp)
            .pointerInput(i, radius) {
                var x = 0.0
                var y = 0.0
                detectDragGestures(
                    onDragStart = {
                        now.anchors.getOrNull(i)?.let { a -> x = a.x; y = a.y }
                        select(i)
                        haptics.lift()
                    },
                    onDragEnd = { done(); haptics.click() },
                    onDragCancel = { done() },
                ) { event, d ->
                    event.consume()
                    val was = now.anchors.getOrNull(i) ?: return@detectDragGestures
                    val to = Anchor.at(x + d.x / radius, y - d.y / radius, was.hue)
                    x = to.x
                    y = to.y
                    change(now.moved(i, to), true)
                }
            }
            .pointerInput(i) { detectTapGestures { select(i) } }
            .semantics {
                contentDescription = name
                stateDescription = where
                selected = on
                onClick(selectLabel) { select(i); true }
                customActions = listOfNotNull(
                    CustomAccessibilityAction(hueOn) { nudge(10.0, 0.0); true },
                    CustomAccessibilityAction(hueBack) { nudge(-10.0, 0.0); true },
                    CustomAccessibilityAction(lighter) { nudge(0.0, 0.05); true },
                    CustomAccessibilityAction(darker) { nudge(0.0, -0.05); true },
                    if (path.anchors.size > ColourPath.MIN) CustomAccessibilityAction(removeLabel) { remove(i); true } else null,
                )
            }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val fine = e.isShiftPressed
                when (e.key) {
                    Key.DirectionLeft -> nudge(if (fine) 1.0 else 10.0, 0.0)
                    Key.DirectionRight -> nudge(if (fine) -1.0 else -10.0, 0.0)
                    Key.DirectionUp -> nudge(0.0, if (fine) 0.01 else 0.05)
                    Key.DirectionDown -> nudge(0.0, if (fine) -0.01 else -0.05)
                    Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> select(i)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(if (on) 36.dp else 30.dp).shadow(2.dp, CircleShape).background(fill, CircleShape)
                .border(if (on) 4.dp else 2.dp, Color.White, CircleShape)
                .border(1.dp, Color.Black.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("${i + 1}", Modifier.clearAndSetSemantics {}, color = contentOn(fill), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
