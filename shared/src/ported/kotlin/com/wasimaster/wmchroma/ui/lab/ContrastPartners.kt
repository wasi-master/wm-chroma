// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ContrastPartners.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.ContrastSystem
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.FoldPanes
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.common.TrayButton
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What partners were asked for; they are drawn as the pairs they were found for. */
private data class PartnerAsk(val keep: Colour, val target: Double, val method: Method, val moving: Contrast.Side, val turn: Int)

private class PartnersFound(val ask: PartnerAsk, val cells: List<ContrastSystem.Cell>)

/**
 * Keeps one colour, as a background or as text, and finds colours of every hue that reach the
 * target beside it. Nothing is random and nothing leaves the phone: the same question gives the
 * same colours, and Show others asks the next one.
 */
@Composable
internal fun PartnersView(colours: List<Colour>, method: Method, target: Double, onMethod: (Method) -> Unit, onTarget: (Double) -> Unit) {
    val host = LocalHost.current
    val lab = host.lab
    val haptics = rememberHaptics()
    var keep by rememberSaveable(stateSaver = ContrastColourSaver) { mutableStateOf(lab.base) }
    var asText by rememberSaveable { mutableStateOf(false) }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    val ask = PartnerAsk(keep, target, method, if (asText) Contrast.Side.BACKGROUND else Contrast.Side.FOREGROUND, turn)
    val found by produceState<PartnersFound?>(null, ask) {
        value = withContext(Dispatchers.Default) { PartnersFound(ask, ContrastSystem.partners(ask.keep, ask.target, ask.method, ask.moving, ask.turn)) }
    }
    val now = found
    var picked by remember(now) { mutableIntStateOf(0) }
    val choose: (Colour) -> Unit = { c -> keep = c; turn = 0 }
    val finder: @Composable () -> Unit = {
        Column {
            ChipRow {
                MethodChips(method) { haptics.tick(); onMethod(it) }
                VerticalDivider(Modifier.height(24.dp))
                TargetChips(method, target) { haptics.tick(); onTarget(it) }
            }
            ToolNote(stringResource(R.string.con_partners_note))
            ToolHeading(R.string.con_keep)
            ChipRow {
                FilterChip(!asText, { haptics.tick(); asText = false }, label = { Text(stringResource(R.string.con_keep_background)) })
                FilterChip(asText, { haptics.tick(); asText = true }, label = { Text(stringResource(R.string.con_keep_text)) })
            }
            // The kept colour stays where it is in the row, and leads it only when it came from elsewhere.
            val offered = remember(colours, lab.base, keep) {
                val own = (listOf(lab.base) + colours + listOf(Colour.White, Colour.Black)).distinctBy { Formats.Hex.write(it) }
                if (own.any { Formats.Hex.write(it) == Formats.Hex.write(keep) }) own else listOf(keep) + own
            }
            KeepRow(offered, keep) { haptics.click(); choose(it) }
            OutlinedButton(onClick = { haptics.click(); choosing = true }, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), shape = Corners.pill) { Text(stringResource(R.string.con_choose)) }
            ToolHeading(R.string.con_found)
            when {
                now == null -> {
                    val working = stringResource(R.string.working)
                    CircularProgressIndicator(Modifier.padding(16.dp).size(32.dp).semantics { contentDescription = working })
                }
                now.cells.isEmpty() -> EmptyNote(stringResource(R.string.con_partners_none, targetText(now.ask.method, now.ask.target)))
                else -> {
                    FlowRow(
                        Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        now.cells.forEachIndexed { i, cell -> PartnerCell(now.ask, cell, i == picked) { haptics.click(); picked = i } }
                    }
                    FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { haptics.click(); turn++ }, shape = Corners.pill) { Text(stringResource(R.string.con_others)) }
                        TrayButton({ now.cells.map { it.colour } }) { click ->
                            OutlinedButton(onClick = click, shape = Corners.pill) { Text(stringResource(R.string.add_all_to_tray)) }
                        }
                    }
                }
            }
        }
    }
    val pair: @Composable () -> Unit = {
        val cell = now?.cells?.getOrNull(picked)
        if (now != null && cell != null) Column {
            ToolHeading(R.string.contrast_pair)
            if (now.ask.moving == Contrast.Side.FOREGROUND) PairPreview(cell.colour, now.ask.keep) else PairPreview(now.ask.keep, cell.colour)
            val added = stringResource(R.string.con_added)
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { haptics.confirm(); lab.add(cell.colour); host.say(added) },
                    enabled = colours.size < LAB_MAX, shape = Corners.pill,
                ) { Text(stringResource(R.string.con_add)) }
                OutlinedButton(onClick = { host.openDetail(cell.colour) }, shape = Corners.pill) { Text(stringResource(R.string.open_details)) }
            }
        }
    }
    val room = LocalRoom.current
    // A shorter half shows too little of it, so there the two stay side by side.
    val fold = room.tabletop?.takeIf { it.start >= 400.dp * LocalDensity.current.fontScale }
    // With room beside them, the colours found take one side and the pair picked from them the
    // other. Stood like a laptop, the pair is above the fold, and it is picked below.
    if (fold != null) FoldPanes(fold, above = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { pair() }
    }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) { finder() }
    } else if (room.split) {
        SidePanes(sideWidth = room.side, main = {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) { finder() }
        }) {
            Spacer(Modifier.height(8.dp))
            pair()
            Spacer(Modifier.height(24.dp))
        }
    } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) {
        Centred(max = 840.dp) { Column { finder(); pair() } }
    }
    if (choosing) ColourChooser(stringResource(R.string.con_keep), keep, "con-keep", { choosing = false }) { choose(it) }
    CollectedEffect("con-keep") { _, c -> choose(c) }
}

/** The colours that can be kept; the one that is has a ring and a tick. */
@Composable
private fun KeepRow(colours: List<Colour>, keep: Colour, onKeep: (Colour) -> Unit) {
    val prefs = LocalHost.current.prefs
    val kept = Formats.Hex.write(keep)
    val ring = MaterialTheme.colorScheme.onSurface
    ChipRow(Modifier.padding(vertical = 4.dp).selectableGroup()) {
        for (c in colours) {
            val on = Formats.Hex.write(c) == kept
            val said = spoken(prefs, c, nameOf(c))
            val fill = c.shown()
            Box(
                Modifier.size(48.dp).clip(SquircleShape(12.dp)).background(fill)
                    .border(if (on) 3.dp else 1.dp, if (on) ring else MaterialTheme.colorScheme.outlineVariant, SquircleShape(12.dp))
                    .selectable(on, role = Role.RadioButton) { onKeep(c) }
                    .semantics { contentDescription = said },
                contentAlignment = Alignment.Center,
            ) { if (on) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp), tint = contentOn(fill)) }
        }
    }
}

/** A partner drawn as the pair it makes: real text in one colour on the other, with the contrast it reaches. */
@Composable
private fun PartnerCell(ask: PartnerAsk, cell: ContrastSystem.Cell, picked: Boolean, onPick: () -> Unit) {
    val prefs = LocalHost.current.prefs
    val motion = LocalMotion.current
    val text = if (ask.moving == Contrast.Side.FOREGROUND) cell.colour else ask.keep
    val back = if (ask.moving == Contrast.Side.FOREGROUND) ask.keep.copy(alpha = 1.0) else cell.colour
    val ink by animateColorAsState(text.shown(), motion.glide(), label = "partner-text")
    val ground by animateColorAsState(back.shown(), motion.glide(), label = "partner-ground")
    val value = contrastText(cell.contrast)
    val said = stringResource(R.string.con_partner, spoken(prefs, cell.colour, nameOf(cell.colour)), value)
    // Grows with the text in it.
    val side = with(LocalDensity.current) { 76.sp.toDp() }.coerceAtLeast(72.dp)
    Box(
        Modifier.size(side).clip(SquircleShape(14.dp)).background(ground)
            .border(if (picked) 3.dp else 1.dp, if (picked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, SquircleShape(14.dp))
            .selectable(picked, role = Role.RadioButton, onClick = onPick)
            .semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Aa", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = ink)
            Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = ink)
        }
        if (picked) Icon(Icons.Outlined.Check, null, Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp), tint = ink)
    }
}
