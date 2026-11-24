package com.wasimaster.wmchroma.ui.lab

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.wasimaster.wmchroma.ui.common.ChipRow
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.measure.Contrast
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning

/** The parts of a sample screen a palette colour can be given to. */
enum class Part(@StringRes val label: Int) {
    BACKGROUND(R.string.part_background), SURFACE(R.string.part_surface), TEXT(R.string.part_text),
    PRIMARY(R.string.part_primary), ON_PRIMARY(R.string.part_on_primary), ACCENT(R.string.part_accent),
}

/**
 * A first guess at who plays what: lightest behind, darkest for text, the surface that keeps
 * text most readable, and the most colourful of the rest for actions.
 */
fun guessParts(colours: List<Colour>, dark: Boolean = false): Map<Part, Int> {
    if (colours.isEmpty()) return emptyMap()
    val byL = colours.indices.sortedBy { colours[it].oklch.c1 }
    // Light: lightest behind, darkest for text. Dark turns that round.
    val bg = if (dark) byL.first() else byL.last()
    val text = if (dark) byL.last() else byL.first()
    val rest = colours.indices.filter { it != bg && it != text }
    val surface = rest.maxByOrNull { Contrast.wcag(colours[text], colours[it]) }
        ?.takeIf { Contrast.wcag(colours[text], colours[it]) >= 4.5 } ?: bg
    val lively = rest.filter { it != surface }.sortedByDescending { colours[it].oklch.c2 }
    val primary = lively.firstOrNull() ?: rest.firstOrNull() ?: text
    val accent = lively.getOrNull(1) ?: primary
    val onPrimary = listOf(bg, text).maxBy { Contrast.wcag(colours[it], colours[primary]) }
    return mapOf(Part.BACKGROUND to bg, Part.SURFACE to surface, Part.TEXT to text, Part.PRIMARY to primary, Part.ON_PRIMARY to onPrimary, Part.ACCENT to accent)
}

/**
 * The Lab's colours tried on a sample app screen. Each part of the screen takes one colour: a
 * first guess, then whatever the person gives it. The list under the screen says who plays
 * what. Text that fails WCAG AA on what it sits on is marked where it sits.
 */
@Composable
fun PlaygroundScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val colours = host.lab.set.toList().ifEmpty { fallbackColours(host.lab.base) }
    // White and black are always on offer too, for text and backgrounds.
    val choices = remember(colours) { (colours + listOf(Colour.White, Colour.Black)).distinctBy { Formats.Hex.write(it) } }
    var dark by rememberSaveable { mutableStateOf(false) }
    var assigned by rememberSaveable(colours.map { Formats.Hex.write(it) }.joinToString(), dark) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var selected by rememberSaveable { mutableStateOf(Part.PRIMARY.name) }
    var screen by rememberSaveable { mutableStateOf(0) }
    val guess = remember(colours, dark) { guessParts(colours, dark) }
    fun of(p: Part): Colour = choices[(assigned[p.name] ?: guess[p] ?: 0).coerceIn(0, choices.lastIndex)]
    val parts = Part.entries.associateWith { of(it) }
    val select: (Part) -> Unit = { haptics.tick(); selected = it.name }
    LabScaffold(stringResource(R.string.tool_playground), onBack, guide = PLAYGROUND_GUIDE, set = true, actions = {
        TextButton(onClick = { assigned = emptyMap(); haptics.click() }, enabled = assigned.isNotEmpty()) { Text(stringResource(R.string.playground_auto)) }
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) {
            ChipRow {
                FilterChip(screen == 0, { screen = 0 }, label = { Text(stringResource(R.string.playground_shop)) })
                FilterChip(screen == 1, { screen = 1 }, label = { Text(stringResource(R.string.playground_profile)) })
                VerticalDivider(Modifier.height(24.dp))
                FilterChip(dark, { dark = !dark; haptics.click() }, label = { Text(stringResource(R.string.playground_dark)) })
            }
            Box(Modifier.padding(16.dp).fillMaxWidth().aspectRatio(0.62f).clip(SquircleShape(28.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(28.dp))) {
                if (screen == 0) Shop(parts, Part.valueOf(selected), select) else Profile(parts, Part.valueOf(selected), select)
            }
            ToolHeading(R.string.playground_roles)
            ToolNote(stringResource(if (assigned.isEmpty()) R.string.playground_guessed else R.string.playground_help))
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clip(SquircleShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                for (p in Part.entries) {
                    val on = selected == p.name
                    val c = of(p)
                    Row(
                        Modifier.fillMaxWidth().background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                            .clickable { select(p) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(28.dp).clip(SquircleShape(8.dp)).background(c.shown()).border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(8.dp)))
                        Text(stringResource(p.label), Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                        Text(Formats.Hex.write(c), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(stringResource(R.string.playground_give, stringResource(Part.valueOf(selected).label)), Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), style = MaterialTheme.typography.labelLarge)
            ChipRow(Modifier.padding(vertical = 8.dp)) {
                choices.forEachIndexed { i, c ->
                    val on = of(Part.valueOf(selected)) == c
                    Box(
                        Modifier.size(44.dp).clip(SquircleShape(12.dp)).background(c.shown())
                            .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, SquircleShape(12.dp))
                            .clickable { haptics.click(); assigned = assigned + (selected to i) }
                            .semantics { contentDescription = Formats.Hex.write(c) },
                    )
                }
            }
        }
    }
}

@Composable
private fun c(x: Colour): Color {
    val target = x.shown()
    val v by animateColorAsState(target, LocalMotion.current.glide(), label = "part")
    return v
}

/** A part of the sample screen: tappable, outlined while chosen. */
@Composable
private fun Modifier.part(p: Part, selected: Part, select: (Part) -> Unit): Modifier {
    val ring = MaterialTheme.colorScheme.primary
    return this.then(if (p == selected) Modifier.border(2.dp, ring, SquircleShape(10.dp)) else Modifier).clickable { select(p) }
}

/** A small warning where text fails AA against what it sits on. */
@Composable
private fun BoxScope.Fails(fg: Colour, bg: Colour, large: Boolean = false) {
    val r = Contrast.wcag(fg, bg)
    val need = if (large) 3.0 else 4.5
    if (r >= need) return
    val cc = LocalChromaColors.current
    Row(
        Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).clip(CircleShape).background(cc.fail).padding(horizontal = 6.dp, vertical = 2.dp)
            .semantics { contentDescription = "Contrast ${Contrast.wcagText(r)} fails" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Warning, null, Modifier.size(12.dp), tint = Color.White)
        Text(Contrast.wcagText(r), color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Shop(p: Map<Part, Colour>, sel: Part, select: (Part) -> Unit) {
    val bg = p.getValue(Part.BACKGROUND); val surface = p.getValue(Part.SURFACE); val text = p.getValue(Part.TEXT)
    val primary = p.getValue(Part.PRIMARY); val onPrimary = p.getValue(Part.ON_PRIMARY); val accent = p.getValue(Part.ACCENT)
    Column(Modifier.fillMaxSize().background(c(bg)).part(Part.BACKGROUND, sel, select).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box {
            Text(stringResource(R.string.pg_shop_title), Modifier.part(Part.TEXT, sel, select).padding(4.dp), color = c(text), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
            Fails(text, bg, large = true)
        }
        Box {
            Column(Modifier.fillMaxWidth().clip(SquircleShape(20.dp)).background(c(surface)).border(1.dp, c(text).copy(alpha = 0.14f), SquircleShape(20.dp)).part(Part.SURFACE, sel, select).padding(14.dp)) {
                Box(Modifier.fillMaxWidth().height(110.dp).clip(SquircleShape(14.dp)).background(c(accent)).part(Part.ACCENT, sel, select))
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.pg_shop_item), color = c(text), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.pg_shop_price), color = c(text), style = MaterialTheme.typography.bodyMedium)
            }
            Fails(text, surface)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in 0 until 3) Box(Modifier.weight(1f).height(36.dp).clip(SquircleShape(18.dp)).background(c(if (k == 0) accent else surface)).border(1.dp, c(text).copy(alpha = 0.14f), SquircleShape(18.dp)).part(if (k == 0) Part.ACCENT else Part.SURFACE, sel, select))
        }
        Spacer(Modifier.weight(1f))
        Box {
            Box(Modifier.fillMaxWidth().height(52.dp).clip(SquircleShape(26.dp)).background(c(primary)).part(Part.PRIMARY, sel, select), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.pg_shop_buy), Modifier.part(Part.ON_PRIMARY, sel, select).padding(6.dp), color = c(onPrimary), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            }
            Fails(onPrimary, primary)
        }
    }
}

@Composable
private fun Profile(p: Map<Part, Colour>, sel: Part, select: (Part) -> Unit) {
    val bg = p.getValue(Part.BACKGROUND); val surface = p.getValue(Part.SURFACE); val text = p.getValue(Part.TEXT)
    val primary = p.getValue(Part.PRIMARY); val onPrimary = p.getValue(Part.ON_PRIMARY); val accent = p.getValue(Part.ACCENT)
    Column(Modifier.fillMaxSize().background(c(bg)).part(Part.BACKGROUND, sel, select)) {
        Box {
            Column(Modifier.fillMaxWidth().background(c(primary)).part(Part.PRIMARY, sel, select).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(c(accent)).part(Part.ACCENT, sel, select))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.pg_profile_name), Modifier.part(Part.ON_PRIMARY, sel, select).padding(4.dp), color = c(onPrimary), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            }
            Fails(onPrimary, primary, large = true)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (label in listOf(R.string.pg_profile_row1, R.string.pg_profile_row2, R.string.pg_profile_row3)) {
                Box {
                    Row(Modifier.fillMaxWidth().clip(SquircleShape(14.dp)).background(c(surface)).border(1.dp, c(text).copy(alpha = 0.14f), SquircleShape(14.dp)).part(Part.SURFACE, sel, select).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(c(accent)))
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(label), Modifier.part(Part.TEXT, sel, select), color = c(text), style = MaterialTheme.typography.bodyLarge)
                    }
                    if (label == R.string.pg_profile_row1) Fails(text, surface)
                }
            }
            Box {
                Text(stringResource(R.string.pg_profile_note), Modifier.padding(4.dp), color = c(text), style = MaterialTheme.typography.bodySmall)
                Fails(text, bg)
            }
        }
    }
}
