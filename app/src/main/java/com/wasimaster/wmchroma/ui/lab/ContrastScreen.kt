package com.wasimaster.wmchroma.ui.lab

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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.engine.measure.Method
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlin.math.abs

/**
 * Every pair of a palette, text on background, with its contrast. A failing cell opens a fix
 * that moves lightness only, so the hue the person chose stays.
 */
@Composable
fun ContrastScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val (swatches, _, picker) = rememberSource()
    var method by rememberSaveable { mutableStateOf("wcag") }
    var target by rememberSaveable { mutableStateOf(4.5) }
    var pick by rememberSaveable { mutableStateOf<Pair<Long, Long>?>(null) }
    val list = swatches.take(10)
    val fixed = stringResource(R.string.contrast_fixed)
    val cant = stringResource(R.string.contrast_cant)
    ToolScaffold(stringResource(R.string.tool_contrast), onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            picker()
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(method == "wcag", { method = "wcag"; target = 4.5 }, label = { Text("WCAG 2") })
                FilterChip(method == "apca", { method = "apca"; target = 60.0 }, label = { Text("APCA") })
                val targets = if (method == "wcag") listOf(3.0 to "3:1", 4.5 to "4.5:1", 7.0 to "7:1") else listOf(45.0 to "Lc 45", 60.0 to "Lc 60", 75.0 to "Lc 75", 90.0 to "Lc 90")
                for ((t, label) in targets) FilterChip(target == t, { target = t }, label = { Text(label) })
            }
            ToolNote(stringResource(if (method == "wcag") R.string.contrast_note_wcag else R.string.contrast_note_apca))
            if (list.size < 2) { EmptyNote(stringResource(R.string.contrast_need_two)); return@Column }
            Grid(list, if (method == "wcag") Method.WCAG else Method.APCA, target) { fg, bg -> pick = fg.id to bg.id }
            val sel = pick?.let { (f, b) -> list.firstOrNull { it.id == f } to list.firstOrNull { it.id == b } }
            val fg = sel?.first; val bg = sel?.second
            if (fg != null && bg != null) {
                ToolHeading(R.string.contrast_pair)
                PairPreview(fg.colour, bg.colour)
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val m = if (method == "wcag") Method.WCAG else Method.APCA
                    FilledTonalButton(onClick = {
                        val c = Contrast.fix(fg.colour, bg.colour, target, m, Contrast.Side.FOREGROUND)
                        if (c == null) { haptics.reject(); host.say(cant) } else { haptics.confirm(); host.change(fixed) { host.store.updateSwatch(fg.id, c) } }
                    }) { Text(stringResource(R.string.contrast_fix_text)) }
                    OutlinedButton(onClick = {
                        val c = Contrast.fix(fg.colour, bg.colour, target, m, Contrast.Side.BACKGROUND)
                        if (c == null) { haptics.reject(); host.say(cant) } else { haptics.confirm(); host.change(fixed) { host.store.updateSwatch(bg.id, c) } }
                    }) { Text(stringResource(R.string.contrast_fix_bg)) }
                }
            }
        }
    }
}

@Composable
private fun Grid(list: List<Swatch>, method: Method, target: Double, onPick: (Swatch, Swatch) -> Unit) {
    val cc = LocalChromaColors.current
    val cell = 52.dp
    Column(Modifier.horizontalScroll(rememberScrollState()).padding(16.dp)) {
        Row {
            Spacer(Modifier.size(cell))
            for (bg in list) Swatch(bg.colour, Modifier.padding(2.dp).size(cell - 4.dp, 20.dp), SquircleShape(6.dp))
        }
        for (fg in list) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Swatch(fg.colour, Modifier.padding(2.dp).size(20.dp, cell - 4.dp), SquircleShape(6.dp))
                Spacer(Modifier.width(cell - 24.dp))
                for (bg in list) {
                    if (fg.id == bg.id) { Spacer(Modifier.size(cell)); continue }
                    val v = Contrast.measure(method, fg.colour, bg.colour)
                    val ok = v >= target
                    val label = if (method == Method.WCAG) "%.1f".format(java.util.Locale.ROOT, kotlin.math.floor(v * 10) / 10) else "${v.toInt()}"
                    Box(
                        Modifier.padding(2.dp).size(cell - 4.dp).clip(SquircleShape(10.dp)).background(bg.colour.shown())
                            .border(if (ok) 0.dp else 2.dp, if (ok) Color.Transparent else cc.fail, SquircleShape(10.dp))
                            .clickable { onPick(fg, bg) }
                            .semantics { contentDescription = "$label ${if (ok) "pass" else "fail"}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = fg.colour.shown())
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
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(SquircleShape(16.dp)).background(bg.shown()).padding(16.dp)) {
        Text(stringResource(R.string.sample_heading), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = fg.shown())
        Text(stringResource(R.string.sample_body), style = MaterialTheme.typography.bodyMedium, color = fg.shown())
        Text(stringResource(R.string.sample_small), style = MaterialTheme.typography.labelSmall, color = fg.shown())
        Spacer(Modifier.height(8.dp))
        Text("${Formats.Hex.write(fg)} on ${Formats.Hex.write(bg)} · ${Contrast.wcagText(w)} ${Contrast.wcagLevel(w)} · Lc ${abs(a).toInt()}", style = MaterialTheme.typography.labelMedium, color = fg.shown())
    }
}
