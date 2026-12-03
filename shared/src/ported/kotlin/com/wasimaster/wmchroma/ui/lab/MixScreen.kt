// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/MixScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.ui.kit.flightName
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmchroma.res.pluralStringResource
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Remove
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.wasimaster.wmchroma.ui.kit.Corners

/** One paint in the mix and how many parts of it go in. */
private data class Paint(val colour: Colour, val parts: Int)

private const val MAX_PAINTS = 6
private const val MAX_PARTS = 10

private fun encode(ps: List<Paint>) = ps.joinToString("|") { ColourText.encode(it.colour) + "@" + it.parts }

private fun decode(s: String): List<Paint> = s.split('|').mapNotNull { e ->
    val at = e.lastIndexOf('@'); if (at < 0) return@mapNotNull null
    val c = ColourText.decode(e.substring(0, at)) ?: return@mapNotNull null
    Paint(c, e.substring(at + 1).toIntOrNull()?.coerceIn(0, MAX_PARTS) ?: 1)
}

/** The same amounts blended as light: a weighted average in OKLab. */
private fun lightMix(ps: List<Paint>): Colour? {
    val live = ps.filter { it.parts > 0 }
    if (live.isEmpty()) return null
    var acc = live.first().colour; var w = live.first().parts.toDouble()
    for (p in live.drop(1)) { val nw = w + p.parts; acc = Mix.lerp(acc, p.colour, p.parts / nw, Space.OKLAB); w = nw }
    return acc
}

private fun paintMix(ps: List<Paint>): Colour? = ps.filter { it.parts > 0 }.takeIf { it.isNotEmpty() }?.let { live -> Mix.paint(live.map { it.colour to it.parts.toDouble() }) }

/**
 * Mixing, made plain: a few paints, how many parts of each, and the colour they make, shown
 * large. Match works the other way round: choose a colour, and it finds the parts of the same
 * paints that come closest.
 */
@Composable
fun MixScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var saved by rememberSaveable { mutableStateOf(encode(listOf(Paint(Colour.srgb(0.12, 0.23, 0.56), 1), Paint(Colour.srgb(0.96, 0.83, 0.0), 1)))) }
    val paints = remember(saved) { decode(saved) }
    val latest by rememberUpdatedState(paints)
    fun set(ps: List<Paint>) { saved = encode(ps) }
    // Mix and Match sit side by side: a swipe moves between them as the tabs do.
    val pager = androidx.compose.foundation.pager.rememberPagerState { 2 }
    val tab = pager.currentPage
    val pagerScope = androidx.compose.runtime.rememberCoroutineScope()
    fun goTab(i: Int) { pagerScope.launch { pager.animateScrollToPage(i) } }
    var asLight by rememberSaveable { mutableStateOf(false) }
    var choosing by remember { mutableStateOf<Int?>(null) }
    var targetText by rememberSaveable { mutableStateOf("") }
    val target = ColourText.decode(targetText) ?: host.lab.base
    LabScaffold(stringResource(R.string.tool_mix), onBack, guide = MIX_GUIDE, tour = MIX_TOUR) {
        Column(Modifier.fillMaxSize()) {
            SecondaryTabRow(tab, Modifier.coachTarget("mix-tabs")) {
                Tab(tab == 0, { goTab(0); haptics.tick() }, text = { Text(stringResource(R.string.mix_tab_mix)) })
                Tab(tab == 1, { goTab(1); haptics.tick() }, text = { Text(stringResource(R.string.mix_tab_match)) })
            }
            val result = if (asLight) lightMix(paints) else paintMix(paints)
            val modeRow: @Composable () -> Unit = {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).coachTarget("mix-mode")) {
                        SegmentedButton(!asLight, { asLight = false; haptics.tick() }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.mix_paint)) }
                        SegmentedButton(asLight, { asLight = true; haptics.tick() }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.mix_light)) }
                    }
            }
            val paintRows: @Composable () -> Unit = {
                    ToolHeading(R.string.mix_paints)
                    paints.forEachIndexed { i, p ->
                        PaintRow(
                            p, canRemove = paints.size > 1, first = i == 0,
                            onChoose = { choosing = i },
                            onParts = { n -> set(latest.mapIndexed { j, q -> if (j == i) q.copy(parts = n.coerceIn(0, MAX_PARTS)) else q }); haptics.tick() },
                            onRemove = { set(latest.filterIndexed { j, _ -> j != i }); haptics.confirm() },
                        )
                    }
                    if (paints.size < MAX_PAINTS) OutlinedButton(onClick = { choosing = -1 }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp).coachTarget("mix-add"), shape = Corners.pill) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Text(stringResource(R.string.mix_add), Modifier.padding(start = 8.dp))
                    }
                    if (result != null) UseRow(result)
            }
            val match: @Composable () -> Unit = {
                    Match(paints, target, onTarget = { choosing = -2 }, onUse = { parts ->
                        set(latest.mapIndexed { j, q -> q.copy(parts = parts.getOrElse(j) { q.parts }) }); goTab(0); haptics.confirm()
                    })
            }
            val split = com.wasimaster.wmchroma.ui.common.LocalRoom.current.split
            androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { page ->
            // With room beside it, the mix fills one side and the paints that make it sit beside.
            if (page == 0 && split) {
                com.wasimaster.wmchroma.ui.common.SidePanes(Modifier.fillMaxSize(), main = {
                    Column(Modifier.fillMaxSize()) {
                        BigResult(result, Modifier.padding(16.dp).fillMaxWidth().weight(1f).coachTarget("mix-result"))
                        modeRow()
                        Spacer(Modifier.height(12.dp))
                    }
                }) {
                    ToolNote(stringResource(if (asLight) R.string.mix_light_note else R.string.mix_paint_note))
                    paintRows()
                    Spacer(Modifier.height(32.dp))
                }
            } else if (page == 0) {
                // Small, the mix has room for its hex and its name on a line each, and the space round them.
                val text = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                val least = 64.dp + 56.dp * text
                PinnedResult(
                    result = {
                        com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) {
                            BigResult(result, Modifier.padding(16.dp).fillMaxSize().coachTarget("mix-result"))
                        }
                    },
                    heights = ResultHeights(full = maxOf(182.dp, least + 20.dp * text), least = least),
                ) {
                    com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) {
                        Column {
                            modeRow()
                            ToolNote(stringResource(if (asLight) R.string.mix_light_note else R.string.mix_paint_note))
                            paintRows()
                        }
                    }
                }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) { Column { match() } }
            }
            }
        }
    }
    val which = choosing
    if (which != null) {
        val title = stringResource(when (which) { -1 -> R.string.mix_add; -2 -> R.string.mix_target; else -> R.string.mix_paint_colour })
        val start = when (which) { -1 -> host.lab.base; -2 -> target; else -> paints.getOrNull(which)?.colour ?: host.lab.base }
        ColourChooser(title, start, "mix-$which", { choosing = null }) { c -> take(which, c, latest, ::set) { targetText = ColourText.encode(it) } }
    }
    CollectedEffect("mix-") { key, c -> take(key.removePrefix("mix-").toIntOrNull() ?: return@CollectedEffect, c, latest, ::set) { targetText = ColourText.encode(it) } }
}

/** Puts a chosen colour where it was asked for: a new paint (-1), the match target (-2) or paint [which]. */
private fun take(which: Int, c: Colour, paints: List<Paint>, set: (List<Paint>) -> Unit, target: (Colour) -> Unit) {
    when {
        which == -1 -> if (paints.size < MAX_PAINTS) set(paints + Paint(c, 1))
        which == -2 -> target(c)
        which in paints.indices -> set(paints.mapIndexed { j, q -> if (j == which) q.copy(colour = c) else q })
    }
}

@Composable
private fun BigResult(c: Colour?, modifier: Modifier) {
    val host = LocalHost.current
    val fill by animateColorAsState(c?.shown() ?: MaterialTheme.colorScheme.surfaceVariant, LocalMotion.current.glide(), label = "mix")
    val ink = contentOn(fill)
    val name = c?.let { nameOf(it) }
    // Said again whenever the mix changes, as each part is added or taken away.
    val said = c?.let { spoken(host.prefs, it, name) } ?: stringResource(R.string.mix_nothing)
    val spot = rememberFlightSpot()
    Column(
        modifier.flightSwatch(spot, 24.dp).then(if (c != null) Modifier.flightPress(spot, c) else Modifier).clip(SquircleShape(24.dp)).background(fill).clickable(enabled = c != null, onClickLabel = stringResource(R.string.open_details)) { c?.let { host.openDetail(it) } }
            .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = said }
            .padding(16.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        if (c == null) Text(stringResource(R.string.mix_nothing), Modifier.clearAndSetSemantics {}, color = ink, style = MaterialTheme.typography.bodyLarge)
        else {
            Text(Formats.Hex.write(c), Modifier.flightLabel(spot, Formats.Hex.write(c), ink).clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = ink)
            Text(name ?: Describe.plain(c), Modifier.flightName(spot, name ?: Describe.plain(c), ink.copy(alpha = 0.85f)).clearAndSetSemantics {}, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f))
        }
    }
}

/** One paint: its colour (tap to change), its name, and − parts + beside it. */
@Composable
private fun PaintRow(p: Paint, canRemove: Boolean, first: Boolean, onChoose: () -> Unit, onParts: (Int) -> Unit, onRemove: () -> Unit) {
    val hex = Formats.Hex.write(p.colour)
    val said = spoken(LocalHost.current.prefs, p.colour, nameOf(p.colour))
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).then(if (first) Modifier.coachTarget("mix-paint") else Modifier).clip(CircleShape).background(p.colour.shown()).border(1.dp, Color.Black.copy(alpha = 0.15f), CircleShape)
                .clickable(onClickLabel = stringResource(R.string.mix_paint_colour), onClick = onChoose)
                .semantics { contentDescription = said },
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(nameOf(p.colour) ?: Describe.plain(p.colour), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(hex, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(if (first) Modifier.coachTarget("mix-parts") else Modifier, verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = { onParts(p.parts - 1) }, enabled = p.parts > 0, modifier = Modifier.size(36.dp)) { Icon(Icons.Outlined.Remove, stringResource(R.string.mix_less)) }
            Text(pluralStringResource(R.plurals.mix_parts, p.parts, p.parts), Modifier.widthIn(min = 64.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
            FilledTonalIconButton(onClick = { onParts(p.parts + 1) }, enabled = p.parts < MAX_PARTS, modifier = Modifier.size(36.dp)) { Icon(Icons.Outlined.Add, stringResource(R.string.mix_more)) }
        }
        if (canRemove) IconButton(onClick = onRemove) { Icon(Icons.Outlined.Close, stringResource(R.string.remove_colour)) } else Spacer(Modifier.width(48.dp))
    }
}

/** What to do with the mixed colour. */
@Composable
private fun UseRow(c: Colour) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val added = stringResource(R.string.added_to_tray)
    val sent = stringResource(R.string.sent_to_pick)
    Row(Modifier.fillMaxWidth().coachTarget("mix-use").padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.wasimaster.wmchroma.ui.common.TrayButton({ listOf(c) }, after = { haptics.confirm() }) { click ->
            FilledTonalButton(onClick = click, shape = Corners.pill) { Text(stringResource(R.string.add_to_tray_short)) }
        }
        OutlinedButton(onClick = { haptics.confirm(); host.session.commit(c); host.remember(c, Source.TOOL); host.say(sent) }, shape = Corners.pill) { Text(stringResource(R.string.tray_use)) }
    }
}

/** The other way round: a colour to aim at, and the parts of the paints that come closest. */
@Composable
private fun Match(paints: List<Paint>, target: Colour, onTarget: () -> Unit, onUse: (List<Int>) -> Unit) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var found by remember(target, paints.map { it.colour }) { mutableStateOf<Mix.Recipe?>(null) }
    val prefs = LocalHost.current.prefs
    val targetSaid = stringResource(R.string.mix_target_is, spoken(prefs, target, nameOf(target)))
    val closestColour = found?.colour
    val closestSaid = closestColour?.let { stringResource(R.string.mix_closest_is, spoken(prefs, it, nameOf(it))) } ?: stringResource(R.string.mix_closest)
    ToolNote(stringResource(R.string.mix_match_note))
    Row(Modifier.fillMaxWidth().padding(16.dp).height(140.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(22.dp)).background(target.shown()).clickable(onClickLabel = stringResource(R.string.mix_target), onClick = onTarget).semantics { contentDescription = targetSaid }.padding(14.dp), verticalArrangement = Arrangement.Bottom) {
            val ink = contentOn(target.shown())
            Text(stringResource(R.string.mix_target), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.8f))
            Text(Formats.Hex.write(target), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = ink)
        }
        val r = found
        // The answer arrives a moment after Find is pressed, so it is said when it does.
        Column(Modifier.weight(1f).fillMaxHeight().clip(SquircleShape(22.dp)).background(r?.colour?.shown() ?: MaterialTheme.colorScheme.surfaceVariant).clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = closestSaid }.padding(14.dp), verticalArrangement = Arrangement.Bottom) {
            val ink = contentOn(r?.colour?.shown() ?: MaterialTheme.colorScheme.surfaceVariant)
            Text(stringResource(R.string.mix_closest), style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.8f))
            Text(r?.colour?.let { Formats.Hex.write(it) } ?: "—", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = ink)
        }
    }
    ToolHeading(R.string.mix_paints)
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        paints.forEachIndexed { i, p ->
            val n = found?.parts?.getOrNull(i)
            val partsText = if (n != null) pluralStringResource(R.plurals.mix_parts, n, n) else " "
            // Which paint, and how much of it: the dot alone says nothing to a screen reader.
            val paintSaid = spoken(prefs, p.colour, nameOf(p.colour))
            val dotSaid = if (n != null) stringResource(R.string.mix_paint_parts, paintSaid, partsText) else paintSaid
            Column(Modifier.clearAndSetSemantics { contentDescription = dotSaid }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(p.colour.shown()).border(1.dp, Color.Black.copy(alpha = 0.15f), CircleShape))
                Text(partsText, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    val r = found
    if (r != null) {
        val de = fixed(r.de2000, 1); val reading = readingText(Difference.reading(r.de2000))
        // "ΔE" is read out as a symbol; the spoken form says it in words.
        val resultSaid = stringResource(R.string.mix_match_result_spoken, de, reading)
        Text(
            stringResource(R.string.mix_match_result, de, reading),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { contentDescription = resultSaid }, style = MaterialTheme.typography.bodyMedium,
        )
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = !busy && paints.isNotEmpty(), onClick = {
            busy = true
            val ps = paints.map { it.colour }
            scope.launch {
                val res = withContext(Dispatchers.Default) { Mix.recipe(target, ps) }
                busy = false; found = res
                if (res != null) haptics.confirm() else haptics.reject()
            }
        }, shape = Corners.pill) { Text(stringResource(if (busy) R.string.mix_finding else R.string.mix_find)) }
        if (r != null) OutlinedButton(onClick = { onUse(r.parts) }, shape = Corners.pill) { Text(stringResource(R.string.mix_use_parts)) }
    }
}
