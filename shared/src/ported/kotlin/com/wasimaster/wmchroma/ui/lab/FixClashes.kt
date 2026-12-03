// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/FixClashes.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.wasimaster.wmchroma.res.pluralStringResource
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Sight
import com.wasimaster.wmchroma.engine.vision.Untangle
import com.wasimaster.wmchroma.engine.vision.Vision
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/** What a fix was asked for. One worked out for something else is never shown as this one's, nor applied. */
private data class FixAsk(val colours: List<Colour>, val sights: List<Sight>, val locked: Set<Int>)

private class FixPlan(val ask: FixAsk, val result: Untangle.Result)

/**
 * Small changes that keep the set's colours apart for every kind of vision chosen. Each colour
 * is shown before and after, and tapping one locks it as it is. Under them are any pairs left
 * over, the kinds to fix for, and the whole set before and after as each kind sees it. How it
 * came out stays at the foot with Apply, and the set changes only when that is tapped. Starts
 * with the kinds in [start], at [severity].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FixClashesSheet(colours: List<Colour>, severity: Double, start: List<Kind>, onDismiss: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var kinds by remember { mutableStateOf(start.toSet()) }
    // A lock belongs to a colour in its place, so it goes when the set changes.
    var locked by remember(colours) { mutableStateOf(emptySet<Int>()) }
    val ask = FixAsk(colours, BLINDNESS.filter { it in kinds }.map { Sight.of(it, severity) }, locked)
    val found by produceState<FixPlan?>(null, ask) {
        value = withContext(Dispatchers.Default) { FixPlan(ask, Untangle.solve(ask.colours, ask.sights, ask.locked)) }
    }
    // The last answer for this set stays up while the next is worked out, so nothing jumps, but
    // only an answer to what is asked now can be applied.
    val plan = found?.takeIf { it.ask.colours == colours }
    val result = plan?.result
    val ready = plan != null && plan.ask == ask
    val applied = stringResource(R.string.vis_fix_applied)
    val stale = stringResource(R.string.vis_fix_stale)
    val buttons: @Composable () -> Unit = {
        TextButton(onClick = onDismiss, shape = Corners.pill) { Text(stringResource(R.string.cancel)) }
        Button(
            onClick = {
                if (ready && result != null) {
                    haptics.confirm()
                    host.replaceInLab(ask.colours, result.colours, applied, stale)
                    onDismiss()
                }
            },
            enabled = ready && result != null && result.changed.isNotEmpty(),
            shape = Corners.pill,
        ) { Text(stringResource(R.string.vis_fix_apply)) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.vis_fix), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                // Each row below says both of these itself.
                Row(Modifier.fillMaxWidth().clearAndSetSemantics {}.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) {
                    Text(stringResource(R.string.vis_before), Modifier.weight(BEFORE_SHARE), style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.vis_after), Modifier.weight(1f - BEFORE_SHARE).padding(start = 12.dp), style = MaterialTheme.typography.labelMedium)
                }
                val shape = SquircleShape(20.dp)
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
                    colours.forEachIndexed { i, c ->
                        FixRow(c, result?.colours?.get(i) ?: c, i in locked) { on ->
                            haptics.click()
                            locked = if (on) locked + i else locked - i
                        }
                    }
                }
                if (result != null && result.left.isNotEmpty()) {
                    ToolHeading(R.string.vis_fix_left)
                    for (p in result.left) LeftRow(result.colours[p.first], result.colours[p.second], p.kinds)
                    ToolNote(stringResource(R.string.vis_fix_left_help))
                }
                ToolHeading(R.string.vis_fix_for)
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in BLINDNESS) {
                        val on = k in kinds
                        FilterChip(
                            on,
                            {
                                // The last kind stays on: with none there is nothing to fix.
                                if (on && kinds.size == 1) haptics.reject() else { haptics.tick(); kinds = if (on) kinds - k else kinds + k }
                            },
                            label = { Text(visionShort(k)) },
                            leadingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                        )
                    }
                }
                if (severity < 0.995) ToolNote(stringResource(R.string.vis_fix_severity, (severity * 100).roundToInt()))
                if (plan != null && result != null) {
                    ToolHeading(R.string.vis_fix_preview)
                    BeforeAfter(visionShort(Kind.NONE), colours, result.colours, null)
                    for (s in plan.ask.sights) {
                        val seen = remember(result, s) { colours.map { Vision.simulate(it, s) } to result.colours.map { Vision.simulate(it, s) } }
                        BeforeAfter(visionShort(s.kind), seen.first, seen.second, result.before.count { s.kind in it.kinds } to result.left.count { s.kind in it.kinds })
                    }
                }
            }
            // Outside the scrolling part, so a long set never hides them. A wide window, which a
            // phone on its side has too, puts them on one line to leave more height for the colours.
            if (LocalRoom.current.wide) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Verdict(if (ready) result else null, Modifier.weight(1f))
                    buttons()
                }
            } else {
                Verdict(if (ready) result else null, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp))
                FlowRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) { buttons() }
            }
        }
    }
}

/** How the fix came out, in a line that is read out again whenever it changes. */
@Composable
private fun Verdict(result: Untangle.Result?, modifier: Modifier) {
    val cc = LocalChromaColors.current
    val text = when {
        result == null -> stringResource(R.string.working)
        result.before.isEmpty() -> stringResource(R.string.vis_fix_none)
        result.changed.isEmpty() -> stringResource(R.string.vis_fix_cannot)
        result.left.isEmpty() -> pluralStringResource(R.plurals.vis_fix_all, result.changed.size, result.changed.size)
        else -> pluralStringResource(R.plurals.vis_fix_some, result.left.size, result.left.size)
    }
    val clear = result != null && result.left.isEmpty()
    Row(modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (result != null) Icon(if (clear) Icons.Outlined.Check else Icons.Outlined.Warning, null, Modifier.padding(end = 12.dp).size(20.dp), tint = if (clear) cc.pass else cc.warn)
        Text(text, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
    }
}

/** How much of a colour's row shows it as it was. */
private const val BEFORE_SHARE = 0.4f

/** One colour before and, touching it, after. Tapping anywhere on them locks it. */
@Composable
private fun FixRow(before: Colour, after: Colour, locked: Boolean, onLock: (Boolean) -> Unit) {
    val prefs = LocalHost.current.prefs
    val fill by animateColorAsState(after.toCompose(), LocalMotion.current.glide(), label = "fixed")
    val from = spoken(prefs, before, nameOf(before))
    val to = spoken(prefs, after, nameOf(after))
    val change = stringResource(
        when {
            before == after -> R.string.vis_change_none
            abs(after.oklch.c1 - before.oklch.c1) < 0.001 -> R.string.vis_change_hue
            after.oklch.c1 > before.oklch.c1 -> R.string.vis_change_lighter
            else -> R.string.vis_change_darker
        },
    )
    val said = if (before == after) stringResource(R.string.vis_fix_row_same, from) else stringResource(R.string.vis_fix_row, from, to, change)
    val state = stringResource(if (locked) R.string.gen_locked else R.string.vis_unlocked)
    // A see-through colour reads as it looks over the sheet.
    val ink = contentOn(fill.compositeOver(MaterialTheme.colorScheme.surfaceContainerLow))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).height(IntrinsicSize.Min)
            .toggleable(locked, role = Role.Checkbox, onValueChange = onLock)
            .semantics { contentDescription = said; stateDescription = state },
    ) {
        Box(Modifier.weight(BEFORE_SHARE).fillMaxHeight().background(before.toCompose()))
        Row(
            Modifier.weight(1f - BEFORE_SHARE).fillMaxHeight().background(fill).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The row says these itself.
            Column(Modifier.weight(1f).padding(end = 8.dp).clearAndSetSemantics {}) {
                Text(Formats.Hex.write(after), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = ink)
                Text(change, style = MaterialTheme.typography.bodySmall, color = ink)
            }
            Icon(if (locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, null, Modifier.size(24.dp), tint = ink)
        }
    }
}

@Composable
private fun Chip(c: Color) {
    Box(Modifier.size(36.dp).clip(SquircleShape(10.dp)).background(c).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(10.dp)))
}

/** A pair the fix could not part, and the kinds of vision that mix it up. */
@Composable
private fun LeftRow(a: Colour, b: Colour, kinds: List<Kind>) {
    val prefs = LocalHost.current.prefs
    val who = kinds.map { visionShort(it) }.joinToString(", ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Warning, null, Modifier.padding(end = 12.dp).size(20.dp), tint = LocalChromaColors.current.warn)
        Chip(a.toCompose())
        Box(Modifier.padding(start = 4.dp)) { Chip(b.toCompose()) }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(stringResource(R.string.vision_pair, spoken(prefs, a, nameOf(a)), spoken(prefs, b, nameOf(b))), style = MaterialTheme.typography.bodyMedium)
            Text(who, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The set before, above how it is after, as one kind of vision sees it, with how many pairs clash in each, where that applies. */
@Composable
private fun BeforeAfter(name: String, before: List<Colour>, after: List<Colour>, clashes: Pair<Int, Int>?) {
    val counts = if (clashes == null) null else stringResource(R.string.vis_fix_counts, clashes.first, clashes.second)
    val said = if (counts == null) name else stringResource(R.string.vis_cell, name, counts)
    val shape = SquircleShape(12.dp)
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said }.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge)
        if (counts != null) Text(counts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.padding(top = 4.dp).fillMaxWidth().clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
            for (shown in listOf(before, after)) Row(Modifier.fillMaxWidth()) {
                for (c in shown) Box(Modifier.weight(1f).height(28.dp).background(c.toCompose()))
            }
        }
    }
}
