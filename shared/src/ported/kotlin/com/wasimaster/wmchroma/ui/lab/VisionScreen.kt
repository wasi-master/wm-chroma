// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/VisionScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.Button
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import kotlin.math.roundToInt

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

/** [visionName] without the medical word, for tabs, chips and the names beside the stage's rows. */
@Composable
internal fun visionShort(k: Kind): String = stringResource(
    when (k) {
        Kind.NONE -> R.string.c_vision_none
        Kind.PROTAN -> R.string.vis_red
        Kind.DEUTAN -> R.string.vis_green
        Kind.TRITAN -> R.string.vis_blue
        Kind.ACHROMA -> R.string.c_vision_achroma
    },
)

/**
 * A palette as most people see it, above the same colours as people with each kind of
 * colour-vision deficiency see them, and how many pairs look alike. It opens on All types: a
 * palette can be clear for one kind and not for another, so one kind alone can say all is well
 * when it is not. Fix clashes offers small changes that keep the colours apart.
 */
@Composable
fun VisionScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    var kind by rememberSaveable { mutableStateOf(Kind.DEUTAN.id) }
    var severity by rememberSaveable { mutableFloatStateOf(1f) }
    // All types sits beside the kind, which stays chosen for what is shown outside this screen.
    var all by rememberSaveable { mutableStateOf(true) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var fixing by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var sliding by remember { mutableStateOf(false) }
    val outside = remember { OutsideState() }
    val k = Kind.of(kind)
    val kinds = if (all) BLINDNESS else listOf(k)
    val colours = host.lab.set.toList()
    val rows = remember(colours, severity, kinds) { seenRows(colours, severity.toDouble(), kinds) }
    // A pair that several kinds mix up is still one pair.
    val pairs = remember(rows) { rows.flatMap { it.clashes }.distinct().size }
    // The foot waits for the slider to be let go, so it never moves the slider under a finger.
    val held = remember { booleanArrayOf(false) }
    if (!sliding) held[0] = pairs > 0
    val canFix = held[0]
    fun choose(to: Kind?) {
        haptics.tick()
        sliding = false
        all = to == null
        if (to != null) kind = to.id
    }
    LabScaffold(stringResource(R.string.tool_vision), onBack, guide = VISION_GUIDE, tour = VISION_TOUR, set = true) {
        ToolStage(
            stage = { m -> VisionStage(colours, rows, live = sliding, m) { haptics.click(); editing = it } },
            actions = if (canFix) ({
                Button(onClick = { haptics.click(); fixing = true }, Modifier.weight(1f), shape = Corners.pill) { Text(stringResource(R.string.vis_fix)) }
            }) else null,
        ) {
            SecondaryScrollableTabRow(if (all) 0 else 1 + BLINDNESS.indexOf(k).coerceAtLeast(0), Modifier.coachTarget("vision-kinds"), edgePadding = 12.dp) {
                Tab(all, { choose(null) }, text = { Text(stringResource(R.string.vis_all)) })
                for (v in BLINDNESS) Tab(!all && v == k, { choose(v) }, text = { Text(visionShort(v)) })
            }
            if (colours.isNotEmpty()) ClashLine(colours, pairs, Modifier.coachTarget("vision-clash")) { haptics.click(); reading = true }
            // Seeing no colour has no milder form, so it has no slider, and on All types the label says so.
            AnimatedVisibility(
                all || k != Kind.ACHROMA,
                enter = expandVertically(motion.glide()) + fadeIn(motion.fadeIn()), exit = shrinkVertically(motion.glide()) + fadeOut(motion.fadeOut()),
            ) {
                SliderRow(
                    stringResource(if (all) R.string.vis_strength_all else R.string.vis_strength),
                    stringResource(R.string.vis_percent, (severity * 100).roundToInt()),
                    severity, 0.1f..1f, Modifier.coachTarget("vision-severity"), onDone = { sliding = false },
                ) { sliding = true; severity = it }
            }
            OutsideRow(outside, k, all) { kind = it.id }
        }
    }
    // The key is the set bar's own, so a colour captured for this slot comes back through it.
    editing?.let { i ->
        ColourChooser(stringResource(R.string.lab_set_change), colours.getOrNull(i) ?: host.lab.base, "lab-set-$i", { editing = null }) { host.lab.replace(i, it) }
    }
    if (reading && pairs > 0) ClashSheet(colours, rows) { reading = false }
    if (fixing && colours.size >= 2) FixClashesSheet(colours, severity.toDouble(), kinds) { fixing = false }
}
