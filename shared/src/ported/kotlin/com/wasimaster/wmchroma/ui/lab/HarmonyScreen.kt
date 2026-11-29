// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/HarmonyScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.toRadians
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import com.wasimaster.wmchroma.ui.common.coachTarget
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import com.wasimaster.wmchroma.ui.common.LocalOpen
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.NestedMenu
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Adjust
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Inventory2
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LibraryAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Preview
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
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
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import kotlin.math.cos
import kotlin.math.sin
import com.wasimaster.wmchroma.ui.kit.Corners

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
 * The Lab's base colour and the colours a rule puts beside it, on an OKLCH wheel where equal
 * angles look equally far apart. Each result can become the base, go to Pick, the tray or a
 * palette, or be tried in the playground and the theme builder with the rest.
 */
@Composable
fun HarmonyScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val open = LocalOpen.current
    val base = host.lab.base
    var rule by rememberSaveable { mutableStateOf(Rule.TRIADIC.id) }
    var saving by remember { mutableStateOf(false) }
    val colours = remember(base, rule) { Harmony.of(base, Rule.of(rule)) }
    val added = stringResource(R.string.added_to_tray)
    var trying by remember { mutableStateOf(false) }
    fun tryIn(route: String) { host.lab.replaceAll(colours, host.context.getString(R.string.from_harmony), handoff = true); open(tryRoute(route)) }
    val menu = listOf(
        MenuEntry.Item(stringResource(R.string.try_in_more), Icons.Outlined.Preview) { trying = true },
        MenuEntry.Item(stringResource(R.string.lab_use_set), Icons.Outlined.Science) { host.lab.replaceAll(colours, host.context.getString(R.string.from_harmony)); host.say(host.context.getString(R.string.lab_set_loaded)) },
        MenuEntry.Divider,
        com.wasimaster.wmchroma.ui.common.trayMenu({ colours }, after = { haptics.confirm() }),
        MenuEntry.Item(stringResource(R.string.save_as_palette), Icons.Outlined.LibraryAdd) { saving = true },
    )
    val rules = Rule.entries
    LabScaffold(stringResource(R.string.tool_harmony), onBack, guide = HARMONY_GUIDE, tour = HARMONY_TOUR, base = true, menu = menu) {
        Column(Modifier.fillMaxSize()) {
            SecondaryScrollableTabRow(rules.indexOfFirst { it.id == rule }.coerceAtLeast(0), Modifier.coachTarget("harmony-tabs"), edgePadding = 12.dp) {
                for (r in rules) Tab(rule == r.id, { haptics.tick(); rule = r.id }, text = { Text(ruleName(r)) })
            }
            val baseIndex = if (Rule.of(rule) != Rule.MONOCHROMATIC) 0 else -1
            // The wheel in words: the rule, then each colour and the hue it sits at.
            val dotsSaid = colours.map { c -> stringResource(R.string.harmony_wheel_dot, spoken(host.prefs, c, nameOf(c)), c.oklch.hueOr(0.0).roundToInt()) }.joinToString(", ")
            val wheelSaid = stringResource(R.string.harmony_wheel_desc, ruleName(Rule.of(rule)), dotsSaid)
            val details: @Composable () -> Unit = {
                ToolNote(stringResource(R.string.harmony_reading))
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    colours.forEachIndexed { i, c -> HarmonyRow(c, isBase = i == 0 && Rule.of(rule) != Rule.MONOCHROMATIC) }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { trying = true; haptics.click() }, shape = Corners.pill) {
                        Icon(Icons.Outlined.Preview, null, Modifier.size(18.dp)); Text(stringResource(R.string.try_short), Modifier.padding(start = 6.dp))
                    }
                }
            }
            // With room beside it, the wheel fills the height on one side and the colours list beside it.
            if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
                com.wasimaster.wmchroma.ui.common.SidePanes(Modifier.weight(1f), main = {
                    Wheel(colours, baseIndex, wheelSaid, Modifier.align(Alignment.Center).padding(24.dp).aspectRatio(1f).coachTarget("harmony-wheel"))
                }) {
                    Spacer(Modifier.height(8.dp))
                    details()
                    Spacer(Modifier.height(24.dp))
                }
            } else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                // Upright on a tablet the wheel stops growing, leaving the colours in view under it.
                Wheel(colours, baseIndex, wheelSaid, Modifier.align(Alignment.CenterHorizontally).widthIn(max = 520.dp).padding(horizontal = 48.dp, vertical = 16.dp).fillMaxWidth().aspectRatio(1f).coachTarget("harmony-wheel"))
                com.wasimaster.wmchroma.ui.common.Centred { Column { details() } }
            }
        }
    }
    if (saving) SaveToPaletteDialog(colours) { saving = false }
    if (trying) TrySheet(colours, onDismiss = { trying = false }) { tryIn(it) }
}

@Composable
private fun HarmonyRow(c: Colour, isBase: Boolean) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var menu by remember { mutableStateOf(false) }
    val fill by animateColorAsState(c.shown(), LocalMotion.current.glide(), label = "harmony")
    val ink = contentOn(fill)
    val hex = Formats.Hex.write(c)
    val inPick = stringResource(R.string.sent_to_pick)
    val said = spoken(host.prefs, c, nameOf(c))
    val baseWord = stringResource(R.string.base)
    val spot = rememberFlightSpot()
    Row(
        Modifier.fillMaxWidth().height(56.dp).flightSwatch(spot, 14.dp).flightPress(spot, c).clip(SquircleShape(14.dp)).background(fill)
            .clickable(onClickLabel = stringResource(R.string.open_details)) { haptics.click(); host.openDetail(c) }.padding(start = 16.dp)
            .semantics { contentDescription = said; if (isBase) stateDescription = baseWord },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Text(hex, Modifier.flightLabel(spot, hex, ink), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = ink)
        }
        if (isBase) Text(stringResource(R.string.base), Modifier.padding(end = 4.dp), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.8f))
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more), tint = ink) }
            NestedMenu(menu, { menu = false }, listOfNotNull(
                if (!isBase) MenuEntry.Item(stringResource(R.string.lab_set_make_base), Icons.Outlined.Adjust) { host.lab.changeBase(c) } else null,
                MenuEntry.Item(stringResource(R.string.tray_use), Icons.Outlined.Colorize) { host.session.commit(c); host.remember(c, Source.TOOL); host.say(inPick) },
                com.wasimaster.wmchroma.ui.common.trayMenu({ listOf(c) }, label = stringResource(R.string.add_to_tray_short)),
                MenuEntry.Item(stringResource(R.string.copy), Icons.Outlined.ContentCopy) { host.copy(hex) },
            ))
        }
    }
}

/**
 * A hue ring with a dot per colour and spokes from the centre, so the rule's shape shows. Hue
 * is the angle, chroma the distance from the grey centre; the base colour's dot is ringed.
 */
@Composable
private fun Wheel(colours: List<Colour>, baseIndex: Int, said: String, modifier: Modifier) {
    // A sweep runs clockwise on screen while hues here run counter-clockwise, so the stops go backwards.
    val ring = remember {
        (0..36).map { Colour(Space.OKLCH, 0.72, 0.13, (360.0 - it * 10.0) % 360.0).toCompose() }
    }
    val grey = remember { Colour(Space.OKLCH, 0.72, 0.0, 0.0).toCompose() }
    val dots = colours.map { it.shown() }
    val hues = colours.map { it.oklch.hueOr(0.0) }
    val chromas = colours.map { it.oklch.c2 }
    val outline = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface
    val ink = MaterialTheme.colorScheme.onSurface
    Box(modifier.semantics { contentDescription = said }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val r = size.minDimension / 2
            val ringW = r * 0.14f
            drawCircle(Brush.sweepGradient(ring, center), r - ringW / 2, center, style = Stroke(ringW))
            // The whole wheel inside the ring, dimmed so the harmony's spokes stand out on it:
            // grey at the middle, most vivid at the edge, as the dots sit by their chroma.
            val inner = r - ringW * 1.2f
            drawCircle(Brush.sweepGradient(ring, center), inner, center)
            drawCircle(Brush.radialGradient(listOf(grey, grey.copy(alpha = 0f)), center, inner), inner, center)
            drawCircle(surface.copy(alpha = 0.5f), inner, center)
            for (i in dots.indices) {
                // Screen angle: hue 0 to the right, counter-clockwise as on a printed wheel.
                val a = toRadians(-hues[i])
                val reach = (r - ringW * 1.6f) * (0.35f + (chromas[i] / 0.37).toFloat().coerceIn(0f, 1f) * 0.65f)
                val p = Offset(center.x + (cos(a) * reach).toFloat(), center.y + (sin(a) * reach).toFloat())
                drawLine(outline, center, p, strokeWidth = 2.dp.toPx())
                if (i == baseIndex) drawCircle(ink, 19.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                drawCircle(surface, 15.dp.toPx(), p)
                drawCircle(dots[i], 12.dp.toPx(), p)
            }
            drawCircle(outline, 4.dp.toPx(), center)
        }
    }
}
