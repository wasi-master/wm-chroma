package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import kotlin.math.cos
import kotlin.math.sin

/** The rule names people know, in the order they usually learn them. */
@Composable
fun ruleName(r: Rule): String = stringResource(
    when (r) {
        Rule.COMPLEMENTARY -> R.string.rule_complementary
        Rule.ANALOGOUS -> R.string.rule_analogous
        Rule.TRIADIC -> R.string.rule_triadic
        Rule.SPLIT -> R.string.rule_split
        Rule.TETRADIC -> R.string.rule_tetradic
        Rule.SQUARE -> R.string.rule_square
        Rule.MONOCHROMATIC -> R.string.rule_mono
    },
)

/**
 * The editor's colour and the colours a rule puts beside it, on an OKLCH wheel where equal
 * angles look equally far apart. Each result can go to the editor, the tray or a palette.
 */
@Composable
fun HarmonyScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val base = host.session.committed
    var rule by rememberSaveable { mutableStateOf(Rule.TRIADIC.id) }
    var saving by remember { mutableStateOf(false) }
    val colours = remember(base, rule) { Harmony.of(base, Rule.of(rule)) }
    val added = stringResource(R.string.added_to_tray)
    ToolScaffold(stringResource(R.string.tool_harmony), onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (r in Rule.entries) FilterChip(rule == r.id, { haptics.tick(); rule = r.id }, label = { Text(ruleName(r)) })
            }
            Wheel(colours, Modifier.padding(24.dp).fillMaxWidth().aspectRatio(1f))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                colours.forEachIndexed { i, c -> HarmonyRow(c, isBase = i == 0 && Rule.of(rule) != Rule.MONOCHROMATIC) }
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { haptics.confirm(); host.write { host.store.addSwatches(host.store.trayId, colours) }; host.say(added) }) { Text(stringResource(R.string.add_all_to_tray)) }
                OutlinedButton(onClick = { saving = true }) { Text(stringResource(R.string.save_as_palette)) }
            }
        }
    }
    if (saving) SaveToPaletteDialog(colours) { saving = false }
}

@Composable
private fun HarmonyRow(c: Colour, isBase: Boolean) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val fill by animateColorAsState(c.shown(), LocalMotion.current.glide(), label = "harmony")
    val ink = contentOn(fill)
    val hex = Formats.Hex.write(c)
    Row(
        Modifier.fillMaxWidth().height(56.dp).clip(SquircleShape(14.dp)).background(fill)
            .clickable { haptics.click(); host.openDetail(c) }.padding(horizontal = 16.dp)
            .semantics { contentDescription = hex },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(hex, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = ink)
        if (isBase) Text(stringResource(R.string.base), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.8f))
        Text(
            stringResource(R.string.edit),
            Modifier.padding(start = 12.dp).clip(SquircleShape(8.dp)).clickable { haptics.click(); host.session.commit(c); host.remember(c, Source.TOOL) }.padding(8.dp),
            style = MaterialTheme.typography.labelLarge, color = ink,
        )
    }
}

/** A hue ring with a dot per colour and spokes from the centre, so the rule's shape shows. */
@Composable
private fun Wheel(colours: List<Colour>, modifier: Modifier) {
    val ring = remember {
        (0..36).map { Colour(Space.OKLCH, 0.72, 0.13, it * 10.0).toCompose() }
    }
    val dots = colours.map { it.shown() }
    val hues = colours.map { it.oklch.hueOr(0.0) }
    val chromas = colours.map { it.oklch.c2 }
    val outline = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val r = size.minDimension / 2
            val ringW = r * 0.14f
            drawCircle(Brush.sweepGradient(ring, center), r - ringW / 2, center, style = Stroke(ringW))
            for (i in dots.indices) {
                // Screen angle: hue 0 to the right, counter-clockwise as on a printed wheel.
                val a = Math.toRadians(-hues[i])
                val reach = (r - ringW * 1.6f) * (0.35f + (chromas[i] / 0.37).toFloat().coerceIn(0f, 1f) * 0.65f)
                val p = Offset(center.x + (cos(a) * reach).toFloat(), center.y + (sin(a) * reach).toFloat())
                drawLine(outline, center, p, strokeWidth = 2.dp.toPx())
                drawCircle(surface, 15.dp.toPx(), p)
                drawCircle(dots[i], 12.dp.toPx(), p)
            }
            drawCircle(outline, 4.dp.toPx(), center)
        }
    }
}
