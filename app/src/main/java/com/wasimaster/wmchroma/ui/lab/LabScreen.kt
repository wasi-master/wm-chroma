package com.wasimaster.wmchroma.ui.lab

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.TabScaffold
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.BlurOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Brush
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Contrast
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Difference
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Gradient
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Interests
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LinearScale
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Palette as PaletteIcon
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Shuffle
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Smartphone
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SportsEsports
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Visibility
import java.time.LocalDate

private data class Tool(val route: String, @StringRes val title: Int, @StringRes val summary: Int, val icon: ImageVector)

private val TOOLS = listOf(
    Tool("lab/generate", R.string.tool_generate, R.string.tool_generate_sum, Icons.Outlined.Shuffle),
    Tool("lab/harmony", R.string.tool_harmony, R.string.tool_harmony_sum, Icons.Outlined.Interests),
    Tool("lab/scale", R.string.tool_scale, R.string.tool_scale_sum, Icons.Outlined.LinearScale),
    Tool("lab/contrast", R.string.tool_contrast, R.string.tool_contrast_sum, Icons.Outlined.Contrast),
    Tool("lab/vision", R.string.tool_vision, R.string.tool_vision_sum, Icons.Outlined.Visibility),
    Tool("lab/compare", R.string.tool_compare, R.string.tool_compare_sum, Icons.Outlined.Difference),
    Tool("lab/gradient", R.string.tool_gradient, R.string.tool_gradient_sum, Icons.Outlined.Gradient),
    Tool("lab/mesh", R.string.tool_mesh, R.string.tool_mesh_sum, Icons.Outlined.BlurOn),
    Tool("lab/mix", R.string.tool_mix, R.string.tool_mix_sum, Icons.Outlined.Brush),
    Tool("lab/theme", R.string.tool_theme, R.string.tool_theme_sum, Icons.Outlined.PaletteIcon),
    Tool("lab/playground", R.string.tool_playground, R.string.tool_playground_sum, Icons.Outlined.Smartphone),
    Tool("lab/game", R.string.tool_game, R.string.tool_game_sum, Icons.Outlined.SportsEsports),
)

/** The tools, one row each, with today's palette at the top. */
@Composable
fun LabScreen(open: (String) -> Unit) {
    val today = LocalDate.now().toEpochDay()
    TabScaffold(stringResource(R.string.tab_lab), open) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                val daily = Generator.daily(today)
                Column(Modifier.fillMaxWidth().clickable { open("lab/generate?daily=true") }.padding(16.dp)) {
                    Text(stringResource(R.string.daily_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.daily_sum), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ColourStrip(daily, Modifier.padding(top = 8.dp).fillMaxWidth().height(48.dp).clip(SquircleShape(14.dp)))
                }
            }
            items(TOOLS) { t ->
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { open(t.route) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(t.icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(stringResource(t.title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(t.summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/**
 * Which colours a tool works on: the tray by default, or any palette. Remembered per tool for
 * as long as the screen lives. Returns the swatches and the palette they belong to.
 */
@Composable
fun rememberSource(): Triple<List<Swatch>, Long, @Composable () -> Unit> {
    val host = LocalHost.current
    var chosen by rememberSaveable { mutableLongStateOf(host.store.trayId) }
    val palettes by rememberQuery(emptyList<Palette>()) { it.palettes() }
    val swatches by rememberQuery(emptyList<Swatch>(), chosen) { it.swatches(chosen) }
    val picker: @Composable () -> Unit = {
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            item { FilterChip(chosen == host.store.trayId, { chosen = host.store.trayId }, label = { Text(stringResource(R.string.source_tray)) }) }
            items(palettes, key = { it.id }) { p -> FilterChip(chosen == p.id, { chosen = p.id }, label = { Text(p.name) }) }
        }
    }
    return Triple(swatches, chosen, picker)
}

/** A section heading inside a tool. */
@Composable
fun ToolHeading(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(stringResource(text), modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/** A line of help under a tool's heading. */
@Composable
fun ToolNote(text: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The colours to work on when the tray is empty: the one in the editor and its harmony. */
fun fallbackColours(current: Colour): List<Colour> = com.wasimaster.wmchroma.engine.make.Harmony.of(current, com.wasimaster.wmchroma.engine.make.Rule.TETRADIC)
