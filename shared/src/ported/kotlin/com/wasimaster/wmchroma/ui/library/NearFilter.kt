// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/library/NearFilter.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.NestedMenu
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Palette
import kotlin.math.roundToInt

/** The colour filter set to the colour in Pick, whatever that becomes. */
internal const val NEAR_PICK = "pick"

/** How near a colour has to be, in hundredths of OKLab, as the app writes other distances. */
internal const val NEAR_WITHIN = 6
private const val NEAR_LEAST = 2
private const val NEAR_MOST = 20

/**
 * The library's colour filter: only palettes with a colour near [colour], or with null every
 * palette. The chip shows the colour it is set to and opens a menu to set it; a cross beside it
 * takes the filter off, and a slider under it says how near is near.
 *
 * [fromPick] is true while it follows the colour in Pick. [onPick] sets it to do that, and
 * [onChoose] asks for another colour.
 */
@Composable
internal fun NearFilter(
    colour: Colour?,
    fromPick: Boolean,
    within: Int,
    onPick: () -> Unit,
    onChoose: () -> Unit,
    onWithin: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    var menu by remember { mutableStateOf(false) }
    val hex = colour?.let { Formats.Hex.write(it, formatOptions(host.prefs)) }
    val label = when {
        hex == null -> stringResource(R.string.pk2_near)
        fromPick -> stringResource(R.string.pk2_near_shown_pick, hex)
        else -> stringResource(R.string.pk2_near_shown, hex)
    }
    val said = if (colour == null) label else {
        stringResource(if (fromPick) R.string.pk2_near_said_pick else R.string.pk2_near_said, spoken(host.prefs, colour, nameOf(colour)))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f, fill = false)) {
                FilterChip(
                    selected = colour != null,
                    onClick = { haptics.tick(); menu = true },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.semantics { contentDescription = said },
                    leadingIcon = {
                        if (colour == null) Icon(Icons.Outlined.Palette, null, Modifier.size(FilterChipDefaults.IconSize))
                        else Swatch(colour, Modifier.size(FilterChipDefaults.IconSize), SquircleShape(6.dp))
                    },
                )
                NestedMenu(menu, { menu = false }, listOf(
                    MenuEntry.Item(stringResource(R.string.pk2_near_pick), Icons.Outlined.Colorize) { haptics.click(); onPick() },
                    MenuEntry.Item(stringResource(R.string.pk2_near_choose), Icons.Outlined.Palette) { haptics.click(); onChoose() },
                ))
            }
            if (colour != null) IconButton(onClick = { haptics.click(); onRemove() }) {
                Icon(Icons.Outlined.Close, stringResource(R.string.pk2_near_remove))
            }
        }
        AnimatedVisibility(
            colour != null,
            enter = fadeIn(motion.fadeIn()) + expandVertically(motion.glide()),
            exit = fadeOut(motion.fadeOut()) + shrinkVertically(motion.glide()),
        ) {
            val name = stringResource(R.string.pk2_near_within)
            val word = stringResource(
                when {
                    within <= 3 -> R.string.pk2_near_same
                    within <= 6 -> R.string.pk2_near_close
                    within <= 11 -> R.string.pk2_near_alike
                    else -> R.string.pk2_near_loose
                },
            )
            val value = stringResource(R.string.pk2_near_value, word, within)
            Column(Modifier.fillMaxWidth()) {
                // The slider says both.
                Text(name, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
                Text(value, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    within.toFloat(),
                    { v -> val n = v.roundToInt(); if (n != within) { haptics.tick(); onWithin(n) } },
                    Modifier.semantics { contentDescription = name; stateDescription = value },
                    valueRange = NEAR_LEAST.toFloat()..NEAR_MOST.toFloat(),
                    steps = NEAR_MOST - NEAR_LEAST - 1,
                )
            }
        }
    }
}
