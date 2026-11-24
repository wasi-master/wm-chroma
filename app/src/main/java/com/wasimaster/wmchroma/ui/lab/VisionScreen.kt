package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Vision
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import androidx.compose.material.icons.Icons

@Composable
fun visionName(k: Kind): String = stringResource(
    when (k) {
        Kind.NONE -> R.string.c_vision_none
        Kind.PROTAN -> R.string.c_vision_protan
        Kind.DEUTAN -> R.string.c_vision_deutan
        Kind.TRITAN -> R.string.c_vision_tritan
        Kind.ACHROMA -> R.string.c_vision_achroma
    },
)

/**
 * A palette as people with each kind of colour-vision deficiency see it, side by side with
 * typical vision, and a warning for each pair that becomes hard to tell apart.
 */
@Composable
fun VisionScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var kind by rememberSaveable { mutableStateOf(Kind.DEUTAN.id) }
    var severity by rememberSaveable { mutableFloatStateOf(1f) }
    val k = Kind.of(kind)
    val colours = host.lab.set.toList()
    val clashes = remember(colours, k) { if (k == Kind.NONE) emptyList() else Vision.confusable(colours, k) }
    val cc = LocalChromaColors.current
    LabScaffold(stringResource(R.string.tool_vision), onBack, guide = VISION_GUIDE, tour = VISION_TOUR, set = true) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) {
            // All four kinds at once, two by two, so none hides off the edge.
            val kinds = Kind.entries.filter { it != Kind.NONE }
            Column(Modifier.padding(horizontal = 16.dp).coachTarget("vision-kinds"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in kinds.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (v in row) FilterChip(kind == v.id, { haptics.tick(); kind = v.id }, label = { Text(visionName(v), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }, modifier = Modifier.weight(1f))
                }
            }
            ToolNote(stringResource(R.string.vision_note))
            if (k != Kind.ACHROMA) Column(Modifier.coachTarget("vision-severity")) {
                Text(stringResource(R.string.severity_n, (severity * 100).toInt()), Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge)
                Slider(severity, { severity = it }, Modifier.padding(horizontal = 16.dp), valueRange = 0.1f..1f)
            }
            Column(Modifier.coachTarget("vision-typical")) {
                ToolHeading(R.string.vision_typical)
                Bands(colours.map { it.mapped(Gamut.SRGB).toCompose() })
            }
            Column(Modifier.coachTarget("vision-seen")) {
                ToolHeading(R.string.vision_as_seen)
                Bands(colours.map { Vision.simulate(it, k, severity.toDouble()).toCompose() })
            }
            Column(Modifier.coachTarget("vision-clash")) {
            if (clashes.isEmpty()) {
                ToolNote(stringResource(R.string.vision_ok))
            } else {
                ToolHeading(R.string.vision_clash)
                for ((i, j) in clashes) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Warning, null, Modifier.size(20.dp), tint = cc.warn)
                        Box(Modifier.padding(start = 12.dp).size(28.dp).clip(SquircleShape(8.dp)).background(colours[i].toCompose()))
                        Box(Modifier.padding(start = 4.dp).size(28.dp).clip(SquircleShape(8.dp)).background(colours[j].toCompose()))
                        Text(stringResource(R.string.vision_pair, Formats.Hex.write(colours[i]), Formats.Hex.write(colours[j])), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                ToolNote(stringResource(R.string.vision_clash_help))
            }
            }
            Row(Modifier.fillMaxWidth().coachTarget("vision-everywhere").padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.vision_everywhere), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.vision_everywhere_sum), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val on = host.prefs[S.vision] == kind
                Switch(on, { host.prefs[S.vision] = if (it) kind else "none"; haptics.click() })
            }
        }
    }
}

@Composable
private fun Bands(colours: List<androidx.compose.ui.graphics.Color>) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    if (colours.isEmpty()) { EmptyNote(stringResource(R.string.contrast_need_two)); return }
    Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(64.dp).clip(SquircleShape(16.dp)).border(1.dp, outline, SquircleShape(16.dp))) {
        for (c in colours) Box(Modifier.weight(1f).height(64.dp).background(c).semantics { contentDescription = "" })
    }
}

