// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ChartSheets.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.fixed
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.BrewerRating
import com.wasimaster.wmchroma.engine.make.BrewerScheme
import com.wasimaster.wmchroma.engine.make.ChartColours
import com.wasimaster.wmchroma.engine.make.Spread
import com.wasimaster.wmchroma.engine.vision.Vision
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import kotlin.math.floor
import kotlin.math.roundToInt

// What the sheets of the chart colours tool hold.

/** ColorBrewer's ratings, in the order its site shows them. */
internal enum class ChartRating(val label: Int, val of: (BrewerScheme, Int) -> BrewerRating) {
    BLIND(R.string.chart_blind, BrewerScheme::blindSafe),
    PHOTOCOPY(R.string.chart_photocopy, BrewerScheme::photocopySafe),
    SCREEN(R.string.chart_screen, BrewerScheme::screenSafe),
    PRINT(R.string.chart_print, BrewerScheme::printSafe),
}

/** Cut rather than rounded, so a difference never shows as more than it is. */
private fun deText(v: Double): String = fixed(floor(v * 10) / 10, 1)

internal fun chartLightness(c: Colour): Int = (c.oklch.c1 * 100).roundToInt()

/** The colours as they are now, above the options that change them. */
@Composable
internal fun ChartPreview(colours: List<Colour>) {
    ColourStrip(colours, Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)))
}

/** One of a few choices, over the [colours] it makes. */
@Composable
internal fun ChartChoice(label: String, on: Boolean, colours: List<Colour>, onPick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .selectable(on, role = Role.RadioButton, onClick = onPick).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            if (on) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp))
        }
        ColourStrip(colours, Modifier.padding(top = 8.dp).fillMaxWidth().height(28.dp).clip(SquircleShape(8.dp)))
    }
}

/** Chips that go on to another line when they run out of room, as they do in a large font. */
@Composable
internal fun ChartChips(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
}

/** A chip with a tick on it while it is chosen. */
@Composable
internal fun ChartChip(label: Int, on: Boolean, onClick: () -> Unit) {
    FilterChip(
        on, onClick, label = { Text(stringResource(label)) },
        leadingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, Modifier.size(18.dp)) }) else null,
    )
}

/**
 * Every colour as a row: its place, hex, lightness and [marks]. A tap gives it to [onOpen]. With
 * [places], each can be changed and locked from its own row.
 */
@Composable
internal fun ChartValueList(colours: List<Colour>, marks: Map<Int, List<ChartMark>>, places: ChartPlaces?, onOpen: (Colour) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).clip(SquircleShape(18.dp))) {
        colours.forEachIndexed { i, c ->
            ValueRow(i, c, marks[i].orEmpty(), { onOpen(c) }) { ink ->
                if (places != null) {
                    val on = i in places.locked
                    IconButton(onClick = { places.onEdit(i) }, enabled = places.ready) {
                        Icon(Icons.Outlined.Edit, stringResource(R.string.chart_change_place, i + 1), tint = ink)
                    }
                    IconButton(onClick = { places.onLock(i) }, enabled = places.ready) {
                        Icon(if (on) Icons.Outlined.Lock else Icons.Outlined.LockOpen, stringResource(if (on) R.string.chart_unlock_place else R.string.chart_lock_place, i + 1), tint = ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun ValueRow(place: Int, colour: Colour, marks: List<ChartMark>, onOpen: () -> Unit, trailing: @Composable (Color) -> Unit) {
    val fill = colour.shown()
    val ink = contentOn(fill)
    val said = stringResource(R.string.chart_place_said, place + 1, spoken(LocalHost.current.prefs, colour, nameOf(colour)))
    val light = stringResource(R.string.chart_lightness_one, chartLightness(colour))
    val state = (listOf(light) + marks.map { it.text }).joinToString(". ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).background(fill)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.open_details), onClick = onOpen)
            .padding(start = 16.dp)
            .semantics { contentDescription = said; stateDescription = state },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${place + 1}", Modifier.padding(end = 16.dp).widthIn(min = 20.dp), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = ink)
        Column(Modifier.weight(1f).padding(vertical = 6.dp, horizontal = 4.dp)) {
            Text(Formats.Hex.write(colour), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = ink)
            Text(light, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = ink)
            for (m in marks) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(m.icon, null, Modifier.padding(end = 4.dp).size(16.dp), tint = ink)
                Text(m.text, style = MaterialTheme.typography.labelSmall, color = ink)
            }
        }
        trailing(ink)
    }
}

/** How far apart [colours] are: the smallest difference, the pairs that clash, then each kind of vision. */
@Composable
internal fun ChartApart(colours: List<Colour>, spread: Spread?) {
    SmallestLine(spread)
    if (spread == null) return
    Clashes(colours, spread)
    Seen(colours, spread)
}

/** The smallest difference in the set, read out when a search is done. */
@Composable
private fun SmallestLine(spread: Spread?) {
    val gap = spread?.smallest
    val working = stringResource(R.string.working)
    val text = if (gap == null) working else stringResource(R.string.chart_smallest, deText(gap.de2000), gap.first + 1, gap.second + 1, visionName(gap.vision))
    // "ΔE" is read out as a symbol, so it is said in words.
    val said = if (gap == null) working else stringResource(R.string.chart_smallest_said, deText(gap.de2000), gap.first + 1, gap.second + 1, visionName(gap.vision))
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = said },
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** The pairs that clash, each with the kinds of vision they clash for, or a line saying there are none. */
@Composable
private fun Clashes(colours: List<Colour>, spread: Spread) {
    val cc = LocalChromaColors.current
    val clashes = remember(spread) { spread.clashes().groupBy { it.first to it.second } }
    val below = ChartColours.CLASH.roundToInt()
    ToolHeading(R.string.chart_clash)
    if (clashes.isEmpty()) {
        SaidNote(stringResource(R.string.chart_clash_none, below), stringResource(R.string.chart_clash_none_said, below))
        return
    }
    for ((pair, gaps) in clashes) {
        val (i, j) = pair
        val name = stringResource(R.string.chart_clash_pair, i + 1, j + 1)
        val lines = gaps.map { stringResource(R.string.chart_clash_seen, visionName(it.vision), deText(it.de2000)) }
        val said = gaps.map { stringResource(R.string.chart_clash_seen_said, visionName(it.vision), deText(it.de2000)) }
        val all = (listOf(name) + said).joinToString(". ")
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = all },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Warning, null, Modifier.size(20.dp), tint = cc.warn)
            Box(Modifier.padding(start = 12.dp).size(28.dp).clip(SquircleShape(8.dp)).background(colours[i].shown()))
            Box(Modifier.padding(start = 4.dp).size(28.dp).clip(SquircleShape(8.dp)).background(colours[j].shown()))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                for (line in lines) Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    SaidNote(stringResource(R.string.chart_clash_note, below), stringResource(R.string.chart_clash_note_said, below))
}

/** For each kind of vision, the colours as it sees them and the closest two. */
@Composable
private fun Seen(colours: List<Colour>, spread: Spread) {
    val host = LocalHost.current
    ToolHeading(R.string.chart_seen)
    ToolNote(stringResource(R.string.chart_seen_note))
    for (v in ChartColours.VISIONS) {
        val gap = spread.smallest(v) ?: continue
        val seen = remember(colours, v) { colours.map { Vision.simulate(it, v) } }
        val names = seen.map { spoken(host.prefs, it, nameOf(it)) }.joinToString(", ")
        val said = stringResource(R.string.chart_closest_said, visionName(v), gap.first + 1, gap.second + 1, deText(gap.de2000), names)
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = said }) {
            Text(visionName(v), style = MaterialTheme.typography.labelLarge)
            Row(Modifier.padding(vertical = 4.dp).fillMaxWidth().heightIn(min = 36.dp).clip(SquircleShape(12.dp)).height(IntrinsicSize.Max)) {
                seen.forEachIndexed { i, c ->
                    // Already as that vision sees it, so the preview over the whole app is left off here.
                    val fill = c.toCompose()
                    Box(Modifier.weight(1f).fillMaxHeight().background(fill).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelSmall, color = contentOn(fill), maxLines = 1, softWrap = false)
                    }
                }
            }
            Text(stringResource(R.string.chart_closest, gap.first + 1, gap.second + 1, deText(gap.de2000)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A [ToolNote] with a sign in it that a screen reader would read badly, so it says [said] instead. */
@Composable
private fun SaidNote(text: String, said: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clearAndSetSemantics { contentDescription = said }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One of ColorBrewer's ratings, as a sign and a word. */
@Composable
internal fun ChartRatingRow(label: String, rating: BrewerRating) {
    val cc = LocalChromaColors.current
    val (icon, word, tint) = when (rating) {
        BrewerRating.YES -> Triple(Icons.Outlined.Check, R.string.chart_yes, cc.pass)
        BrewerRating.MAYBE -> Triple(Icons.Outlined.Warning, R.string.chart_maybe, cc.warn)
        BrewerRating.NO -> Triple(Icons.Outlined.Close, R.string.chart_no, cc.fail)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = tint)
        Text(label, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(word), style = MaterialTheme.typography.labelLarge)
    }
}
