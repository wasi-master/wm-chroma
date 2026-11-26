package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourEntryDialog
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.kit.LocalDrag
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SwapHoriz
import kotlin.math.abs

@Composable
fun readingText(r: Difference.Reading): String = stringResource(
    when (r) {
        Difference.Reading.SAME -> R.string.diff_same
        Difference.Reading.CLOSE_LOOK -> R.string.diff_close
        Difference.Reading.GLANCE -> R.string.diff_glance
        Difference.Reading.CLEAR -> R.string.diff_clear
        Difference.Reading.DIFFERENT -> R.string.diff_different
    },
)

/**
 * Two colours side by side, touching, as a print shop compares them, with the three common
 * ΔE measures, a plain reading of the size of the gap, and where the gap lies.
 */
@Composable
fun CompareScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val lab = host.lab
    val start = lab.base
    var aText by rememberSaveable { mutableStateOf("") }
    var bText by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Int?>(null) }
    val a = Parse.colour(aText) ?: start
    val b = Parse.colour(bText) ?: lab.set.firstOrNull { Formats.Hex.write(it) != Formats.Hex.write(a) } ?: Harmony.of(a, Rule.ANALOGOUS)[2]
    val d76 = Difference.de76(a, b)
    val d00 = Difference.de2000(a, b)
    val dOk = Difference.deOk(a, b)
    val la = a.oklch; val lb = b.oklch
    val dl = (lb.c1 - la.c1) * 100
    val dc = (lb.c2 - la.c2) * 100
    val dh = run {
        val raw = lb.hueOr(0.0) - la.hueOr(0.0)
        ((raw + 540) % 360) - 180
    }
    LabScaffold(stringResource(R.string.tool_compare), onBack, guide = COMPARE_GUIDE, tour = COMPARE_TOUR) {
        val sides: @Composable (Modifier) -> Unit = { sizing ->
            Box(sizing) {
                Row(Modifier.fillMaxWidth().fillMaxHeight().coachTarget("compare-sides").clip(SquircleShape(24.dp))) {
                    Slot(a, stringResource(R.string.compare_first), "compare-a", Modifier.weight(1f), onDrop = { aText = Formats.Oklch.write(it) }) { editing = 0 }
                    Slot(b, stringResource(R.string.compare_second), "compare-b", Modifier.weight(1f), onDrop = { bText = Formats.Oklch.write(it) }) { editing = 1 }
                }
                FilledTonalIconButton(onClick = {
                    haptics.click()
                    val t = Formats.Oklch.write(a); aText = Formats.Oklch.write(b); bText = t
                }, Modifier.align(Alignment.Center).coachTarget("compare-swap")) { Icon(Icons.Outlined.SwapHoriz, stringResource(R.string.swap)) }
            }
        }
        val readings: @Composable () -> Unit = {
            ToolNote(stringResource(R.string.compare_drop))
            Text(readingText(Difference.reading(d00)), Modifier.padding(horizontal = 16.dp).coachTarget("compare-reading"), style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.padding(16.dp).coachTarget("compare-de"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Metric("ΔE 2000", "2000", d00, highlight = true)
                Metric("ΔE OK", "OK", dOk)
                Metric("ΔE 76", "76", d76)
            }
            ToolHeading(R.string.compare_where)
            Column(Modifier.padding(horizontal = 16.dp).coachTarget("compare-where"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Axis(stringResource(R.string.axis_lightness), dl, stringResource(if (dl >= 0) R.string.lighter else R.string.darker), "%.1f".format(java.util.Locale.ROOT, abs(dl)))
                Axis(stringResource(R.string.axis_chroma), dc, stringResource(if (dc >= 0) R.string.more_vivid else R.string.more_muted), "%.1f".format(java.util.Locale.ROOT, abs(dc)))
                if (la.c2 > 0.02 && lb.c2 > 0.02) Axis(stringResource(R.string.axis_hue), dh, Math.round(dh).toInt().let { d -> if (d > 0) "+$d°" else "$d°" }, null)
            }
        }
        // With room beside them, the two colours fill one side's height and the readings sit beside.
        if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
            com.wasimaster.wmchroma.ui.common.SidePanes(main = {
                Column(Modifier.fillMaxSize()) {
                    ToolNote(stringResource(R.string.compare_note))
                    sides(Modifier.padding(16.dp).fillMaxWidth().weight(1f))
                }
            }) {
                readings()
                Spacer(Modifier.height(24.dp))
            }
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) {
                Column {
                    ToolNote(stringResource(R.string.compare_note))
                    sides(Modifier.padding(16.dp).fillMaxWidth().height(if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.wide) 320.dp else 220.dp))
                    readings()
                }
            }
        }
    }
    editing?.let { which ->
        ColourChooser(stringResource(if (which == 0) R.string.compare_first else R.string.compare_second), if (which == 0) a else b, "compare-$which", { editing = null }) { c ->
            if (which == 0) aText = Formats.Oklch.write(c) else bText = Formats.Oklch.write(c)
        }
    }
    CollectedEffect("compare-") { key, c -> if (key.endsWith("0")) aText = Formats.Oklch.write(c) else bText = Formats.Oklch.write(c) }
}

@Composable
private fun Slot(c: Colour, side: String, id: String, modifier: Modifier, onDrop: (Colour) -> Unit, onTap: () -> Unit) {
    val drag = LocalDrag.current
    val fill by animateColorAsState(c.shown(), LocalMotion.current.glide(), label = id)
    val haptics = rememberHaptics()
    val hovering = drag.hovering == id
    val grow by animateFloatAsState(if (hovering) 0.94f else 1f, LocalMotion.current.snap(), label = "hover")
    val ink = contentOn(fill)
    val hex = Formats.Hex.write(c)
    // Which side, then the colour: two bare values would not say which is which.
    val said = stringResource(R.string.compare_side, side, spoken(LocalHost.current.prefs, c, nameOf(c)))
    Box(
        modifier.fillMaxHeight().scale(grow).background(fill)
            .then(if (hovering) Modifier.border(3.dp, ink, androidx.compose.ui.graphics.RectangleShape) else Modifier)
            .clickable(onClickLabel = stringResource(R.string.lab_set_change), onClick = onTap)
            .dropTarget(id) { o, _ -> haptics.click(); onDrop(o.colour) }
            .semantics { contentDescription = said },
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(hex, Modifier.padding(16.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = ink)
    }
}

@Composable
private fun Metric(label: String, version: String, v: Double, highlight: Boolean = false) {
    // "ΔE" is read out as a symbol, so the row says it in words, with its value.
    val said = stringResource(R.string.compare_metric, version, "%.2f".format(java.util.Locale.ROOT, v))
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
        Text("%.2f".format(java.util.Locale.ROOT, v), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal))
    }
}

/** One axis of the gap, as a bar out from the middle, and a word for which way it goes. */
@Composable
private fun Axis(label: String, v: Double, words: String, amount: String?) {
    val bar = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val f by animateFloatAsState((abs(v) / 12.0).toFloat().coerceIn(0f, 1f), LocalMotion.current.glide(), label = label)
    // The bar shows the size of the gap only by its length; the row says it.
    val said = if (amount != null) stringResource(R.string.compare_axis_desc, label, words, amount) else stringResource(R.string.compare_axis_desc_short, label, words)
    Row(Modifier.fillMaxWidth().height(40.dp).clearAndSetSemantics { contentDescription = said }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(0.3f), style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.weight(0.4f).height(8.dp).clip(SquircleShape(4.dp)).background(track)) {
            Box(Modifier.weight(1f)) {
                if (v < 0) Box(Modifier.fillMaxWidth(f).height(8.dp).align(Alignment.CenterEnd).background(bar))
            }
            Box(Modifier.weight(1f)) {
                if (v >= 0) Box(Modifier.fillMaxWidth(f).height(8.dp).background(bar))
            }
        }
        Text(words, Modifier.weight(0.3f).padding(start = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
