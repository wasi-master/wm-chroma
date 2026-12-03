// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ContrastSystemView.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.fixed
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.pluralStringResource
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.make.ContrastSystem
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.FoldPanes
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.roundToInt

internal val ContrastColourSaver = Saver<Colour, String>({ ColourText.encode(it) }, { ColourText.decode(it) })

/** The most targets the grid takes. */
private const val MAX_TARGETS = 8

/** A target as it is written: "4.5:1" or "Lc 60". */
internal fun targetText(method: Method, v: Double): String = if (method == Method.WCAG) "${num(v, 2)}:1" else "Lc ${num(v, 2)}"

/** A contrast cut to two decimals rather than rounded, so a near miss never shows as a pass. */
internal fun contrastText(v: Double): String = fixed(floor(v * 100 + 1e-9) / 100, 2)

/** The targets a method can be asked for: below these APCA calls the contrast nothing, above them no pair gets there. */
private fun limits(method: Method): ClosedFloatingPointRange<Double> = if (method == Method.WCAG) 1.1..21.0 else 10.0..107.0

private fun readTargets(text: String): List<Double> = text.split(",").mapNotNull { it.toDoubleOrNull() }

/** What a grid was asked for. One worked out for something else is never saved as this one. */
private data class GridAsk(val colours: List<Colour>, val background: Colour, val targets: List<Double>, val method: Method, val mode: ContrastSystem.Mode)

private class GridMade(val ask: GridAsk, val grid: ContrastSystem.Grid)

/**
 * The hues of the set down the side and contrast targets along the top: each cell is that hue at
 * that contrast on the chosen background. Every row can be saved as a palette of its own.
 */
@Composable
internal fun SystemView(colours: List<Colour>, method: Method, onMethod: (Method) -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var background by rememberSaveable(stateSaver = ContrastColourSaver) { mutableStateOf(Colour.White) }
    var vivid by rememberSaveable { mutableStateOf(false) }
    // Each method keeps its own targets: a ratio means nothing as an Lc.
    var ratios by rememberSaveable { mutableStateOf("1.5,3.0,4.5,7.0,11.0") }
    var levels by rememberSaveable { mutableStateOf("30.0,45.0,60.0,75.0,90.0") }
    var choosing by remember { mutableStateOf(false) }
    // The target being changed, -1 for a new one.
    var editing by remember { mutableStateOf<Int?>(null) }
    val targets = readTargets(if (method == Method.WCAG) ratios else levels)
    fun setTargets(to: List<Double>) {
        val text = to.distinct().sorted().joinToString(",")
        if (method == Method.WCAG) ratios = text else levels = text
    }
    val ask = GridAsk(colours, background, targets, method, if (vivid) ContrastSystem.Mode.VIVID else ContrastSystem.Mode.EVEN)
    val made by produceState<GridMade?>(null, ask) {
        value = withContext(Dispatchers.Default) { GridMade(ask, ContrastSystem.grid(ask.colours, ask.background, ask.targets, ask.method, ask.mode)) }
    }
    val controls: @Composable () -> Unit = {
        Column {
            ChipRow {
                MethodChips(method) { haptics.tick(); onMethod(it) }
                VerticalDivider(Modifier.height(24.dp))
                FilterChip(!vivid, { haptics.tick(); vivid = false }, label = { Text(stringResource(R.string.con_even)) })
                FilterChip(vivid, { haptics.tick(); vivid = true }, label = { Text(stringResource(R.string.con_vivid)) })
            }
            ToolNote(stringResource(if (vivid) R.string.con_vivid_note else R.string.con_even_note))
            ToolHeading(R.string.con_background)
            ChipRow {
                val hex = Formats.Hex.write(background)
                val white = hex == Formats.Hex.write(Colour.White)
                val black = hex == Formats.Hex.write(Colour.Black)
                val own = !white && !black
                FilterChip(white, { haptics.tick(); background = Colour.White }, label = { Text(stringResource(R.string.con_white)) })
                FilterChip(black, { haptics.tick(); background = Colour.Black }, label = { Text(stringResource(R.string.con_black)) })
                FilterChip(
                    own, { haptics.click(); choosing = true },
                    label = { Text(if (own) hex else stringResource(R.string.con_choose)) },
                    leadingIcon = if (own) ({ Swatch(background, Modifier.size(FilterChipDefaults.IconSize), SquircleShape(5.dp)) }) else null,
                )
            }
            ToolHeading(R.string.con_targets)
            ChipRow {
                targets.forEachIndexed { i, t ->
                    val text = targetText(method, t)
                    val said = stringResource(R.string.con_target_edit, text)
                    AssistChip(
                        { haptics.click(); editing = i }, { Text(text, Modifier.clearAndSetSemantics {}) },
                        Modifier.semantics { contentDescription = said },
                        trailingIcon = { Icon(Icons.Outlined.Edit, null, Modifier.size(AssistChipDefaults.IconSize)) },
                    )
                }
                if (targets.size < MAX_TARGETS) AssistChip(
                    { haptics.click(); editing = -1 }, { Text(stringResource(R.string.con_target_add)) },
                    leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(AssistChipDefaults.IconSize)) },
                )
            }
        }
    }
    val table: @Composable () -> Unit = {
        val now = made
        Column {
            when {
                colours.isEmpty() -> EmptyNote(stringResource(R.string.contrast_need_two))
                now == null -> {
                    val working = stringResource(R.string.working)
                    CircularProgressIndicator(Modifier.padding(16.dp).size(32.dp).semantics { contentDescription = working })
                }
                else -> {
                    SystemGrid(now)
                    if (now.grid.columns.any { it.missed > 0 }) ToolNote(stringResource(R.string.con_out_of_reach_note))
                    if (now.grid.rows.size < now.ask.colours.size) ToolNote(stringResource(R.string.con_shared_rows))
                    SaveSystem(now, ready = now.ask == ask)
                }
            }
        }
    }
    val room = LocalRoom.current
    // A shorter half shows too little of it, so there the two stay side by side.
    val fold = room.tabletop?.takeIf { it.start >= 400.dp * LocalDensity.current.fontScale }
    // With room beside it, the grid takes one side and what it is made from the other. Stood like
    // a laptop, the grid is above the fold.
    if (fold != null) FoldPanes(fold, above = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) { table() }
    }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) { controls() }
    } else if (room.split) {
        SidePanes(sideWidth = room.side, main = {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) { table() }
        }) {
            Spacer(Modifier.height(8.dp))
            controls()
            Spacer(Modifier.height(24.dp))
        }
    } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) {
        Centred(max = 840.dp) { Column { controls(); table() } }
    }
    if (choosing) ColourChooser(stringResource(R.string.con_background), background, "con-ground", { choosing = false }) { background = it.copy(alpha = 1.0) }
    CollectedEffect("con-ground") { _, c -> background = c.copy(alpha = 1.0) }
    editing?.let { i ->
        TargetDialog(
            method, targets.getOrNull(i),
            onRemove = if (i in targets.indices && targets.size > 1) ({ haptics.click(); setTargets(targets.filterIndexed { j, _ -> j != i }); editing = null }) else null,
            onDismiss = { editing = null },
        ) { v ->
            haptics.confirm()
            setTargets(targets.filterIndexed { j, _ -> j != i } + v)
            editing = null
        }
    }
}

/** Asks for a target, saying what can be asked for when a number is out of range. */
@Composable
private fun TargetDialog(method: Method, initial: Double?, onRemove: (() -> Unit)?, onDismiss: () -> Unit, onDone: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial?.let { num(it, 2) }.orEmpty()) }
    val range = limits(method)
    // To two decimals, as it is shown, so the grid is held to the target on the screen.
    val value = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.let { (it * 100).roundToInt() / 100.0 }?.takeIf { it in range }
    val wrong = text.isNotBlank() && value == null
    val rangeText = stringResource(R.string.con_target_range, targetText(method, range.start), targetText(method, range.endInclusive))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.con_target_add else R.string.con_target_change)) },
        text = {
            OutlinedTextField(
                text, { text = it.take(8) },
                singleLine = true,
                label = { Text(stringResource(if (method == Method.WCAG) R.string.con_target_ratio else R.string.con_target_lc)) },
                isError = wrong,
                supportingText = { Text(rangeText) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (value != null) onDone(value) }),
            )
        },
        confirmButton = { TextButton(onClick = { if (value != null) onDone(value) }, enabled = value != null) { Text(stringResource(R.string.save)) } },
        dismissButton = {
            if (onRemove != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.con_target_remove)) }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/** The grid itself, on the background it was made for, with each target and its column's worst value along the top. */
@Composable
private fun SystemGrid(made: GridMade) {
    val ask = made.ask
    val prefs = LocalHost.current.prefs
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    // The cells grow with the text in them.
    val density = LocalDensity.current
    val least = with(density) { 76.sp.toDp() }.coerceAtLeast(72.dp)
    val cellH = with(density) { 40.sp.toDp() }.coerceAtLeast(52.dp)
    val headW = with(density) { 48.sp.toDp() }.coerceAtLeast(52.dp)
    val ground = ask.background.shown()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    // They share what width there is, up to twice their least, and scroll sideways past it.
    val cellW = ((maxWidth - 32.dp - headW) / made.grid.columns.size.coerceAtLeast(1)).coerceIn(least, least * 2)
    Column(Modifier.horizontalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Spacer(Modifier.width(headW))
            for (column in made.grid.columns) {
                val text = targetText(ask.method, column.target)
                val worst = column.worst?.let { contrastText(it) }
                val worstText = if (worst != null) stringResource(R.string.con_worst, worst) else stringResource(R.string.con_out_of_reach)
                val said = when {
                    worst == null -> stringResource(R.string.con_column_none, text)
                    column.missed > 0 -> stringResource(R.string.con_column_some, text, worst, column.missed)
                    else -> stringResource(R.string.con_column, text, worst)
                }
                Column(Modifier.width(cellW).clearAndSetSemantics { contentDescription = said }.padding(horizontal = 2.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), textAlign = TextAlign.Center)
                    Text(worstText, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = dim, textAlign = TextAlign.Center)
                }
            }
        }
        made.grid.rows.forEachIndexed { r, row ->
            val from = ask.colours[row.from]
            val name = spoken(prefs, from, nameOf(from))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val hue = row.hue
                val hueText = if (hue == null) stringResource(R.string.con_grey) else "${hue.roundToInt() % 360}°"
                // Each cell says its row, so the head of it would only repeat that.
                Column(Modifier.size(headW, cellH).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Swatch(from, Modifier.size(22.dp), SquircleShape(6.dp))
                    Text(hueText, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = dim, maxLines = 1)
                }
                Row(Modifier.background(ground)) {
                    for (column in made.grid.columns) SystemCell(name, targetText(ask.method, column.target), column.cells[r], ask.background, cellW, cellH)
                }
            }
        }
    }
    }
}

/** One hue at one target, with its contrast on it; or, where nothing reaches the target, an empty frame with a cross. */
@Composable
private fun SystemCell(row: String, target: String, cell: ContrastSystem.Cell?, background: Colour, width: Dp, height: Dp) {
    val host = LocalHost.current
    val shape = SquircleShape(10.dp)
    val sizing = Modifier.padding(2.dp).size(width - 4.dp, height - 4.dp)
    if (cell == null) {
        val ink = contentOn(background.shown())
        val said = stringResource(R.string.con_cell_none, row, target)
        Box(sizing.border(1.dp, ink, shape).semantics { contentDescription = said }, contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Close, null, Modifier.size(20.dp), tint = ink)
        }
        return
    }
    val fill by animateColorAsState(cell.colour.shown(), LocalMotion.current.glide(), label = "cell")
    val value = contrastText(cell.contrast)
    val said = stringResource(R.string.con_cell, row, target, value, Formats.Hex.write(cell.colour))
    val spot = rememberFlightSpot()
    Box(
        sizing.flightSwatch(spot, shape).flightPress(spot, cell.colour).clip(shape).background(fill)
            .clickable(onClickLabel = stringResource(R.string.open_details), role = Role.Button) { host.openDetail(cell.colour) }
            .semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        Text(value, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = contentOn(fill))
    }
}

/** Saves each row as a palette, named for its hue and the background, its colours named for their targets. */
@Composable
private fun SaveSystem(made: GridMade, ready: Boolean) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val ask = made.ask
    val grey = stringResource(R.string.con_grey)
    val title = stringResource(R.string.con_palette_title)
    val ground = Formats.Hex.write(ask.background)
    val palettes = remember(made, grey, title, ground) {
        made.grid.rows.mapIndexedNotNull { r, row ->
            val steps = made.grid.columns.mapNotNull { c -> c.cells[r]?.let { targetText(ask.method, c.target) to it.colour } }
            if (steps.isEmpty()) null else com.wasimaster.wmchroma.res.fill(title, arrayOf(if (row.hue == null) grey else Formats.Hex.write(ask.colours[row.from]), ground)) to steps
        }
    }
    if (palettes.isEmpty()) return
    val saved = pluralStringResource(R.plurals.con_saved, palettes.size, palettes.size)
    FilledTonalButton(
        onClick = {
            haptics.confirm()
            host.write {
                // A new palette goes to the top of the library, so the last row goes in first.
                palettes.asReversed().forEach { (name, steps) ->
                    host.store.createPalette(name, steps.map { it.second }, names = steps.map { it.first }, kind = Kind.SCALE)
                }
            }
            host.say(saved)
        },
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        enabled = ready, shape = Corners.pill,
    ) { Text(pluralStringResource(R.plurals.con_save, palettes.size, palettes.size)) }
}
