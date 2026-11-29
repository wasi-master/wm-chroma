// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ContrastScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.fixed
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextDecoration
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.ui.common.ChipRow
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.height
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlin.math.abs
import com.wasimaster.wmchroma.ui.kit.Corners

/**
 * Every pair of the Lab's colours, text on background, with its contrast. A failing cell opens
 * a fix that moves lightness only, so the hue the person chose stays. Two more views work the
 * other way round and make colours that pass: a grid of hues by target, and partners for one colour.
 */
@Composable
fun ContrastScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val lab = host.lab
    var method by rememberSaveable { mutableStateOf("wcag") }
    var target by rememberSaveable { mutableStateOf(4.5) }
    var pick by rememberSaveable { mutableStateOf<Pair<Int, Int>?>(null) }
    var view by rememberSaveable { mutableStateOf("pairs") }
    val list = lab.set.take(10)
    val fixed = stringResource(R.string.contrast_fixed)
    val cant = stringResource(R.string.contrast_cant)
    LabScaffold(stringResource(R.string.tool_contrast), onBack, guide = CONTRAST_GUIDE, tour = CONTRAST_TOUR, set = true) {
        val measure = if (method == "wcag") Method.WCAG else Method.APCA
        val setMethod: (Method) -> Unit = { m -> method = if (m == Method.WCAG) "wcag" else "apca"; target = if (m == Method.WCAG) 4.5 else 60.0 }
        // Each view comes back as it was left.
        val kept = rememberSaveableStateHolder()
        val views = listOf("pairs" to R.string.con_pairs, "system" to R.string.con_system, "partners" to R.string.con_partners)
        Column(Modifier.fillMaxSize()) {
        SecondaryScrollableTabRow(views.indexOfFirst { it.first == view }.coerceAtLeast(0), edgePadding = 12.dp) {
            for ((id, label) in views) Tab(view == id, { haptics.tick(); view = id }, text = { Text(stringResource(label)) })
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        kept.SaveableStateProvider(view) { when (view) {
        "system" -> SystemView(lab.set.toList(), measure, setMethod)
        "partners" -> PartnersView(lab.set.toList(), measure, target, setMethod) { target = it }
        else -> {
        val grid: @Composable () -> Unit = {
            Column {
            ChipRow {
                Row(Modifier.coachTarget("contrast-method"), horizontalArrangement = Arrangement.spacedBy(8.dp)) { MethodChips(measure, setMethod) }
                VerticalDivider(Modifier.height(24.dp))
                Row(Modifier.coachTarget("contrast-target"), horizontalArrangement = Arrangement.spacedBy(8.dp)) { TargetChips(measure, target) { target = it } }
            }
            ToolNote(stringResource(if (method == "wcag") R.string.contrast_note_wcag else R.string.contrast_note_apca))
            if (list.size < 2) { EmptyNote(stringResource(R.string.contrast_need_two)); return@Column }
            Box(Modifier.coachTarget("contrast-grid")) { Grid(list, if (method == "wcag") Method.WCAG else Method.APCA, target) { fg, bg -> pick = fg to bg; haptics.click() } }
            }
        }
        val pair: @Composable () -> Unit = {
            val sel = pick?.takeIf { (f, b) -> f in list.indices && b in list.indices }
            if (sel != null) {
                val (fi, bi) = sel
                val fg = list[fi]; val bg = list[bi]
                ToolHeading(R.string.contrast_pair)
                PairPreview(fg, bg)
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val m = if (method == "wcag") Method.WCAG else Method.APCA
                    FilledTonalButton(onClick = {
                        val c = Contrast.fix(fg, bg, target, m, Contrast.Side.FOREGROUND)
                        if (c == null) { haptics.reject(); host.say(cant) } else { haptics.confirm(); lab.replace(fi, c); host.say(fixed) }
                    }, shape = Corners.pill) { Text(stringResource(R.string.contrast_fix_text)) }
                    OutlinedButton(onClick = {
                        val c = Contrast.fix(fg, bg, target, m, Contrast.Side.BACKGROUND)
                        if (c == null) { haptics.reject(); host.say(cant) } else { haptics.confirm(); lab.replace(bi, c); host.say(fixed) }
                    }, shape = Corners.pill) { Text(stringResource(R.string.contrast_fix_bg)) }
                }
            }
        }
        // With room beside it, the grid takes one side and the pair picked from it the other.
        if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split && list.size >= 2) {
            com.wasimaster.wmchroma.ui.common.SidePanes(sideFraction = 0.4f, main = {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) { grid() }
            }) {
                Spacer(Modifier.height(8.dp))
                pair()
                if (pick == null) com.wasimaster.wmchroma.ui.common.EmptyNote(stringResource(R.string.contrast_pick_pair))
                Spacer(Modifier.height(24.dp))
            }
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) {
            com.wasimaster.wmchroma.ui.common.Centred(max = 840.dp) { Column { grid(); pair() } }
        }
        }
        } }
        }
        }
    }
}

/** WCAG 2 or APCA. */
@Composable
internal fun MethodChips(method: Method, onMethod: (Method) -> Unit) {
    FilterChip(method == Method.WCAG, { onMethod(Method.WCAG) }, label = { Text("WCAG 2") })
    FilterChip(method == Method.APCA, { onMethod(Method.APCA) }, label = { Text("APCA") })
}

/** The targets [method] is usually held to. */
@Composable
internal fun TargetChips(method: Method, target: Double, onTarget: (Double) -> Unit) {
    val targets = if (method == Method.WCAG) listOf(3.0 to "3:1", 4.5 to "4.5:1", 7.0 to "7:1") else listOf(45.0 to "Lc 45", 60.0 to "Lc 60", 75.0 to "Lc 75", 90.0 to "Lc 90")
    for ((t, label) in targets) FilterChip(target == t, { onTarget(t) }, label = { Text(label) })
}

/**
 * Text colours down the side, backgrounds along the top: each cell is the row's colour written
 * on the column's. Cells that miss the target are outlined in red.
 */
@Composable
private fun Grid(list: List<Colour>, method: Method, target: Double, onPick: (Int, Int) -> Unit) {
    val cc = LocalChromaColors.current
    val cell = 52.dp
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val prefs = LocalHost.current.prefs
    val names = list.map { spoken(prefs, it, nameOf(it)) }
    val openPair = stringResource(R.string.contrast_open_pair)
    Column(Modifier.horizontalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(stringResource(R.string.contrast_axis_text), Modifier.width(cell), style = MaterialTheme.typography.labelSmall, color = dim)
            Text(stringResource(R.string.contrast_axis_bg), style = MaterialTheme.typography.labelSmall, color = dim)
        }
        Row {
            Spacer(Modifier.width(cell))
            for (bg in list) Swatch(bg, Modifier.padding(2.dp).size(cell - 4.dp, 20.dp), SquircleShape(6.dp))
        }
        list.forEachIndexed { fi, fg ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Swatch(fg, Modifier.padding(2.dp).size(20.dp, cell - 4.dp), SquircleShape(6.dp))
                Spacer(Modifier.width(cell - 24.dp))
                list.forEachIndexed { bi, bg ->
                    if (fi == bi) { Spacer(Modifier.size(cell)); return@forEachIndexed }
                    val v = Contrast.measure(method, fg, bg)
                    val ok = v >= target
                    val label = if (method == Method.WCAG) fixed(kotlin.math.floor(v * 10) / 10, 1) else "${v.toInt()}"
                    val said = stringResource(if (ok) R.string.contrast_cell_pass else R.string.contrast_cell_fail, names[fi], names[bi], label)
                    Box(
                        Modifier.padding(2.dp).size(cell - 4.dp).clip(SquircleShape(10.dp)).background(bg.shown())
                            .border(if (ok) 0.dp else 2.dp, if (ok) Color.Transparent else cc.fail, SquircleShape(10.dp))
                            .clickable(onClickLabel = openPair) { onPick(fi, bi) }
                            .semantics { contentDescription = said },
                        contentAlignment = Alignment.Center,
                    ) {
                        // A miss is struck through as well as outlined, as the red outline is lost on reddish backgrounds.
                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum", textDecoration = if (ok) null else TextDecoration.LineThrough), color = fg.shown())
                    }
                }
            }
        }
    }
}

/** Real text at three sizes, so a pair is judged as it will be read. */
@Composable
fun PairPreview(fg: Colour, bg: Colour) {
    val w = Contrast.wcag(fg, bg)
    val a = Contrast.apca(fg, bg)
    val prefs = LocalHost.current.prefs
    val line = stringResource(R.string.contrast_pair_line, Formats.Hex.write(fg), Formats.Hex.write(bg), Contrast.wcagText(w), Contrast.wcagLevel(w), abs(a).toInt())
    val lineSaid = stringResource(R.string.contrast_pair_line_spoken, spoken(prefs, fg, nameOf(fg)), spoken(prefs, bg, nameOf(bg)), Contrast.wcagText(w), Contrast.wcagLevel(w), abs(a).toInt())
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(SquircleShape(16.dp)).background(bg.shown()).padding(16.dp)) {
        Text(stringResource(R.string.sample_heading), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = fg.shown())
        Text(stringResource(R.string.sample_body), style = MaterialTheme.typography.bodyMedium, color = fg.shown())
        Text(stringResource(R.string.sample_small), style = MaterialTheme.typography.labelSmall, color = fg.shown())
        Spacer(Modifier.height(8.dp))
        // Said again when a fix changes the pair, or another pair is picked.
        Text(line, Modifier.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = lineSaid }, style = MaterialTheme.typography.labelMedium, color = fg.shown())
    }
}
