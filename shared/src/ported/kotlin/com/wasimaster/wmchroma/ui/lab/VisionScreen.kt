// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/VisionScreen.kt by shared/tools/port_ui.py. Do not edit.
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.FilledTonalButton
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
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import com.wasimaster.wmchroma.compat.LocalContext
import com.wasimaster.wmchroma.shell.PhoneFilter
import com.wasimaster.wmchroma.shell.SecureSettings
import com.wasimaster.wmchroma.system.FilterNote
import com.wasimaster.wmchroma.ui.common.openSystemSettings
import com.wasimaster.wmchroma.ui.common.rememberShellReady
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Sight
import com.wasimaster.wmchroma.engine.vision.Vision
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.kit.Corners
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
 * typical vision, and a warning for each pair that becomes hard to tell apart. All types puts
 * every kind on one screen, and Fix clashes offers small changes that keep the colours apart.
 */
@Composable
fun VisionScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    var kind by rememberSaveable { mutableStateOf(Kind.DEUTAN.id) }
    var severity by rememberSaveable { mutableFloatStateOf(1f) }
    // All types sits beside the kind, which stays chosen for when it is turned off again.
    var all by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var fixing by remember { mutableStateOf(false) }
    val k = Kind.of(kind)
    // The preview and the warnings both go by this, so they always agree.
    val sight = Sight.of(k, severity.toDouble())
    val colours = host.lab.set.toList()
    val clashes = remember(colours, sight) { Vision.confusable(colours, sight.kind, severity = sight.severity) }
    val rows = remember(colours, severity, all) { if (all) seenRows(colours, severity.toDouble()) else emptyList() }
    val clashing = rows.any { it.clashes.isNotEmpty() }
    val cc = LocalChromaColors.current
    LabScaffold(stringResource(R.string.tool_vision), onBack, guide = VISION_GUIDE, tour = VISION_TOUR, set = true) {
        val controls: @Composable () -> Unit = {
            // All four kinds at once, two by two, so none hides off the edge, then the four together.
            val kinds = BLINDNESS
            Column(Modifier.padding(horizontal = 16.dp).coachTarget("vision-kinds"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in kinds.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (v in row) FilterChip(!all && kind == v.id, { haptics.tick(); all = false; kind = v.id }, label = { Text(visionName(v), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }, modifier = Modifier.weight(1f))
                }
                FilterChip(all, { haptics.tick(); all = true }, label = { Text(stringResource(R.string.vis_all)) }, modifier = Modifier.fillMaxWidth())
            }
            ToolNote(stringResource(R.string.vision_note))
            if (all || k != Kind.ACHROMA) Column(Modifier.coachTarget("vision-severity")) {
                val severityName = stringResource(R.string.vis_severity)
                // The slider says the severity itself; left alone it would read a bare percentage.
                val severitySaid = stringResource(R.string.severity_n, (severity * 100).toInt())
                Text(severitySaid, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
                Slider(severity, { severity = it }, Modifier.padding(horizontal = 16.dp).semantics { contentDescription = severityName; stateDescription = severitySaid }, valueRange = 0.1f..1f)
                if (all) ToolNote(stringResource(R.string.vis_all_severity))
            }
        }
        val fix: @Composable () -> Unit = {
            FilledTonalButton(onClick = { haptics.click(); fixing = true }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), shape = Corners.pill) { Text(stringResource(R.string.vis_fix)) }
        }
        val bands: @Composable () -> Unit = {
            if (all) Column(Modifier.padding(bottom = 8.dp)) {
                if (colours.isEmpty()) EmptyNote(stringResource(R.string.contrast_need_two))
                AllTypes(colours, rows) { haptics.click(); editing = it }
                ToolNote(stringResource(if (clashing) R.string.vis_all_help else R.string.vis_all_clear))
                if (clashing) { ToolNote(stringResource(R.string.vision_clash_help)); fix() }
            } else {
            // Each band of colours is read as the colours it shows, as seen.
            val seen = colours.map { Vision.simulate(it, sight) }
            Column(Modifier.coachTarget("vision-typical")) {
                ToolHeading(R.string.vision_typical)
                Bands(colours.map { it.mapped(Gamut.SRGB).toCompose() }, colours.map { spoken(host.prefs, it, nameOf(it)) }.joinToString(", "))
            }
            Column(Modifier.coachTarget("vision-seen")) {
                ToolHeading(R.string.vision_as_seen)
                Bands(seen.map { it.toCompose() }, seen.map { spoken(host.prefs, it, nameOf(it)) }.joinToString(", "))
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
                        Text(stringResource(R.string.vision_pair, spoken(host.prefs, colours[i], nameOf(colours[i])), spoken(host.prefs, colours[j], nameOf(colours[j]))), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                ToolNote(stringResource(R.string.vision_clash_help))
                fix()
            }
            }
            }
        }
        val everywhere: @Composable () -> Unit = {
            val on = host.prefs[S.vision] == kind
            Row(
                Modifier.fillMaxWidth().coachTarget("vision-everywhere").toggleable(on, role = Role.Switch) { host.prefs[S.vision] = if (it) kind else "none"; haptics.click() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.vision_everywhere), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.vision_everywhere_sum), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(on, onCheckedChange = null)
            }
            PhoneRow(kind)
        }
        // With room beside them, the kind and its settings sit on one side and what they show on the other.
        if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
            com.wasimaster.wmchroma.ui.common.SidePanes(main = {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) { controls(); if (!all) everywhere() }
            }) {
                bands()
                Spacer(Modifier.height(24.dp))
            }
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp, top = 8.dp)) {
            com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) { Column { controls(); bands(); if (!all) everywhere() } }
        }
    }
    // The key is the set bar's own, so a colour captured for this slot comes back through it.
    editing?.let { i ->
        ColourChooser(stringResource(R.string.lab_set_change), colours.getOrNull(i) ?: host.lab.base, "lab-set-$i", { editing = null }) { host.lab.replace(i, it) }
    }
    if (fixing && colours.size >= 2) FixClashesSheet(colours, severity.toDouble(), if (all) BLINDNESS else listOf(k)) { fixing = false }
}

@Composable
private fun Bands(colours: List<androidx.compose.ui.graphics.Color>, said: String) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    if (colours.isEmpty()) { EmptyNote(stringResource(R.string.contrast_need_two)); return }
    Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(64.dp).clip(SquircleShape(16.dp)).border(1.dp, outline, SquircleShape(16.dp)).clearAndSetSemantics { contentDescription = said }) {
        for (c in colours) Box(Modifier.weight(1f).height(64.dp).background(c))
    }
}

/**
 * The same simulation over every app, through Android's own display daltonizer. Needs Shizuku,
 * root, or the secure-settings grant; without one the row says so and opens the System page.
 */
@Composable
private fun PhoneRow(kind: String) {
    val host = LocalHost.current
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val ready = rememberShellReady() || SecureSettings.direct(context)
    val showing by PhoneFilter.showing.collectAsState()
    LaunchedEffect(Unit) { PhoneFilter.current(context) }
    var busy by remember { mutableStateOf(false) }
    val failed = stringResource(R.string.system_failed)
    val setUp = stringResource(R.string.vision_phone_setup)
    fun turn(on: Boolean) {
        haptics.click()
        busy = true
        scope.launch {
            // One simulation at a time: the in-app preview on top of the phone's would double it.
            if (on) host.prefs[S.vision] = "none"
            val ok = if (on) PhoneFilter.set(context, kind) else PhoneFilter.off(context)
            FilterNote.sync(context)
            busy = false
            if (!ok) host.say(failed)
        }
    }
    // Until it can be turned on, the row is a way to the System page rather than a switch.
    Row(
        Modifier.fillMaxWidth().coachTarget("vision-phone")
            .then(if (ready) Modifier.toggleable(showing == kind, enabled = !busy, role = Role.Switch) { turn(it) } else Modifier.clickable(role = Role.Button, onClickLabel = setUp) { openSystemSettings() })
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.vision_phone), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(if (ready) R.string.vision_phone_sum else R.string.vision_phone_need),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(showing == kind, onCheckedChange = null, enabled = !busy, modifier = if (ready) Modifier else Modifier.clearAndSetSemantics {})
    }
}

