// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ScaleSheets.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.format.AlphaMode
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.make.Scale
import com.wasimaster.wmchroma.engine.make.Step
import com.wasimaster.wmchroma.engine.measure.Transparent
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.FormatRow
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.rememberChipFocus
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import kotlin.math.abs
import kotlin.math.roundToInt

// The sheets the Scales screen opens, and what it shares with them.

/** Black or white, whichever reads better on [fill]: never less than 4.5:1. */
internal fun scaleInk(fill: Color): Color = if (fill.luminance() > 0.179f) Color.Black else Color.White

/** Whether the window is tall enough for its text to keep one part in view while the rest scrolls. */
@Composable
internal fun roomToPin(): Boolean = LocalRoom.current.height >= 420.dp * LocalDensity.current.fontScale

// ---- which step the colour is ----

/** What is odd about a [scale] whose [base] is pinned to the step at [pin]. */
internal class PinCheck(base: Colour, pin: Int, scale: List<Step>) {
    val step: String = Scale.tailwindNames[pin]

    /** The colour's lightness, and what the step's usually is. */
    val here: Double = base.oklch.c1
    val usual: Double = Scale.usualLightness(pin)

    /** Whether the colour is much lighter than the step usually is (true), much darker (false) or neither (null). */
    val lighter: Boolean? = if (abs(here - usual) > Scale.FAR) here > usual else null

    /** Whether some steps come out the same. */
    val same: Boolean = scale.map { it.colour.toArgb() }.distinct().size < scale.size
}

/** Which step the colour is, as a sheet. */
@Composable
internal fun ScaleStepSheet(base: Colour, scale: List<Step>, pin: Int?, check: PinCheck?, onDismiss: () -> Unit, onPin: (Int?) -> Unit) {
    OptionSheet(stringResource(R.string.sc_pin_which), onDismiss) { ScaleStepOptions(base, scale, pin, check, onPin) }
}

/**
 * Which step the colour is: Auto, or one from a grid of the [scale] as it stands. A choice
 * changes the grid, so it shows the scale being made. Anything odd about it is said in full.
 */
@Composable
internal fun ScaleStepOptions(base: Colour, scale: List<Step>, pin: Int?, check: PinCheck?, onPin: (Int?) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup()) {
            val auto = pin == null
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(SquircleShape(14.dp))
                    .background(if (auto) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .selectable(auto, role = Role.RadioButton) { onPin(null) }.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.sc_pin_auto), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.sc_pin_nearest, Scale.tailwindNames[Scale.nearest(base)]),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (auto) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // By the width they are given, not the window's: on a tablet they share it with the ladder.
                val across = if (maxWidth >= 400.dp * LocalDensity.current.fontScale) 6 else 4
                Column(Modifier.padding(top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    scale.indices.chunked(across).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (i in row) StepCell(scale[i], pin == i, Modifier.weight(1f)) { onPin(i) }
                            repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
        if (check != null) {
            check.lighter?.let { lighter ->
                LabWarning(stringResource(if (lighter) R.string.sc_pin_lighter else R.string.sc_pin_darker, check.step, (check.here * 100).roundToInt(), (check.usual * 100).roundToInt()))
            }
            if (check.same) LabWarning(stringResource(R.string.sc_pin_same))
        }
    }
}

/** One step of the grid, in its own colour. The one that is the base says so, and the chosen one is ticked. */
@Composable
private fun StepCell(s: Step, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val fill by animateColorAsState(s.colour.shown(), LocalMotion.current.glide(), label = "cell")
    val ink = scaleInk(fill.compositeOver(MaterialTheme.colorScheme.surfaceContainerLow))
    val name = stringResource(R.string.sc_pin_step, s.name)
    val baseWord = stringResource(R.string.base)
    val said = if (s.isBase) stringResource(R.string.scale_step_desc_plain, name, baseWord) else name
    val colourSaid = spoken(com.wasimaster.wmchroma.ui.LocalHost.current.prefs, s.colour, nameOf(s.colour))
    val shape = SquircleShape(12.dp)
    Column(
        modifier.heightIn(min = 56.dp).clip(shape).background(fill)
            .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, shape)
            .selectable(on, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = said; stateDescription = colourSaid }
            .padding(4.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(s.name, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = ink)
        if (on) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = ink)
        else if (s.isBase) Text(baseWord, style = MaterialTheme.typography.labelSmall, color = ink)
    }
}

// ---- hue drift ----

/** The most a scale's ends can be turned either way, in degrees. */
private const val MOST_DRIFT = 30f

/** The turn as it is shown: none, or a signed number of degrees. */
@Composable
internal fun driftText(turn: Int): String =
    if (turn == 0) stringResource(R.string.sc_drift_none)
    // Marked as left to right, so the sign stays in front of the number in every language.
    else stringResource(R.string.sc_drift_value, "‎" + (if (turn < 0) "" else "+") + turn)

/** How far the hue drifts, with the scale as it is without drift above [scale], which has it. */
@Composable
internal fun ScaleDriftSheet(base: Colour, scale: List<Step>, pin: Int?, turn: Int, drift: () -> Float, onDismiss: () -> Unit, onDrift: (Float) -> Unit) {
    // In a short window the picture scrolls with the rest, or it would leave the slider no room.
    val pinned = roomToPin()
    OptionSheet(stringResource(R.string.sc_drift), onDismiss, preview = if (pinned) ({ DriftPicture(base, scale, pin) }) else null) {
        ScaleDriftOptions(base, scale, pin, turn, drift, picture = !pinned, onDrift)
    }
}

/** The turn's slider, under the scale before and after it when [picture] is on. */
@Composable
internal fun ScaleDriftOptions(base: Colour, scale: List<Step>, pin: Int?, turn: Int, drift: () -> Float, picture: Boolean, onDrift: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (picture) DriftPicture(base, scale, pin)
        SliderRow(stringResource(R.string.sc_drift_turn), driftText(turn), drift(), -MOST_DRIFT..MOST_DRIFT, onChange = onDrift)
        ToolNote(stringResource(R.string.sc_drift_note))
    }
}

/** The scale without drift above [scale], which has it. */
@Composable
private fun DriftPicture(base: Colour, scale: List<Step>, pin: Int?) {
    val before = remember(base, pin) { Scale.tailwind(base, pin = pin).map { it.colour } }
    // Apart, each under its own name: until there is a turn the two are the same, and touching
    // they would look like one.
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DriftStrip(R.string.sc_drift_before, before)
        DriftStrip(R.string.sc_drift_after, scale.map { it.colour })
    }
}

/** A scale in the drift sheet, under its name. */
@Composable
private fun DriftStrip(name: Int, colours: List<Colour>) {
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(name), Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ColourStrip(colours, Modifier.fillMaxWidth().height(36.dp).clip(SquircleShape(12.dp)))
    }
}

// ---- the transparent version ----

/** The background [ground] names, [own] being the person's own. */
internal fun overGround(ground: String, own: Colour?): Colour = when (ground) {
    "black" -> Colour.Black
    "own" -> own ?: Colour.White
    else -> Colour.White
}

/**
 * The see-through colour that looks like a solid one over a background. The colour starts as the
 * base, or whichever step is [picked]; the two are shown side by side on the background.
 */
@Composable
internal fun ScaleOverSheet(
    base: Colour,
    scale: List<Step>,
    picked: Int?,
    onPick: (Int?) -> Unit,
    ground: String,
    own: Colour?,
    onGround: (String) -> Unit,
    onChoose: () -> Unit,
    onDismiss: () -> Unit,
) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val baseAt = scale.indexOfFirst { it.isBase }
    val at = picked?.takeIf { it in scale.indices } ?: baseAt
    val chosen = scale.getOrNull(at)
    val solid = chosen?.colour ?: base
    val background = overGround(ground, own)
    val t = remember(solid, background) { Transparent.over(solid, background) }
    // In a short window the picture scrolls with the rest, or it would leave them no room.
    val pinned = roomToPin()
    val picture: @Composable () -> Unit = { OverPicture(t) }
    OptionSheet(stringResource(R.string.sc_over), onDismiss, preview = if (pinned) picture else null) {
        if (!pinned) picture()
        val result = Formats.Hex.write(t.result)
        val outcome = when {
            t.colour.alpha >= 1.0 -> stringResource(R.string.sc_over_none)
            t.off > 0 -> stringResource(R.string.sc_over_off, result, t.off)
            t.gap < 0.005 -> stringResource(R.string.sc_over_exact, result)
            else -> stringResource(R.string.sc_over_rounds, result, num(t.gap, 2))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Swatch(t.colour, Modifier.size(48.dp))
            Text(outcome, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
        }
        if (solid.alpha < 0.9995) ToolNote(stringResource(R.string.sc_opaque))
        if (!solid.inGamut(Gamut.SRGB) || !background.inGamut(Gamut.SRGB)) ToolNote(stringResource(R.string.sc_over_wide))

        OverName(stringResource(R.string.sc_over_colour), stringResource(R.string.sc_over_step, chosen?.name ?: stringResource(R.string.base), Formats.Hex.write(t.solid)))
        // Opens with the chosen colour in sight.
        val focus = rememberChipFocus(at)
        ChipRow(Modifier.padding(vertical = 4.dp).selectableGroup(), state = focus.scroll) {
            // A scale that leaves the base out still offers it, first.
            if (baseAt < 0) OverColour(stringResource(R.string.base), base, at < 0, with(focus) { Modifier.chip(-1) }) { haptics.tick(); onPick(null) }
            scale.forEachIndexed { i, s ->
                OverColour(s.name, s.colour, i == at, with(focus) { Modifier.chip(i) }) { haptics.tick(); onPick(i) }
            }
        }

        OverName(stringResource(R.string.sc_ground), Formats.Hex.write(t.background))
        ChipRow(Modifier.padding(vertical = 4.dp)) {
            for ((id, label) in listOf("white" to R.string.sc_over_white, "black" to R.string.sc_over_black)) {
                val on = ground == id
                FilterChip(
                    on, { haptics.tick(); onGround(id) }, label = { Text(stringResource(label)) },
                    leadingIcon = if (on) ({ Icon(Icons.Outlined.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                )
            }
            if (own == null) FilterChip(false, { haptics.click(); onChoose() }, label = { Text(stringResource(R.string.sc_over_other)) })
            else {
                val on = ground == "own"
                val hex = Formats.Hex.write(own)
                val said = stringResource(if (on) R.string.sc_over_own_change else R.string.sc_over_own, hex)
                FilterChip(
                    on, { haptics.click(); if (on) onChoose() else onGround("own") },
                    label = { Text(stringResource(R.string.sc_over_own, hex)) },
                    modifier = Modifier.semantics { contentDescription = said },
                    leadingIcon = { Box(Modifier.size(FilterChipDefaults.IconSize).clip(CircleShape).background(own.shown()).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)) },
                    // Once it is the background, another tap changes it.
                    trailingIcon = if (on) ({ Icon(Icons.Outlined.Edit, null, Modifier.size(FilterChipDefaults.IconSize)) }) else null,
                )
            }
        }

        val options = formatOptions(host.prefs).copy(alpha = AlphaMode.ALWAYS)
        FormatRow(stringResource(R.string.sc_over_hex), Formats.Hex.write(t.colour, options))
        FormatRow(stringResource(R.string.sc_over_rgba), Formats.Rgb.write(t.colour, options.copy(legacy = true)))
    }
}

/** The solid colour and the transparent one on the background, named under them. */
@Composable
private fun OverPicture(t: Transparent) {
    val prefs = LocalHost.current.prefs
    val said = stringResource(R.string.sc_over_picture, spoken(prefs, t.solid, nameOf(t.solid)), spoken(prefs, t.background, nameOf(t.background)))
    val round = SquircleShape(18.dp)
    // The two touch, so any difference between them would show as an edge.
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(round).background(t.background.shown())
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, round).padding(16.dp).clearAndSetSemantics { contentDescription = said },
    ) {
        Box(Modifier.weight(1f).height(72.dp).background(t.solid.shown()))
        Box(Modifier.weight(1f).height(72.dp).background(t.colour.shown()))
    }
    Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.sc_over_solid), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Text(stringResource(R.string.sc_over_clear, "${num(t.colour.alpha * 100, 1)}%"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
    }
}

/** What the row of choices under it sets, and what it is set to. */
@Composable
private fun OverName(name: String, shown: String) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge)
        Text(shown, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.primary)
    }
}

/** One colour the transparent version can be made of, ticked and ringed when it is the one. */
@Composable
private fun OverColour(name: String, colour: Colour, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val said = stringResource(R.string.scale_step_desc_plain, name, spoken(LocalHost.current.prefs, colour, nameOf(colour)))
    val fill by animateColorAsState(colour.shown(), LocalMotion.current.glide(), label = "over")
    val shape = SquircleShape(12.dp)
    Box(
        modifier.size(48.dp).clip(shape).background(fill)
            .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .selectable(on, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp), tint = scaleInk(fill.compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)))
    }
}
