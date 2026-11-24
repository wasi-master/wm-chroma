package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.mix.Mix
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.kit.LocalDrag
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close

private class Paint(colour: Colour, amount: Float) {
    var colour by androidx.compose.runtime.mutableStateOf(colour)
    var amount by androidx.compose.runtime.mutableFloatStateOf(amount)
}

/**
 * Mix colours like paint, beside the same amounts blended like light. Blue and yellow make a
 * green as paint, a grey as light. The paint model works on three bands of the spectrum, so it
 * is paint-like, not a prediction for real pigments.
 */
@Composable
fun MixScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val (swatches, _, picker) = rememberSource()
    val parts = remember {
        mutableStateListOf(Paint(Colour.srgb(0.12, 0.23, 0.56), 1f), Paint(Colour.srgb(0.96, 0.83, 0.0), 1f))
    }
    val live = parts.filter { it.amount > 0.001f }
    val paint = if (live.isEmpty()) null else Mix.paint(live.map { it.colour to it.amount.toDouble() })
    val light = if (live.isEmpty()) null else {
        // A weighted average in OKLab, built up pair by pair.
        var acc = live.first().colour; var w = live.first().amount.toDouble()
        for (p in live.drop(1)) { val nw = w + p.amount; acc = Mix.lerp(acc, p.colour, p.amount / nw, Space.OKLAB); w = nw }
        acc
    }
    ToolScaffold(stringResource(R.string.tool_mix), onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Row(Modifier.fillMaxWidth().padding(16.dp).height(160.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Result(paint, stringResource(R.string.mix_paint), Modifier.weight(1f))
                Result(light, stringResource(R.string.mix_light), Modifier.weight(1f))
            }
            ToolNote(stringResource(R.string.mix_note))
            parts.forEachIndexed { i, p ->
                PartRow(p, canRemove = parts.size > 2, onRemove = { parts.removeAt(i); haptics.confirm() }, id = "mix-$i")
            }
            if (parts.size < 6) {
                OutlinedButton(onClick = { parts += Paint(host.session.committed, 1f); haptics.click() }, Modifier.padding(horizontal = 16.dp)) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Text(stringResource(R.string.mix_add), Modifier.padding(start = 8.dp))
                }
            }
            Recipe(parts)
            ToolHeading(R.string.mix_from)
            picker()
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in swatches) {
                    Box(
                        Modifier.size(44.dp).clip(SquircleShape(12.dp)).background(s.colour.shown())
                            .clickable { if (parts.size < 6) { parts += Paint(s.colour, 1f); haptics.click() } }
                            .semantics { contentDescription = Formats.Hex.write(s.colour) },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(enabled = paint != null, onClick = {
                    val c = paint ?: return@FilledTonalButton
                    haptics.confirm(); host.session.commit(c); host.remember(c, Source.TOOL); host.addToTray(c)
                    host.say(host.context.getString(R.string.mix_used))
                }) { Text(stringResource(R.string.mix_use_paint)) }
                OutlinedButton(enabled = light != null, onClick = {
                    val c = light ?: return@OutlinedButton
                    haptics.confirm(); host.session.commit(c); host.addToTray(c)
                    host.say(host.context.getString(R.string.mix_used))
                }) { Text(stringResource(R.string.mix_use_light)) }
            }
        }
    }
}

/**
 * The reverse of mixing: the amounts of the paints above that come closest to the colour in the
 * editor. The search runs off the main thread and sets the sliders to what it finds.
 */
@Composable
private fun Recipe(parts: MutableList<Paint>) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { androidx.compose.runtime.mutableStateOf(false) }
    var found by remember { androidx.compose.runtime.mutableStateOf<Mix.Recipe?>(null) }
    val target = host.session.committed
    ToolHeading(R.string.mix_recipe_title)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(SquircleShape(12.dp)).background(target.shown()).semantics { contentDescription = Formats.Hex.write(target) })
        Text(stringResource(R.string.mix_recipe_sum), Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(enabled = !busy, onClick = {
            busy = true
            val paints = parts.map { it.colour }
            scope.launch {
                val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Mix.recipe(target, paints) }
                busy = false; found = r
                if (r != null) {
                    // The sliders stop at 4; mixing goes by ratio, so scaling every part keeps the result.
                    val scale = if (r.parts.max() > 4) 4f / r.parts.max() else 1f
                    r.parts.forEachIndexed { i, n -> parts.getOrNull(i)?.amount = n * scale }
                    haptics.confirm()
                }
            }
        }) { Text(stringResource(R.string.mix_recipe_go)) }
        found?.let { r ->
            Text(
                stringResource(R.string.mix_recipe_result, r.parts.joinToString(" : "), "%.1f".format(java.util.Locale.ROOT, r.de2000), readingText(com.wasimaster.wmchroma.engine.measure.Difference.reading(r.de2000))),
                Modifier.weight(1f).padding(start = 12.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun Result(c: Colour?, label: String, modifier: Modifier) {
    val host = LocalHost.current
    val fill by animateColorAsState(c?.shown() ?: MaterialTheme.colorScheme.surfaceVariant, LocalMotion.current.glide(), label = label)
    val ink = contentOn(fill)
    Column(
        modifier.fillMaxHeight().clip(SquircleShape(22.dp)).background(fill).clickable(enabled = c != null) { c?.let { host.openDetail(it) } }.padding(14.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.8f))
        if (c != null) {
            Text(Formats.Hex.write(c), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = ink)
            nameOf(c)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.85f)) }
        }
    }
}

@Composable
private fun PartRow(p: Paint, canRemove: Boolean, onRemove: () -> Unit, id: String) {
    val haptics = rememberHaptics()
    val drag = LocalDrag.current
    val hovering = drag.hovering == id
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(SquircleShape(12.dp)).background(p.colour.shown())
                .border(if (hovering) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, SquircleShape(12.dp))
                .dropTarget(id) { o, _ -> p.colour = o.colour; haptics.click() }
                .semantics { contentDescription = Formats.Hex.write(p.colour) },
        )
        Slider(p.amount, { p.amount = it }, Modifier.weight(1f).padding(horizontal = 12.dp), valueRange = 0f..4f)
        Text("%.1f".format(java.util.Locale.ROOT, p.amount), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
        if (canRemove) IconButton(onClick = onRemove) { Icon(Icons.Outlined.Close, stringResource(R.string.remove_colour)) }
    }
}
