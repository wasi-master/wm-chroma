// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/DailyScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.material3.LocalContentColor
import com.wasimaster.wmchroma.ui.kit.flightName
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Daily
import com.wasimaster.wmchroma.engine.make.DailyPalette
import com.wasimaster.wmchroma.engine.make.Mood
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.LocalOpen
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.common.sharedMorph
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LibraryAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Preview
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Shuffle
import com.wasimaster.wmchroma.compat.LocalDate
import com.wasimaster.wmchroma.compat.DateTimeFormatter
import com.wasimaster.wmchroma.compat.FormatStyle
import com.wasimaster.wmchroma.ui.kit.Corners

/** Each mood's name and the line that sets the scene. */
private val MOOD_WORDS: Map<Mood, Pair<Int, Int>> = mapOf(
    Mood.DAWN to (R.string.mood_dawn to R.string.mood_dawn_sum),
    Mood.HARBOUR to (R.string.mood_harbour to R.string.mood_harbour_sum),
    Mood.FOREST to (R.string.mood_forest to R.string.mood_forest_sum),
    Mood.DESERT to (R.string.mood_desert to R.string.mood_desert_sum),
    Mood.NEON to (R.string.mood_neon to R.string.mood_neon_sum),
    Mood.CANDY to (R.string.mood_candy to R.string.mood_candy_sum),
    Mood.CITRUS to (R.string.mood_citrus to R.string.mood_citrus_sum),
    Mood.STORM to (R.string.mood_storm to R.string.mood_storm_sum),
    Mood.AUTUMN to (R.string.mood_autumn to R.string.mood_autumn_sum),
    Mood.LAGOON to (R.string.mood_lagoon to R.string.mood_lagoon_sum),
    Mood.DUSK to (R.string.mood_dusk to R.string.mood_dusk_sum),
    Mood.CLAY to (R.string.mood_clay to R.string.mood_clay_sum),
    Mood.NORDIC to (R.string.mood_nordic to R.string.mood_nordic_sum),
    Mood.ORCHARD to (R.string.mood_orchard to R.string.mood_orchard_sum),
    Mood.TIDEPOOL to (R.string.mood_tidepool to R.string.mood_tidepool_sum),
    Mood.ESPRESSO to (R.string.mood_espresso to R.string.mood_espresso_sum),
)

fun moodName(m: Mood): Int = MOOD_WORDS.getValue(m).first

/** How many days back the strip of earlier palettes reaches. */
private const val DAYS_BACK = 30

/**
 * Today's palette, apart from the Generator: five colours a day, made from a mood and the same
 * on every phone, so there is nothing to roll or lock. It is something to look at, use and come
 * back to: the mood behind it, its colour of the day, the five in use on a small poster, and the
 * days before it. Remixing hands the colours to the Generator, where they can change.
 */
@Composable
fun DailyScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val open = LocalOpen.current
    val today = remember { LocalDate.now().toEpochDay() }
    var day by rememberSaveable { mutableLongStateOf(today) }
    val palette = remember(day) { Daily.of(day) }
    val colours = palette.colours
    var saving by remember { mutableStateOf(false) }
    var trying by remember { mutableStateOf(false) }
    val opts = formatOptions(host.prefs)
    val hexes = colours.joinToString(" ") { Formats.Hex.write(it, opts) }
    val fromDaily = stringResource(R.string.daily_title)

    fun tryIn(route: String) {
        host.lab.replaceAll(colours, fromDaily, handoff = true)
        open(tryRoute(route))
    }
    fun remix() = open("lab/generate?colours=" + colours.joinToString(",") { Formats.Hex.write(it).removePrefix("#") })

    val menu = listOf(
        MenuEntry.Item(stringResource(R.string.try_in_more), Icons.Outlined.Preview) { trying = true },
        MenuEntry.Item(stringResource(R.string.lab_use_set), Icons.Outlined.Science) { host.lab.replaceAll(colours, fromDaily); host.say(host.context.getString(R.string.lab_set_loaded)) },
        MenuEntry.Divider,
        com.wasimaster.wmchroma.ui.common.trayMenu({ colours }),
        MenuEntry.Item(stringResource(R.string.save_as_palette), Icons.Outlined.LibraryAdd) { saving = true },
    )

    LabScaffold(stringResource(R.string.daily_title), onBack, guide = DAILY_GUIDE, menu = menu) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Centred(max = 720.dp) {
                Column {
                    DayStrip(today, day) { day = it; haptics.tick() }
                    Header(palette, today)
                    Bands(palette, isToday = day == today)
                    ToolHeading(R.string.daily_colour_of_day)
                    LeadRow(palette.lead)
                    ToolHeading(R.string.daily_in_use)
                    Poster(colours, Modifier.padding(horizontal = 16.dp))
                    ToolNote(stringResource(R.string.daily_note))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { trying = true; haptics.click() }, Modifier.weight(1f), shape = Corners.pill) {
                            Icon(Icons.Outlined.Preview, null, Modifier.size(18.dp)); Text(stringResource(R.string.try_short), Modifier.padding(start = 6.dp))
                        }
                        FilledTonalButton(onClick = { remix(); haptics.click() }, Modifier.weight(1f), shape = Corners.pill) {
                            Icon(Icons.Outlined.Shuffle, null, Modifier.size(18.dp)); Text(stringResource(R.string.daily_remix), Modifier.padding(start = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { haptics.confirm(); host.copy(hexes, fromDaily) }, Modifier.weight(1f), shape = Corners.pill) {
                            Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp)); Text(stringResource(R.string.daily_copy_all), Modifier.padding(start = 6.dp))
                        }
                        OutlinedButton(onClick = { saving = true }, Modifier.weight(1f), shape = Corners.pill) {
                            Icon(Icons.Outlined.LibraryAdd, null, Modifier.size(18.dp)); Text(stringResource(R.string.daily_save), Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }
    }
    if (saving) SaveToPaletteDialog(colours) { saving = false }
    if (trying) TrySheet(colours, onDismiss = { trying = false }) { tryIn(it) }
}

/** The last month of palettes, newest at the start, the chosen day marked. */
@Composable
private fun DayStrip(today: Long, chosen: Long, onChoose: (Long) -> Unit) {
    val state = rememberLazyListState()
    val dayFormat = remember { DateTimeFormatter.ofPattern("EEE") }
    val fullFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL) }
    LazyRow(state = state, modifier = Modifier.selectableGroup(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items((0 until DAYS_BACK).map { today - it }, key = { it }) { d ->
            val p = remember(d) { Daily.of(d) }
            val on = d == chosen
            val date = LocalDate.ofEpochDay(d)
            val label = when (d) { today -> stringResource(R.string.daily_today); today - 1 -> stringResource(R.string.daily_yesterday); else -> date.format(dayFormat) }
            // The whole date, not "Fri" and "27" as two words.
            val full = date.format(fullFormat)
            val said = when (d) { today -> stringResource(R.string.daily_today_is, full); else -> full }
            Surface(
                onClick = { onChoose(d) },
                shape = SquircleShape(14.dp),
                color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                // At least 72dp, wider where a large font needs it.
                modifier = Modifier.widthIn(min = 72.dp).width(IntrinsicSize.Max).semantics { selected = on; role = Role.RadioButton; contentDescription = said },
            ) {
                Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleMedium, fontWeight = if (on) FontWeight.Bold else null)
                    ColourStrip(p.colours, Modifier.padding(top = 4.dp).fillMaxWidth().height(10.dp).clip(SquircleShape(4.dp)))
                }
            }
        }
    }
}

/** The day, the mood and the line that sets its scene. */
@Composable
private fun Header(p: DailyPalette, today: Long) {
    val date = LocalDate.ofEpochDay(p.day)
    val when_ = remember(p.day) { date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) }
    val (name, sum) = MOOD_WORDS.getValue(p.mood)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(if (p.day == today) stringResource(R.string.daily_today_is, when_) else when_, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(name), Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
        Text(stringResource(sum), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The five colours as tall bands side by side, each with its hex; today's morph from the Lab's card. */
@Composable
private fun Bands(p: DailyPalette, isToday: Boolean) {
    val host = LocalHost.current
    val opts = formatOptions(host.prefs)
    val openLabel = stringResource(R.string.open_details)
    Row(Modifier.padding(16.dp).fillMaxWidth().height(200.dp).clip(SquircleShape(24.dp))) {
        p.colours.forEachIndexed { i, c ->
            val fill = c.shown()
            val ink = contentOn(fill)
            val hex = Formats.Hex.write(c, opts)
            val said = spoken(host.prefs, c, nameOf(c))
            val spot = rememberFlightSpot()
            Box(
                Modifier.weight(1f).fillMaxHeight().then(if (isToday) Modifier.sharedMorph(dailyKey(i)) else Modifier)
                    .flightSwatch(spot, 0.dp).flightPress(spot, c)
                    .background(fill, RectangleShape)
                    .clickable(role = Role.Button, onClickLabel = openLabel) { host.openDetail(c) }
                    .semantics { contentDescription = said }
                    .padding(bottom = 10.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(hex.removePrefix("#"), color = ink, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The day's most colourful colour, large, with its name. */
@Composable
private fun LeadRow(c: Colour) {
    val host = LocalHost.current
    val name = nameOf(c) ?: Describe.plain(c)
    val hex = Formats.Hex.write(c, formatOptions(host.prefs))
    val spot = rememberFlightSpot()
    Surface(onClick = { host.openDetail(c) }, shape = SquircleShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).flightPress(spot, c)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            com.wasimaster.wmchroma.ui.kit.Swatch(c, Modifier.size(64.dp), SquircleShape(18.dp), spot = spot)
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(name, Modifier.flightName(spot, name, LocalContentColor.current), style = MaterialTheme.typography.titleMedium)
                Text(hex, Modifier.flightLabel(spot, hex, MaterialTheme.colorScheme.onSurfaceVariant), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * The five in use on a small event poster: the lightest as paper, the darkest as ink, the most
 * colourful as the button, the others as a band and a tag, so the palette is seen working.
 */
@Composable
fun Poster(colours: List<Colour>, modifier: Modifier = Modifier) {
    val byL = colours.sortedBy { it.oklch.c1 }
    val ink = byL.first().shown()
    val paper = byL.last().shown()
    val lead = colours.maxBy { it.oklch.c2 }
    val rest = byL.drop(1).dropLast(1).filter { it != lead }
    val band = (rest.getOrNull(0) ?: lead).shown()
    val tag = (rest.getOrNull(1) ?: lead).shown()
    val button = lead.shown()
    // The darkest may be too light to read on the paper; then the paper's own ink takes over.
    val text = if (com.wasimaster.wmchroma.engine.measure.Contrast.wcag(byL.first(), byL.last()) >= 4.5) ink else contentOn(paper)
    val said = stringResource(R.string.poster_said)
    // A picture of a poster: its "button" is not one, so the whole is one description.
    Column(modifier.fillMaxWidth().clip(SquircleShape(20.dp)).background(paper).border(1.dp, text.copy(alpha = 0.08f), SquircleShape(20.dp)).clearAndSetSemantics { contentDescription = said }) {
        Box(Modifier.fillMaxWidth().height(84.dp).background(band)) {
            Row(Modifier.align(Alignment.BottomStart).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in colours) Box(Modifier.size(14.dp).clip(SquircleShape(5.dp)).background(c.shown()))
            }
            Text(
                stringResource(R.string.poster_tag), Modifier.align(Alignment.TopEnd).padding(12.dp).clip(SquircleShape(8.dp)).background(tag).padding(horizontal = 8.dp, vertical = 3.dp),
                color = contentOn(tag), style = MaterialTheme.typography.labelSmall,
            )
        }
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.poster_title), color = text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.poster_body), Modifier.padding(top = 4.dp), color = text.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.poster_button), Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50)).background(button).padding(horizontal = 16.dp, vertical = 8.dp),
                    color = contentOn(button), style = MaterialTheme.typography.labelLarge,
                )
                Text(stringResource(R.string.poster_when), Modifier.padding(start = 12.dp), color = text.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
