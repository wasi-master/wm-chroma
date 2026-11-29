// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ScaleScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightSwatch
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
import com.wasimaster.wmchroma.res.stringResource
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
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.Corners
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.format.AlphaMode
import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.make.UiScale
import com.wasimaster.wmchroma.engine.make.UiUse
import com.wasimaster.wmchroma.engine.measure.Transparent
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.FormatRow
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import kotlin.math.abs
import kotlin.math.roundToInt

/** What each of the twelve steps is for, in the order of [UiUse]. */
private val UI_USES = listOf(
    R.string.sc_ui_app, R.string.sc_ui_subtle, R.string.sc_ui_component, R.string.sc_ui_hover, R.string.sc_ui_active,
    R.string.sc_ui_border_subtle, R.string.sc_ui_border, R.string.sc_ui_border_strong,
    R.string.sc_ui_solid, R.string.sc_ui_solid_hover, R.string.sc_ui_text_low, R.string.sc_ui_text_high,
)

/** The ratio [use] is promised at least, for the steps that are promised one. */
private fun targetOf(use: UiUse): Double = when (use) {
    UiUse.HIGH_TEXT -> UiScale.HIGH_TEXT
    UiUse.LOW_TEXT -> UiScale.LOW_TEXT
    else -> UiScale.STRONG_BORDER
}

/**
 * Ramps built from the editor's colour: a Tailwind-style 50 to 950 scale that keeps the hue in
 * OKLCH (or lets it drift), with the colour at its nearest step or one chosen for it; twelve
 * steps named by their job; tints, shades and tones; and the steps that reach set contrast
 * ratios on white or black. Under them, the see-through colour that looks like any of the steps.
 */
@Composable
fun ScaleScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val base = host.lab.base
    var kind by rememberSaveable { mutableStateOf("tailwind") }
    var steps by rememberSaveable { mutableFloatStateOf(6f) }
    var onDark by rememberSaveable { mutableStateOf(false) }
    var pin by rememberSaveable { mutableStateOf<Int?>(null) }
    var drift by rememberSaveable { mutableFloatStateOf(0f) }
    var uiDark by rememberSaveable { mutableStateOf(false) }
    val n = steps.toInt()
    val turn = wholeTurn(drift)
    val ui = remember(base, kind, uiDark) { if (kind == "ui") UiScale.of(base, uiDark) else null }
    val uiNames = UI_USES.mapIndexed { i, use -> stringResource(R.string.sc_ui_step, i + 1, stringResource(use)) }
    val scale: List<Step> = remember(base, kind, n, onDark, pin, turn, ui, uiNames) {
        when (kind) {
            "ui" -> ui?.steps.orEmpty().mapIndexed { i, c -> Step(uiNames[i], c, ui?.baseUsed == true && i == UiUse.SOLID.ordinal) }
            "tints" -> Scale.tints(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "shades" -> Scale.shades(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "tones" -> Scale.tones(base, n).mapIndexed { i, c -> Step("${i * 100 / n}%", c, i == 0) }
            "contrast" -> Scale.byContrast(base, if (onDark) Colour.Black else Colour.White, listOf(1.5, 2.0, 3.0, 4.5, 7.0, 10.0, 14.0))
            else -> Scale.tailwind(base, pin = pin, drift = turn.toDouble())
        }
    }
    val saved = stringResource(R.string.scale_saved)
    val added = stringResource(R.string.added_to_tray)
    val title = stringResource(R.string.scale_title, Formats.Hex.write(base))
    val kinds = listOf("tailwind" to R.string.scale_tailwind, "ui" to R.string.sc_ui, "tints" to R.string.scale_tints, "shades" to R.string.scale_shades, "tones" to R.string.scale_tones, "contrast" to R.string.scale_contrast)
    LabScaffold(stringResource(R.string.tool_scale), onBack, guide = SCALE_GUIDE, tour = SCALE_TOUR, base = true) {
        Column(Modifier.fillMaxSize()) {
            SecondaryScrollableTabRow(kinds.indexOfFirst { it.first == kind }.coerceAtLeast(0), Modifier.coachTarget("scale-kinds"), edgePadding = 12.dp) {
                for ((id, label) in kinds) Tab(kind == id, { haptics.tick(); kind = id }, text = { Text(stringResource(label)) })
            }
        // On a tablet the steps stop at a width that still reads as one list.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) { Column {
            when (kind) {
                "tailwind" -> TailwindControls(base, scale, pin, { haptics.tick(); pin = it }, turn, drift) { if (wholeTurn(it) != turn) haptics.detent(); drift = it }
                "ui" -> {
                    ToolNote(stringResource(R.string.sc_ui_note))
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!uiDark, { haptics.tick(); uiDark = false }, label = { Text(stringResource(R.string.sc_ui_light)) })
                        FilterChip(uiDark, { haptics.tick(); uiDark = true }, label = { Text(stringResource(R.string.sc_ui_dark)) })
                    }
                    if (base.alpha < 0.9995) ToolNote(stringResource(R.string.sc_opaque))
                    if (ui != null && !ui.baseUsed) LabWarning(stringResource(R.string.sc_ui_not_base, Contrast.wcagText(UiScale.STRONG_BORDER)))
                }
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
                scale.forEachIndexed { i, s -> StepRow(s, if (kind == "contrast") (if (onDark) Colour.Black else Colour.White) else null, ui?.let { promise(it, i) }) }
            }
            if (ui != null) {
                val label = if (ui.label == Colour.White) R.string.sc_ui_label_white else R.string.sc_ui_label_black
                ToolNote(stringResource(label, Contrast.wcagText(ui.labelContrast)))
            }
            Row(Modifier.fillMaxWidth().coachTarget("scale-save").padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    haptics.confirm()
                    host.write { host.store.createPalette(title, scale.map { it.colour }, names = scale.map { it.name }, kind = Kind.SCALE) }
                    host.say(saved)
                }, shape = Corners.pill) { Text(stringResource(R.string.save_as_palette)) }
                com.wasimaster.wmchroma.ui.common.TrayButton({ scale.map { it.colour } }, names = { scale.map { it.name } }) { click ->
                    OutlinedButton(onClick = click, shape = Corners.pill) { Text(stringResource(R.string.add_all_to_tray)) }
                }
            }
            TransparentPanel(base, scale, kind)
        } } }
        }
    }
}

/** What the [i]th of [ui]'s steps reaches and on what, or null when nothing is promised of it. */
@Composable
private fun promise(ui: UiScale, i: Int): String? {
    val use = UiUse.entries.getOrNull(i) ?: return null
    val worst = remember(ui, use) { ui.worst(use) } ?: return null
    return stringResource(R.string.sc_ui_promise, Contrast.wcagText(worst), ui.groundsFor(use).size, Contrast.wcagText(targetOf(use)))
}

/** The most a scale's ends can be turned either way, in degrees. */
private const val DRIFT = 30f

/** The slider's turn in whole degrees. It settles at none near the middle, so none is easy to find. */
private fun wholeTurn(v: Float): Int = v.roundToInt().let { if (abs(it) <= 1) 0 else it }

/** Which step the colour is, with what to know when it sits far from that step's lightness, and the hue's drift. */
@Composable
private fun TailwindControls(base: Colour, scale: List<Step>, pin: Int?, onPin: (Int?) -> Unit, turn: Int, drift: Float, onDrift: (Float) -> Unit) {
    val step = pin?.let { Scale.tailwindNames[it] }
    ToolNote(if (step == null) stringResource(R.string.scale_note_tailwind) else stringResource(R.string.sc_pin_note, step))
    Text(stringResource(R.string.sc_pin), Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), style = MaterialTheme.typography.labelLarge)
    ChipRow(Modifier.padding(vertical = 4.dp)) {
        val auto = stringResource(R.string.sc_pin_auto_said)
        FilterChip(pin == null, { onPin(null) }, label = { Text(stringResource(R.string.sc_pin_auto)) }, modifier = Modifier.semantics { contentDescription = auto })
        Scale.tailwindNames.forEachIndexed { i, name ->
            val said = stringResource(R.string.sc_pin_said, name)
            FilterChip(pin == i, { onPin(i) }, label = { Text(name) }, modifier = Modifier.semantics { contentDescription = said })
        }
    }
    if (pin != null && step != null) {
        val here = base.oklch.c1
        val usual = Scale.usualLightness(pin)
        if (abs(here - usual) > Scale.FAR) {
            LabWarning(stringResource(if (here > usual) R.string.sc_pin_lighter else R.string.sc_pin_darker, step, (here * 100).roundToInt(), (usual * 100).roundToInt()))
        }
        val same = remember(scale) { scale.map { it.colour.toArgb() }.distinct().size < scale.size }
        if (same) LabWarning(stringResource(R.string.sc_pin_same))
    }
    // The slider says its name and the turn; left alone it would read a percentage.
    val name = stringResource(R.string.sc_drift)
    val degrees = if (turn == 0) "0" else (if (turn < 0) "" else "+") + turn
    val state = stringResource(R.string.sc_drift_said, degrees)
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.sc_drift_value, degrees), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
    }
    Slider(drift, onDrift, Modifier.padding(horizontal = 16.dp).semantics { contentDescription = name; stateDescription = state }, valueRange = -DRIFT..DRIFT)
    ToolNote(stringResource(R.string.sc_drift_note))
}

/** A line of warning under a tool's controls, marked by its icon as well as its colour. */
@Composable
internal fun LabWarning(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.Warning, null, Modifier.size(20.dp), tint = LocalChromaColors.current.warn)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * The see-through colour that looks like one of the steps over a background. It starts on the
 * base, or on whichever step is chosen here, and shows the two side by side on the background.
 */
@Composable
private fun TransparentPanel(base: Colour, scale: List<Step>, kind: String) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var picked by rememberSaveable(kind) { mutableStateOf<Int?>(null) }
    var ground by rememberSaveable { mutableStateOf("white") }
    var ownText by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    val own = remember(ownText) { ownText?.let { ColourText.decode(it) } }
    val at = picked?.takeIf { it in scale.indices } ?: scale.indexOfFirst { it.isBase }
    val chosen = scale.getOrNull(at)
    val solid = chosen?.colour ?: base
    val background = when (ground) {
        "black" -> Colour.Black
        "own" -> own ?: Colour.White
        else -> Colour.White
    }
    val t = remember(solid, background) { Transparent.over(solid, background) }
    fun use(c: Colour) { ownText = ColourText.encode(c.copy(alpha = 1.0)); ground = "own" }

    ToolHeading(R.string.sc_over)
    ToolNote(stringResource(R.string.sc_over_note))
    ChipRow(Modifier.padding(vertical = 4.dp).selectableGroup()) {
        scale.forEachIndexed { i, s ->
            val on = i == at
            val said = stringResource(R.string.scale_step_desc_plain, s.name, spoken(host.prefs, s.colour, nameOf(s.colour)))
            val fill by animateColorAsState(s.colour.shown(), LocalMotion.current.glide(), label = "over")
            Box(
                Modifier.size(48.dp).clip(SquircleShape(12.dp)).background(fill)
                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, SquircleShape(12.dp))
                    .selectable(on, role = Role.RadioButton) { haptics.tick(); picked = i }
                    .semantics { contentDescription = said },
            )
        }
    }
    Text(
        stringResource(R.string.sc_over_step, chosen?.name ?: stringResource(R.string.base), Formats.Hex.write(t.solid)),
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
    )
    ChipRow(Modifier.padding(vertical = 4.dp)) {
        FilterChip(ground == "white", { haptics.tick(); ground = "white" }, label = { Text(stringResource(R.string.sc_over_white)) })
        FilterChip(ground == "black", { haptics.tick(); ground = "black" }, label = { Text(stringResource(R.string.sc_over_black)) })
        if (own == null) FilterChip(false, { haptics.click(); choosing = true }, label = { Text(stringResource(R.string.sc_over_other)) })
        else {
            val hex = Formats.Hex.write(own)
            val said = stringResource(if (ground == "own") R.string.sc_over_own_change else R.string.sc_over_own, hex)
            FilterChip(
                ground == "own", { haptics.click(); if (ground == "own") choosing = true else ground = "own" },
                label = { Text(stringResource(R.string.sc_over_own, hex)) },
                modifier = Modifier.semantics { contentDescription = said },
                leadingIcon = { Box(Modifier.size(FilterChipDefaults.IconSize).clip(CircleShape).background(own.shown()).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)) },
            )
        }
    }
    // The two touch, so any difference between them would show as an edge.
    val opacity = "${num(t.colour.alpha * 100, 1)}%"
    val picture = stringResource(R.string.sc_over_picture, spoken(host.prefs, t.solid, nameOf(t.solid)), spoken(host.prefs, t.background, nameOf(t.background)))
    val round = SquircleShape(18.dp)
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(round).background(t.background.shown())
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, round).padding(16.dp).clearAndSetSemantics { contentDescription = picture },
    ) {
        Box(Modifier.weight(1f).height(72.dp).background(t.solid.shown()))
        Box(Modifier.weight(1f).height(72.dp).background(t.colour.shown()))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.sc_over_solid), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Text(stringResource(R.string.sc_over_clear, opacity), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
    }
    val result = Formats.Hex.write(t.result)
    val outcome = when {
        t.colour.alpha >= 1.0 -> stringResource(R.string.sc_over_none)
        t.off > 0 -> stringResource(R.string.sc_over_off, result, t.off)
        t.gap < 0.005 -> stringResource(R.string.sc_over_exact, result)
        else -> stringResource(R.string.sc_over_rounds, result, num(t.gap, 2))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Swatch(t.colour, Modifier.size(48.dp))
        Text(outcome, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    }
    if (solid.alpha < 0.9995) ToolNote(stringResource(R.string.sc_opaque))
    if (!solid.inGamut(Gamut.SRGB) || !background.inGamut(Gamut.SRGB)) ToolNote(stringResource(R.string.sc_over_wide))
    val options = formatOptions(host.prefs).copy(alpha = AlphaMode.ALWAYS)
    FormatRow(stringResource(R.string.sc_over_hex), Formats.Hex.write(t.colour, options))
    FormatRow(stringResource(R.string.sc_over_rgba), Formats.Rgb.write(t.colour, options.copy(legacy = true)))

    if (choosing) ColourChooser(stringResource(R.string.sc_over_choose), background, "scale-over", { choosing = false }) { use(it) }
    CollectedEffect("scale-over") { _, c -> use(c) }
}

@Composable
private fun StepRow(s: Step, against: Colour?, note: String? = null) {
    val host = LocalHost.current
    val fill by animateColorAsState(s.colour.shown(), LocalMotion.current.glide(), label = "step")
    val ink = contentOn(fill)
    val hex = Formats.Hex.write(s.colour)
    val right = if (against != null) Contrast.wcagText(Contrast.wcag(s.colour, against)) else hex
    val said = spoken(host.prefs, s.colour, nameOf(s.colour))
    // On the Contrast tab the ratio is the point of the row, so it is said too.
    val desc = when {
        against != null -> stringResource(R.string.scale_step_desc, s.name, said, right)
        note != null -> stringResource(R.string.sc_step_said, s.name, said, note)
        else -> stringResource(R.string.scale_step_desc_plain, s.name, said)
    }
    val baseWord = stringResource(R.string.base)
    val spot = rememberFlightSpot()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).flightSwatch(spot, 0.dp).flightPress(spot, s.colour).background(fill).clickable(onClickLabel = stringResource(R.string.open_details)) { host.openDetail(s.colour) }.padding(horizontal = 16.dp)
            .semantics { contentDescription = desc; if (s.isBase) stateDescription = baseWord },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp, top = if (note != null) 6.dp else 0.dp, bottom = if (note != null) 6.dp else 0.dp)) {
            Text(s.name, style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (s.isBase) FontWeight.Bold else FontWeight.Medium, fontFeatureSettings = "tnum"), color = ink)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = ink)
        }
        if (s.isBase) Text(stringResource(R.string.base), Modifier.padding(end = 12.dp), style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = 0.8f))
        Text(right, Modifier.flightLabel(spot, right, ink), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = ink)
    }
}
