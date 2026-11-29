// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/LabScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import com.wasimaster.wmchroma.ui.kit.shown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.sharedMorph
import com.wasimaster.wmchroma.ui.common.TabScaffold
import com.wasimaster.wmchroma.ui.common.TwoOrMore
import com.wasimaster.wmchroma.ui.common.sharedTitle
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.BarChart
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.BlurOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Brush
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Code
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.InvertColors
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Wallpaper
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Contrast
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Difference
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Gradient
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Interests
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LinearScale
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Palette as PaletteIcon
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Shuffle
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Smartphone
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Timeline
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SportsEsports
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Visibility
import com.wasimaster.wmchroma.compat.LocalDate

private data class Tool(val route: String, val title: Int, val summary: Int, val icon: ImageVector)

/** The tools in four groups, by what they are for. */
private val GROUPS: List<Pair<Int, List<Tool>>> = listOf(
    R.string.lab_group_make to listOf(
        Tool("lab/generate", R.string.tool_generate, R.string.tool_generate_sum, Icons.Outlined.Shuffle),
        Tool("lab/harmony", R.string.tool_harmony, R.string.tool_harmony_sum, Icons.Outlined.Interests),
        Tool("lab/scale", R.string.tool_scale, R.string.tool_scale_sum, Icons.Outlined.LinearScale),
        Tool("lab/chart", R.string.chart_title, R.string.chart_summary, Icons.Outlined.BarChart),
        Tool("lab/theme", R.string.tool_theme, R.string.tool_theme_sum, Icons.Outlined.PaletteIcon),
        Tool("lab/code", R.string.tool_code, R.string.tool_code_sum, Icons.Outlined.Code),
    ),
    R.string.lab_group_check to listOf(
        Tool("lab/contrast", R.string.tool_contrast, R.string.tool_contrast_sum, Icons.Outlined.Contrast),
        Tool("lab/vision", R.string.tool_vision, R.string.tool_vision_sum, Icons.Outlined.Visibility),
        Tool("lab/compare", R.string.tool_compare, R.string.tool_compare_sum, Icons.Outlined.Difference),
        Tool("lab/gamut", R.string.tool_gamut, R.string.tool_gamut_sum, Icons.Outlined.Timeline),
    ),
    R.string.lab_group_blend to listOf(
        Tool("lab/gradient", R.string.tool_gradient, R.string.tool_gradient_sum, Icons.Outlined.Gradient),
        Tool("lab/mesh", R.string.tool_mesh, R.string.tool_mesh_sum, Icons.Outlined.BlurOn),
        Tool("lab/mix", R.string.tool_mix, R.string.tool_mix_sum, Icons.Outlined.Brush),
    ),
    R.string.lab_group_try to listOf(
        Tool("lab/playground", R.string.tool_playground, R.string.tool_playground_sum, Icons.Outlined.Smartphone),
        Tool("lab/wallpaper", R.string.tool_wall, R.string.tool_wall_sum, Icons.Outlined.Wallpaper),
        Tool("lab/recolour", R.string.tool_recolour, R.string.tool_recolour_sum, Icons.Outlined.InvertColors),
        Tool("lab/game", R.string.tool_game, R.string.tool_game_sum, Icons.Outlined.SportsEsports),
    ),
)

/** Today's palette's own screen, whose route is also the key of its shared title. */
const val DAILY_ROUTE = "lab/daily"

/** The shared key of today's [i]th colour, in the Lab's card and in the Generator's bands. */
fun dailyKey(i: Int) = "daily-colour-$i"

/**
 * The Lab: the colours its tools work on at the top (its own, apart from Pick's), today's
 * palette, then the tools as cards in four groups.
 */
@Composable
fun LabScreen(open: (String) -> Unit) {
    val host = LocalHost.current
    val today = LocalDate.now().toEpochDay()
    LaunchedEffect(Unit) { host.lab.load(); host.lab.endHandoff() }
    TabScaffold(stringResource(R.string.tab_lab), open, actions = { BaseChip() }) {
        LazyVerticalGrid(
            TwoOrMore, Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Surface(shape = SquircleShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column {
                        Text(stringResource(R.string.lab_colours_note), Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ColourSetBar()
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                val daily = Generator.daily(today)
                Surface(shape = SquircleShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, onClick = { open(DAILY_ROUTE) }) {
                    Column(Modifier.padding(16.dp)) {
                        val mood = remember(today) { com.wasimaster.wmchroma.engine.make.Daily.moodOf(today) }
                        Text(stringResource(R.string.daily_title), Modifier.sharedTitle(DAILY_ROUTE), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.daily_card_sum, stringResource(moodName(mood))), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        // Each colour grows into its band on the Generator, so it is its own shared piece.
                        Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp))) {
                            daily.forEachIndexed { i, c ->
                                com.wasimaster.wmchroma.ui.kit.Swatch(c, Modifier.weight(1f).fillMaxHeight().sharedMorph(dailyKey(i)), androidx.compose.ui.graphics.RectangleShape)
                            }
                        }
                    }
                }
            }
            var n = 0
            for ((heading, tools) in GROUPS) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(heading), Modifier.padding(top = 10.dp, start = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                for (t in tools) {
                    val k = n++
                    item(key = t.route) { ToolCard(t, k) { open(t.route) } }
                }
            }
        }
    }
}

/** One tool: its icon on one of the Lab's own colours, its name and what it is for. */
@Composable
private fun ToolCard(t: Tool, index: Int, onClick: () -> Unit) {
    val lab = LocalHost.current.lab
    val tint = lab.set.getOrNull(index % maxOf(1, lab.set.size)) ?: lab.base
    val fill by androidx.compose.animation.animateColorAsState(tint.shown(), com.wasimaster.wmchroma.ui.kit.LocalMotion.current.glide(), label = "tool")
    Surface(onClick = onClick, shape = SquircleShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp)) {
        Column(Modifier.padding(14.dp)) {
            Box(Modifier.size(40.dp).clip(SquircleShape(12.dp)).background(fill), contentAlignment = Alignment.Center) {
                Icon(t.icon, null, Modifier.size(22.dp), tint = com.wasimaster.wmchroma.ui.kit.contentOn(fill))
            }
            Text(stringResource(t.title), Modifier.padding(top = 10.dp).sharedTitle(t.route), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(stringResource(t.summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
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
fun ToolHeading(text: Int, modifier: Modifier = Modifier) {
    Text(stringResource(text), modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/** A line of help under a tool's heading. */
@Composable
fun ToolNote(text: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The colours to work on when the tray is empty: the one in the editor and its harmony. */
fun fallbackColours(current: Colour): List<Colour> = com.wasimaster.wmchroma.engine.make.Harmony.of(current, com.wasimaster.wmchroma.engine.make.Rule.TETRADIC)
