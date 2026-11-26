package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Scale
import com.wasimaster.wmchroma.engine.make.Step
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown

/**
 * Ramps built from the editor's colour: a Tailwind-style 50 to 950 scale that keeps the hue in
 * OKLCH, tints, shades and tones, and the steps that reach set contrast ratios on white or black.
 */
@Composable
fun ScaleScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val base = host.lab.base
    var kind by rememberSaveable { mutableStateOf("tailwind") }
    var steps by rememberSaveable { mutableFloatStateOf(6f) }
    var onDark by rememberSaveable { mutableStateOf(false) }
    val n = steps.toInt()
    val scale: List<Step> = remember(base, kind, n, onDark) {
        when (kind) {
            "tints" -> Scale.tints(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "shades" -> Scale.shades(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "tones" -> Scale.tones(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "contrast" -> Scale.byContrast(base, if (onDark) Colour.Black else Colour.White, listOf(1.5, 2.0, 3.0, 4.5, 7.0, 10.0, 14.0))
            else -> Scale.tailwind(base)
        }
    }
    val saved = stringResource(R.string.scale_saved)
    val added = stringResource(R.string.added_to_tray)
    val title = stringResource(R.string.scale_title, Formats.Hex.write(base))
    val kinds = listOf("tailwind" to R.string.scale_tailwind, "tints" to R.string.scale_tints, "shades" to R.string.scale_shades, "tones" to R.string.scale_tones, "contrast" to R.string.scale_contrast)
    LabScaffold(stringResource(R.string.tool_scale), onBack, guide = SCALE_GUIDE, tour = SCALE_TOUR, base = true) {
        Column(Modifier.fillMaxSize()) {
            SecondaryScrollableTabRow(kinds.indexOfFirst { it.first == kind }.coerceAtLeast(0), Modifier.coachTarget("scale-kinds"), edgePadding = 12.dp) {
                for ((id, label) in kinds) Tab(kind == id, { haptics.tick(); kind = id }, text = { Text(stringResource(label)) })
            }
        // On a tablet the steps stop at a width that still reads as one list.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) { Column {
            when (kind) {
                "tailwind" -> ToolNote(stringResource(R.string.scale_note_tailwind))
                "contrast" -> {
                    ToolNote(stringResource(R.string.scale_note_contrast))
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!onDark, { onDark = false }, label = { Text(stringResource(R.string.on_white)) })
                        FilterChip(onDark, { onDark = true }, label = { Text(stringResource(R.string.on_black)) })
                    }
                }
                else -> {
                    // The slider says the count itself; left alone it would read a percentage.
                    val stepsSaid = stringResource(R.string.steps_n, n)
                    Text(stepsSaid, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
                    Slider(steps, { if (it.toInt() != n) haptics.detent(); steps = it }, Modifier.padding(horizontal = 16.dp).semantics { stateDescription = stepsSaid }, valueRange = 3f..12f, steps = 8)
                }
            }
            // The rows keep their places as the kind changes, so each step's colour glides to its new value.
            Column(Modifier.padding(16.dp).coachTarget("scale-steps").clip(SquircleShape(18.dp)).animateContentSize(LocalMotion.current.glide())) {
                for (s in scale) StepRow(s, if (kind == "contrast") (if (onDark) Colour.Black else Colour.White) else null)
            }
            Row(Modifier.fillMaxWidth().coachTarget("scale-save").padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    haptics.confirm()
                    host.write { host.store.createPalette(title, scale.map { it.colour }, names = scale.map { it.name }, kind = Kind.SCALE) }
                    host.say(saved)
                }) { Text(stringResource(R.string.save_as_palette)) }
                com.wasimaster.wmchroma.ui.common.TrayButton({ scale.map { it.colour } }, names = { scale.map { it.name } }) { click ->
                    OutlinedButton(onClick = click) { Text(stringResource(R.string.add_all_to_tray)) }
                }
            }
        } } }
        }
    }
}

@Composable
private fun StepRow(s: Step, against: Colour?) {
    val host = LocalHost.current
    val fill by animateColorAsState(s.colour.shown(), LocalMotion.current.glide(), label = "step")
    val ink = contentOn(fill)
    val hex = Formats.Hex.write(s.colour)
    val right = if (against != null) Contrast.wcagText(Contrast.wcag(s.colour, against)) else hex
    val said = spoken(host.prefs, s.colour, nameOf(s.colour))
    // On the Contrast tab the ratio is the point of the row, so it is said too.
    val desc = if (against != null) stringResource(R.string.scale_step_desc, s.name, said, right) else stringResource(R.string.scale_step_desc_plain, s.name, said)
    val baseWord = stringResource(R.string.base)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).background(fill).clickable(onClickLabel = stringResource(R.string.open_details)) { host.openDetail(s.colour) }.padding(horizontal = 16.dp)
            .semantics { contentDescription = desc; if (s.isBase) stateDescription = baseWord },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (s.isBase) FontWeight.Bold else FontWeight.Medium, fontFeatureSettings = "tnum"), color = ink)
        if (s.isBase) Text(stringResource(R.string.base), Modifier.padding(end = 12.dp), style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.8f))
        Text(right, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = ink)
    }
}
