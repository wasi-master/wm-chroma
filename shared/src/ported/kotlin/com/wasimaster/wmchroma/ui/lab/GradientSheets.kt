// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/GradientSheets.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.ui.common.nameOf
import androidx.compose.ui.semantics.heading
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.mix.CssGradient
import com.wasimaster.wmchroma.engine.mix.GradientKind
import com.wasimaster.wmchroma.engine.mix.GradientStop
import com.wasimaster.wmchroma.engine.mix.RadialShape
import com.wasimaster.wmchroma.engine.mix.RadialSize
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.CodeBlock
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.files.BrandIcons
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronLeft
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Image
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LinearScale
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Remove
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.RestartAlt
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SwapHoriz
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// What the gradient editor's sheets hold, and what its rows say each is set to.

/** Steps along the bar, showing the [colours] of what it is at. Null for either step means there is no more that way. */
@Composable
private fun Stepper(label: String, previous: String, next: String, onPrevious: (() -> Unit)?, onNext: (() -> Unit)?, colours: List<Colour>) = LeftToRight {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onPrevious?.invoke() }, enabled = onPrevious != null) { Icon(Icons.Outlined.ChevronLeft, previous) }
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            for (c in colours) Swatch(c, Modifier.size(24.dp), CircleShape)
            // The colours go with the label, so stepping says what the stop or gap is, not only where.
            val prefs = com.wasimaster.wmchroma.ui.LocalHost.current.prefs
            val said = (listOf(label) + colours.map { spoken(prefs, it, nameOf(it)) }).joinToString(", ")
            Text(label, Modifier.weight(1f, fill = false).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = said }, style = MaterialTheme.typography.titleSmall)
        }
        IconButton(onClick = { onNext?.invoke() }, enabled = onNext != null) { Icon(Icons.Outlined.ChevronRight, next) }
    }
}

/** Says the bar takes no more stops. The message a tap on it gives is hidden behind the sheet. */
@Composable
private fun FullNote(g: CssGradient, canAdd: Boolean) {
    if (!canAdd) ToolNote(stringResource(R.string.gradient_stops_full, g.stops.size))
}

// ---- stops ----

/** The chosen stop's exact place, a copy of it, and what can be done to all the stops at once. */
@Composable
internal fun StopOptions(
    g: CssGradient,
    selected: Int,
    canAdd: Boolean,
    onSelect: (Int) -> Unit,
    onMove: (Int, Double) -> Unit,
    onDuplicate: () -> Unit,
    onSpread: () -> Unit,
    onReverse: () -> Unit,
) {
    val s = g.stops.getOrNull(selected) ?: return
    val haptics = rememberHaptics()
    val order = stopOrder(g.stops)
    val rank = order.indexOf(selected)
    Stepper(
        stringResource(R.string.bl_stop_of, rank + 1, order.size), stringResource(R.string.gradient_prev_stop), stringResource(R.string.gradient_next_stop),
        onPrevious = if (rank > 0) ({ onSelect(order[rank - 1]) }) else null,
        onNext = if (rank < order.lastIndex) ({ onSelect(order[rank + 1]) }) else null,
        colours = listOf(s.colour),
    )
    FullNote(g, canAdd)
    val percent = (s.at * 100).roundToInt()
    fun nudge(by: Int) { onMove(selected, (percent + by).coerceIn(0, 100) / 100.0); haptics.tick() }
    LeftToRight {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
            IconButton(onClick = { nudge(-1) }, enabled = percent > 0) { Icon(Icons.Outlined.Remove, stringResource(R.string.move_left)) }
            SliderRow(stringResource(R.string.bl_position), stringResource(R.string.bl_path_percent, percent), s.at.toFloat(), 0f..1f, Modifier.weight(1f)) { v ->
                val snapped = (v * 100).roundToInt() / 100.0
                if (snapped != s.at) { if ((snapped * 100).roundToInt() % 10 == 0) haptics.detent(); onMove(selected, snapped) }
            }
            IconButton(onClick = { nudge(1) }, enabled = percent < 100) { Icon(Icons.Outlined.Add, stringResource(R.string.move_right)) }
        }
    }
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActChip(R.string.gradient_duplicate_stop, Icons.Outlined.ContentCopy, canAdd, onDuplicate)
        ActChip(R.string.gradient_spread, Icons.Outlined.LinearScale, true, onSpread)
        ActChip(R.string.gradient_reverse, Icons.Outlined.SwapHoriz, true, onReverse)
    }
}

@Composable
private fun ActChip(label: Int, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    AssistChip(onClick, { Text(stringResource(label)) }, enabled = enabled, leadingIcon = { Icon(icon, null, Modifier.size(AssistChipDefaults.IconSize)) })
}

// ---- easing ----

/** The gap after the chosen stop, by its place along the line. The last stop has none, so it stands for the gap before it. */
private fun gapOf(order: List<Int>, selected: Int): Int = order.indexOf(selected).coerceIn(0, order.lastIndex - 1)

/** How the chosen gap blends, and which gap that is when there are others. */
@Composable
internal fun easeWords(g: CssGradient, selected: Int): String {
    val order = stopOrder(g.stops)
    val gap = gapOf(order, selected)
    val s = g.stops[order[gap]]
    val ease = s.ease
    val hint = s.hint
    val how = when {
        ease != null -> stringResource(easeName(ease.kind))
        hint != null -> stringResource(R.string.bl_ease_midpoint, (hint * 100).roundToInt())
        else -> stringResource(R.string.bl_ease_linear)
    }
    return if (order.size == 2) how else stringResource(R.string.bl_gap_set, gap + 1, gap + 2, how)
}

/** One gap's easing, or its midpoint while it has none, with the gaps either side a step away. */
@Composable
internal fun EaseOptions(g: CssGradient, selected: Int, canAdd: Boolean, onSelect: (Int) -> Unit, onStop: (Int, (GradientStop) -> GradientStop) -> Unit) {
    val haptics = rememberHaptics()
    val order = stopOrder(g.stops)
    val gap = gapOf(order, selected)
    val i = order[gap]
    val s = g.stops[i]
    if (order.size > 2) Stepper(
        stringResource(R.string.bl_gap, gap + 1, gap + 2), stringResource(R.string.bl_gap_previous), stringResource(R.string.bl_gap_next),
        onPrevious = if (gap > 0) ({ onSelect(order[gap - 1]) }) else null,
        onNext = if (gap < order.lastIndex - 1) ({ onSelect(order[gap + 1]) }) else null,
        colours = listOf(s.colour, g.stops[order[gap + 1]].colour),
    )
    FullNote(g, canAdd)
    key(i) { GapEase(s.ease) { e -> onStop(i) { it.copy(ease = e) } } }
    if (s.ease == null) LeftToRight {
        val h = s.hint ?: 0.5
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
            SliderRow(stringResource(R.string.bl_midpoint), stringResource(R.string.bl_path_percent, (h * 100).roundToInt()), h.toFloat(), 0.05f..0.95f, Modifier.weight(1f)) { v ->
                val snapped = ((v * 20).roundToInt() / 20.0).coerceIn(0.05, 0.95)
                if (abs(snapped - h) > 1e-6) haptics.detent()
                onStop(i) { it.copy(hint = snapped.takeIf { x -> abs(x - 0.5) > 1e-6 }) }
            }
            IconButton(enabled = s.hint != null, onClick = { haptics.confirm(); onStop(i) { it.copy(hint = null) } }) {
                Icon(Icons.Outlined.RestartAlt, stringResource(R.string.gradient_midpoint_reset))
            }
        }
    }
}

// ---- shape ----

/** Which way the gradient points or how it spreads, and whether it repeats. */
@Composable
internal fun shapeWords(g: CssGradient): String {
    val shape = when (g.kind) {
        GradientKind.LINEAR -> stringResource(R.string.bl_path_degrees, g.angle.roundToInt())
        GradientKind.RADIAL -> "${g.shape.css}, ${g.size.css}"
        GradientKind.CONIC -> stringResource(R.string.gradient_from, g.angle.roundToInt())
    }
    return if (g.repeating) stringResource(R.string.bl_shape_repeats, shape, (g.repeatSize * 100).roundToInt()) else shape
}

/** The settings CSS has for this kind of gradient: angle, centre, shape and size words, and repeating. */
@Composable
internal fun ShapeOptions(g: CssGradient, update: (CssGradient) -> Unit) {
    val haptics = rememberHaptics()
    if (g.kind == GradientKind.RADIAL) {
        WordChips(stringResource(R.string.bl_radial_shape), RadialShape.entries, g.shape, { it.css }) { update(g.copy(shape = it)) }
        WordChips(stringResource(R.string.bl_radial_size), RadialSize.entries, g.size, { it.css }) { update(g.copy(size = it)) }
    } else SliderRow(
        stringResource(if (g.kind == GradientKind.LINEAR) R.string.bl_angle else R.string.bl_angle_start), stringResource(R.string.bl_path_degrees, g.angle.roundToInt()),
        g.angle.toFloat(), 0f..360f,
    ) { v ->
        val snapped = (v / 15f).roundToInt() * 15.0
        if (snapped != g.angle) haptics.detent()
        update(g.copy(angle = snapped))
    }
    // Across is left to right in every language, as it is on the picture.
    if (g.kind != GradientKind.LINEAR) LeftToRight {
        Column(Modifier.fillMaxWidth()) {
            CentreSlider(R.string.bl_centre_across, g.cx) { update(g.copy(cx = it)) }
            CentreSlider(R.string.bl_centre_down, g.cy) { update(g.copy(cy = it)) }
        }
    }
    GradientSwitch(stringResource(R.string.gradient_repeating), g.repeating) { update(g.copy(repeating = it)); haptics.click() }
    // With a notch for each 5%, a screen reader's step moves a whole one.
    if (g.repeating) SliderRow(
        stringResource(R.string.bl_repeat), stringResource(R.string.bl_path_percent, (g.repeatSize * 100).roundToInt()),
        g.repeatSize.toFloat(), 0.05f..0.5f, steps = 8,
    ) { v ->
        val next = ((v * 20).roundToInt() / 20.0).coerceIn(0.05, 0.5)
        if (abs(next - g.repeatSize) > 1e-6) { haptics.detent(); update(g.copy(repeatSize = next)) }
    }
}

@Composable
private fun CentreSlider(label: Int, at: Double, onChange: (Double) -> Unit) {
    val haptics = rememberHaptics()
    SliderRow(stringResource(label), stringResource(R.string.bl_path_percent, (at * 100).roundToInt()), at.toFloat(), 0f..1f) { v ->
        val next = (v * 100).roundToInt() / 100.0
        if (next != at) { if ((next * 100).roundToInt() % 10 == 0) haptics.detent(); onChange(next) }
    }
}

/** A few words to choose one of, the one in force ticked. */
@Composable
private fun <T> WordChips(title: String, options: List<T>, chosen: T, word: (T) -> String, onPick: (T) -> Unit) {
    val haptics = rememberHaptics()
    Text(title, Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge)
    FlowRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (o in options) {
            val on = o == chosen
            FilterChip(
                on, { if (!on) { haptics.tick(); onPick(o) } }, label = { Text(word(o)) },
                leadingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
            )
        }
    }
}

/** Something on or off, as a row to tap anywhere on. */
@Composable
internal fun GradientSwitch(label: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.labelLarge)
        Switch(on, onCheckedChange = null)
    }
}

// ---- start from ----

/**
 * Somewhere to start, each shown as a picture: the gradient as it was when the sheet opened, the
 * [ideas] made from its colours, and the [saved] ones. Choosing one leaves the sheet open, so
 * they can be gone through, and the first brings back the gradient there was [before]. [picked]
 * is the place of the one chosen last among those first two, or -1 once it was a saved one.
 */
@Composable
internal fun StartOptions(
    before: CssGradient,
    ideas: List<Pair<Int, CssGradient>>,
    saved: List<ChromaStore.GradientRow>,
    savedId: Long?,
    picked: Int,
    onPicked: (Int) -> Unit,
    onBefore: () -> Unit,
    onIdea: (Int, CssGradient) -> Unit,
    onSaved: (Long, CssGradient) -> Unit,
) {
    val prefs = LocalHost.current.prefs
    val made = listOf(R.string.bl_compare_yours to before) + ideas
    TileGrid(made.size) { i, sizing ->
        val (label, p) = made[i]
        GradientTile(p, i == picked, sizing, stringResource(label), scene = label == R.string.bl_preset_scrim) {
            onPicked(i)
            if (i == 0) onBefore() else onIdea(label, p)
        }
    }
    val names = rememberNames()
    val kept = remember(saved) { saved.mapNotNull { row -> parseGradient(row.json)?.let { row.id to it } } }
    if (kept.isEmpty()) return
    ToolHeading(R.string.gradient_saved_list)
    TileGrid(kept.size) { i, sizing ->
        val (id, gs) = kept[i]
        // Its colours in words, rather than the hex codes it was saved under.
        val said = remember(gs, names) { gs.stops.sortedBy { it.at }.joinToString(", ") { st -> spoken(prefs, st.colour, names?.nearest(st.colour)?.firstOrNull()?.name) } }
        GradientTile(gs, id == savedId, sizing, label = null, said = said) { onPicked(-1); onSaved(id, gs) }
    }
}

/** [count] tiles in rows, fewer to a row when the text is large. */
@Composable
private fun TileGrid(count: Int, tile: @Composable (Int, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // By the sheet's width, not the window's: on a tablet the sheet is as narrow as the controls.
        val across = if (LocalDensity.current.fontScale >= 1.5f) 2 else if (maxWidth >= 460.dp) 4 else 3
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp).selectableGroup()) {
            for (row in (0 until count).chunked(across)) Row(Modifier.fillMaxWidth()) {
                for (i in row) key(i) { tile(i, Modifier.weight(1f)) }
                if (row.size < across) Spacer(Modifier.weight((across - row.size).toFloat()))
            }
        }
    }
}

/** A gradient to choose, as a picture over its [label], or going by [said] when it has no label. */
@Composable
private fun GradientTile(g: CssGradient, on: Boolean, modifier: Modifier, label: String?, said: String? = null, scene: Boolean = false, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Column(
        modifier.clip(SquircleShape(16.dp)).background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .selectable(on, role = Role.RadioButton) { haptics.click(); onClick() }
            .semantics { if (said != null) contentDescription = said }.padding(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.5f)) {
            GradientPicture(g, Modifier.fillMaxSize().clip(SquircleShape(12.dp)), scene, TILE_DETAIL)
            if (on) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        if (label != null) Text(label, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// ---- code ----

/** A language the code is written in. */
private class CodeTab(val id: String, val name: String, val icon: ImageVector)

private val CODE_TABS = listOf(
    CodeTab("css", "CSS", BrandIcons.Css3), CodeTab("tailwind", "Tailwind", BrandIcons.Tailwind),
    CodeTab("compose", "Compose", BrandIcons.Compose), CodeTab("svg", "SVG", BrandIcons.Svg),
)

/** The gradient as code, a tab for each language, with a button to copy it and one to share a picture. */
@Composable
internal fun CodeOptions(g: CssGradient, output: String, onOutput: (String) -> Unit, onPng: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val name = stringResource(R.string.tool_gradient)
    SecondaryScrollableTabRow(CODE_TABS.indexOfFirst { it.id == output }.coerceAtLeast(0), containerColor = Color.Transparent, edgePadding = 0.dp) {
        for (tab in CODE_TABS) Tab(
            output == tab.id, { haptics.tick(); onOutput(tab.id) }, text = { Text(tab.name) },
            icon = { Icon(tab.icon, null, Modifier.size(20.dp)) },
        )
    }
    // Written off the main thread when a gap is eased: its stops take a moment to work out.
    // One language's code is never left up under another's tab, where it could be copied as it.
    // Kept with the gradient it was made for: while a newer one is worked out the last code stays
    // up, but Copy waits, so it never takes the last gradient's code as this one's.
    val eased by key(output) { produceState<Pair<Any?, String>>(null to "", g) { value = g to (if (g.eased) withContext(Dispatchers.Default) { gradientCode(g, output) } else "") } }
    val code = if (g.eased) eased.second else remember(g, output) { gradientCode(g, output) }
    val current = !g.eased || eased.first == g
    CodeBlock(code, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp))
    // Why the code is not just the stops, while it is not.
    if (g.eased) ToolNote(stringResource(R.string.bl_code_eased))
    else if (output == "css" && g.namesSpace && !g.repeating) ToolNote(stringResource(R.string.gradient_space_note_other))
    var copies by remember(output) { mutableIntStateOf(0) }
    var copied by remember(output) { mutableStateOf(false) }
    LaunchedEffect(output, copies) {
        if (copies == 0) return@LaunchedEffect
        copied = true
        delay(1300)
        copied = false
    }
    val copy: @Composable (Modifier) -> Unit = { sizing ->
        Button(onClick = { haptics.confirm(); host.copy(code, name); copies++ }, sizing, enabled = code.isNotEmpty() && current, shape = Corners.pill) {
            Crossfade(copied, animationSpec = motion.fadeIn(), label = "copied") { done ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (done) Icons.Outlined.Check else Icons.Outlined.ContentCopy, null, Modifier.size(18.dp))
                    Text(stringResource(if (done) R.string.copied else R.string.copy), Modifier.padding(start = 6.dp))
                }
            }
        }
    }
    val png: @Composable (Modifier) -> Unit = { sizing ->
        FilledTonalButton(onClick = onPng, sizing, shape = Corners.pill) {
            Icon(Icons.Outlined.Image, null, Modifier.size(18.dp))
            Text(stringResource(R.string.gradient_png), Modifier.padding(start = 6.dp))
        }
    }
    // Large text leaves no room for the two side by side.
    if (LocalDensity.current.fontScale >= 1.3f) Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        copy(Modifier.fillMaxWidth())
        png(Modifier.fillMaxWidth())
    } else Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        copy(Modifier.weight(1f))
        png(Modifier)
    }
}
