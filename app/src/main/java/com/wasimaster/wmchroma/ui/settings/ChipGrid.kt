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
 * An option with an icon shows it until ticked, when the tick takes its place; one without
 * shows the tick alone.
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
    val widest = remember(options, style) {
        with(density) { options.maxOf { measurer.measure(it.second, style).size.width }.toDp() } + 52.dp
    }
    val gap = 8.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        val columns = ((maxWidth + gap) / (widest + gap)).toInt().coerceIn(2, 4)
        val cell = (maxWidth - gap * (columns - 1)) / columns
        FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), maxItemsInEachRow = columns) {
            for ((option, label) in options) {
                val on = option in selected
                val glyph = if (on) Icons.Outlined.Check else icons[option]
                FilterChip(
                    selected = on,
                    onClick = { onToggle(option) },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = glyph?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) } },
                    modifier = Modifier.width(cell),
                )
            }
        }
    }
}
