// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/settings/ChipGrid.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check

/**
 * Several yes/no choices laid out as a grid of equal cells, so a chip never moves when it is
 * ticked: tapping down a column or along a row hits the next one where it was. The column count
 * comes from the widest label, so no label is cut short, two at the fewest and four at the most.
 *
 * An option with an icon keeps it when ticked and gains a tick after its label; only when the
 * cells are too narrow for both does the tick take the icon's place. One without an icon shows
 * the tick alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipGrid(
    options: List<Pair<String, String>>,
    selected: Set<String>,
    icons: Map<String, ImageVector> = emptyMap(),
    onToggle: (String) -> Unit,
) {
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Chip furniture around the label: start padding, the icon, its gap and the end padding.
    val widestLabel = remember(options, style) {
        with(density) { options.maxOf { measurer.measure(it.second, style).size.width }.toDp() }
    }
    val widest = widestLabel + 52.dp
    val gap = 8.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        val columns = ((maxWidth + gap) / (widest + gap)).toInt().coerceIn(2, 4)
        val cell = (maxWidth - gap * (columns - 1)) / columns
        // A trailing tick costs its own width and gap on top of the leading icon.
        val roomForBoth = cell >= widest + FilterChipDefaults.IconSize + 8.dp
        FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), maxItemsInEachRow = columns) {
            for ((option, label) in options) {
                val on = option in selected
                val own = icons[option]
                val lead = when {
                    own == null -> if (on) Icons.Outlined.Check else null
                    on && !roomForBoth -> Icons.Outlined.Check
                    else -> own
                }
                val trail = if (on && own != null && roomForBoth) Icons.Outlined.Check else null
                FilterChip(
                    selected = on,
                    onClick = { onToggle(option) },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = lead?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) } },
                    trailingIcon = trail?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) } },
                    modifier = Modifier.width(cell),
                )
            }
        }
    }
}
