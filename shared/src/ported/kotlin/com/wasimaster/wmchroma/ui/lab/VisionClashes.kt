// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/VisionClashes.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.vision.Untangle
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning

/**
 * Whether [colours] can be told apart, in one line that is read out again whenever it changes.
 * When some of them look alike, [pairs] is how many pairs do, and tapping the line calls [onOpen].
 */
@Composable
internal fun ClashLine(colours: List<Colour>, pairs: Int, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val cc = LocalChromaColors.current
    // Two colours most people already mix up are not a clash, but they cannot be told apart either.
    val twins = remember(colours) { colours.indices.any { i -> (i + 1 until colours.size).any { j -> Difference.de2000(colours[i], colours[j]) < Untangle.THRESHOLD } } }
    val text = when {
        pairs > 0 -> pairsText(pairs)
        colours.size < 2 -> stringResource(R.string.vis_one)
        twins -> stringResource(R.string.vis_no_more)
        else -> stringResource(R.string.vis_all_apart)
    }
    val see = stringResource(R.string.vis_pairs_show)
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (pairs > 0) Modifier.clickable(onClickLabel = see, role = Role.Button, onClick = onOpen) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (pairs > 0) Icons.Outlined.Warning else if (colours.size < 2) Icons.Outlined.Add else Icons.Outlined.Check, null, Modifier.size(24.dp),
            tint = if (pairs > 0) cc.warn else if (colours.size < 2) MaterialTheme.colorScheme.onSurfaceVariant else cc.pass,
        )
        Text(text, Modifier.weight(1f).padding(horizontal = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
        if (pairs > 0) Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The pairs that look alike for each kind of vision in [rows], with the marks they have on the stage. */
@Composable
internal fun ClashSheet(colours: List<Colour>, rows: List<SeenRow>, onDismiss: () -> Unit) {
    OptionSheet(stringResource(R.string.vision_clash), onDismiss) {
        for (r in rows) {
            KindTitle(visionName(r.kind), r.clashes.size)
            val groups = remember(r) { groupsOf(r.seen.size, r.clashes) }
            for ((i, j) in r.clashes) PairRow(colours[i], colours[j], r.seen[i], r.seen[j], groups[i])
        }
        ToolNote(stringResource(R.string.vision_clash_help))
    }
}

/** A kind of vision and, in words and an icon, how many pairs it mixes up. */
@Composable
private fun KindTitle(name: String, clashes: Int) {
    val cc = LocalChromaColors.current
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Icon(if (clashes > 0) Icons.Outlined.Warning else Icons.Outlined.Check, null, Modifier.padding(start = 8.dp).size(18.dp), tint = if (clashes > 0) cc.warn else cc.pass)
        Text(
            pairsText(clashes), Modifier.weight(1f, fill = false).padding(start = 4.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A pair by its mark and names, with a small copy of the stage: the two as they are, above the two as seen. */
@Composable
private fun PairRow(a: Colour, b: Colour, seenA: Colour, seenB: Colour, group: Int) {
    val prefs = LocalHost.current.prefs
    val shape = SquircleShape(10.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClashMark(group)
        Column(Modifier.padding(horizontal = 12.dp).size(56.dp, 44.dp).clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
            for ((left, right) in listOf(a to b, seenA to seenB)) Row(Modifier.weight(1f)) {
                Box(Modifier.weight(1f).fillMaxHeight().background(left.toCompose()))
                Box(Modifier.weight(1f).fillMaxHeight().background(right.toCompose()))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.vision_pair, spoken(prefs, a, nameOf(a)), spoken(prefs, b, nameOf(b))), style = MaterialTheme.typography.bodyMedium)
            // Two colours can share a name, so their hex codes tell them apart.
            Text(
                stringResource(R.string.vision_pair, Formats.Hex.write(a), Formats.Hex.write(b)), Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
