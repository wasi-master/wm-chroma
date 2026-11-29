// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ChartScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.fixed
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.make.Brewer
import com.wasimaster.wmchroma.engine.make.BrewerRating
import com.wasimaster.wmchroma.engine.make.BrewerScheme
import com.wasimaster.wmchroma.engine.make.BrewerType
import com.wasimaster.wmchroma.engine.make.Categories
import com.wasimaster.wmchroma.engine.make.ChartColours
import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.make.Spread
import com.wasimaster.wmchroma.engine.mix.HuePath
import com.wasimaster.wmchroma.engine.vision.Vision
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.CoachStep
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.common.TrayButton
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.rememberChipFocus
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SwapHoriz
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import com.wasimaster.wmchroma.data.Kind as PaletteKind

val CHART_GUIDE = Guide(
    "chart", R.string.chart_title, R.string.chart_guide_what,
    listOf(R.string.chart_guide_1, R.string.chart_guide_2, R.string.chart_guide_3, R.string.chart_guide_4, R.string.chart_guide_5, R.string.chart_guide_6),
)

val CHART_TOUR = listOf(
    CoachStep("chart-modes", R.string.chart_tour_modes_title, R.string.chart_tour_modes_body),
    CoachStep("chart-controls", R.string.chart_tour_controls_title, R.string.chart_tour_controls_body),
    CoachStep("chart-samples", R.string.chart_tour_samples_title, R.string.chart_tour_samples_body),
    CoachStep("chart-colours", R.string.chart_tour_colours_title, R.string.chart_tour_colours_body),
    CoachStep("chart-save", R.string.chart_tour_save_title, R.string.chart_tour_save_body),
)

private enum class ChartMode(val id: String, val label: Int) {
    ORDERED("ordered", R.string.chart_ordered),
    TWO_SIDED("two-sided", R.string.chart_two_sided),
    CATEGORIES("categories", R.string.chart_categories),
    BETWEEN("between", R.string.chart_between),
    LIBRARY("library", R.string.chart_library),
}

/** ColorBrewer's ratings, in the order its site shows them. */
private enum class Rated(val label: Int, val of: (BrewerScheme, Int) -> BrewerRating) {
    BLIND(R.string.chart_blind, BrewerScheme::blindSafe),
    PHOTOCOPY(R.string.chart_photocopy, BrewerScheme::photocopySafe),
    SCREEN(R.string.chart_screen, BrewerScheme::screenSafe),
    PRINT(R.string.chart_print, BrewerScheme::printSafe),
}

/** What a mode made: its colours, the charts they suit, the name they are saved under, and a note on some of their places. */
private class Made(val look: ChartLook, val colours: List<Colour>, val title: String, val notes: Map<Int, String> = emptyMap())

/** The category colours found for [slots] and [seed]. */
private class Found(val slots: List<Colour?>, val seed: Long, val categories: Categories)

/** The most of the Lab's colours an ordered ramp goes through: more only make its hue wander. */
private const val RAMP_COLOURS = 5

private val LIGHT_MIDDLE = Colour(Space.OKLCH, 0.96, 0.0, Double.NaN)
private val DARK_MIDDLE = Colour(Space.OKLCH, 0.25, 0.0, Double.NaN)

// A colour, or the colours of some places, as text for saved state. Every digit is kept: a rounded
// one could land just outside sRGB and be marked as moved.
private fun writeColour(c: Colour): String = "${c.space.id},${c.c1},${c.c2},${c.c3}"

private fun readColour(text: String): Colour? {
    val f = text.split(',')
    if (f.size != 4) return null
    val space = Space.of(f[0]) ?: return null
    val v = f.drop(1).map { it.toDoubleOrNull() ?: return null }
    return Colour(space, v[0], v[1], v[2])
}

private fun writePlaces(places: Map<Int, Colour>): String = places.entries.joinToString(";") { "${it.key}=${writeColour(it.value)}" }

private fun readPlaces(text: String): Map<Int, Colour> = text.split(';').mapNotNull { part ->
    val place = part.substringBefore('=').toIntOrNull()
    val colour = readColour(part.substringAfter('=', ""))
    if (place != null && colour != null) place to colour else null
}.toMap()

/** The set's colour whose hue is furthest round from [base]'s, or a partner for it when none is far. */
private fun facing(base: Colour, set: List<Colour>): Colour {
    val hue = base.oklch.hueOr(0.0)
    fun away(c: Colour) = abs((c.oklch.hueOr(hue) - hue + 540) % 360 - 180)
    val far = set.filter { it.oklch.c2 > 0.04 }.maxByOrNull { away(it) }
    return when {
        far != null && away(far) >= 60 -> far
        // A grey has no opposite hue, so blue stands in.
        base.oklch.c2 < 0.04 -> Colour.oklch(0.5, 0.13, 250.0)
        else -> Harmony.of(base, Rule.COMPLEMENTARY)[1]
    }
}

/** Cut rather than rounded, so a difference never shows as more than it is. */
private fun deText(v: Double): String = fixed(floor(v * 10) / 10, 1)

private fun lightness(c: Colour): Int = (c.oklch.c1 * 100).roundToInt()

/**
 * Colours for charts: ramps with even lightness for amounts, categories kept as far apart as a
 * search can get them to typical vision and to colour-vision deficiency, the steps between two
 * colours, and ColorBrewer's schemes. Each is shown on sample charts on a light and a dark ground.
 */
@Composable
fun ChartScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val base = host.lab.base.copy(alpha = 1.0)
    val set = host.lab.set.map { it.copy(alpha = 1.0) }
    var modeId by rememberSaveable { mutableStateOf(ChartMode.ORDERED.id) }
    val mode = ChartMode.entries.firstOrNull { it.id == modeId } ?: ChartMode.ORDERED
    var numbers by rememberSaveable { mutableStateOf(true) }
    // The place whose colour is being chosen.
    var editing by remember { mutableStateOf<String?>(null) }

    // Ordered, Two-sided and Between. An end follows the Lab until another colour is chosen for it.
    var steps by rememberSaveable { mutableIntStateOf(7) }
    var fromSet by rememberSaveable { mutableStateOf(false) }
    val several = fromSet && set.size > 1
    var darkFirst by rememberSaveable { mutableStateOf(false) }
    var lowText by rememberSaveable { mutableStateOf("") }
    var middleText by rememberSaveable { mutableStateOf("") }
    var highText by rememberSaveable { mutableStateOf("") }
    var matched by rememberSaveable { mutableStateOf(false) }
    var fromText by rememberSaveable { mutableStateOf("") }
    var toText by rememberSaveable { mutableStateOf("") }
    var pathName by rememberSaveable { mutableStateOf(HuePath.SHORTER.name) }
    val path = HuePath.entries.firstOrNull { it.name == pathName } ?: HuePath.SHORTER
    val low = readColour(lowText) ?: base
    val middle = readColour(middleText) ?: LIGHT_MIDDLE
    val high = readColour(highText) ?: remember(base, set) { facing(base, set) }
    val first = readColour(fromText) ?: base
    val last = readColour(toText) ?: set.firstOrNull { Formats.Hex.write(it) != Formats.Hex.write(base) } ?: Harmony.of(base, Rule.ANALOGOUS)[2]

    // Categories. A search keeps the colours in [wanted]. Locking one alone starts no search, so
    // the rest stay put; the next search keeps it. Until one is locked or changed, the base
    // colour comes first and follows the Lab.
    var count by rememberSaveable { mutableIntStateOf(6) }
    var seed by rememberSaveable { mutableLongStateOf(1L) }
    var lockedText by rememberSaveable { mutableStateOf<String?>(null) }
    var wantedText by rememberSaveable { mutableStateOf<String?>(null) }
    val locked = remember(lockedText, base) { lockedText?.let { readPlaces(it) } ?: mapOf(0 to base) }
    val wanted = remember(wantedText, base) { wantedText?.let { readPlaces(it) } ?: mapOf(0 to base) }
    val slots = remember(wanted, count) { List(count) { wanted[it] } }
    val inCategories = mode == ChartMode.CATEGORIES
    val foundNow by produceState<Found?>(null, inCategories, slots, seed) {
        val now = value
        if (!inCategories || (now != null && now.slots == slots && now.seed == seed)) return@produceState
        // A slider on the move asks for several counts; only the one it stops on is searched.
        delay(120)
        val roll = seed
        value = Found(slots, roll, withContext(Dispatchers.Default) { ChartColours.categories(slots, roll) })
    }
    val found = foundNow
    val searching = inCategories && (found == null || found.slots != slots || found.seed != seed)
    fun lock(places: Map<Int, Colour>, search: Boolean) {
        wantedText = if (search) writePlaces(places) else wantedText ?: writePlaces(wanted)
        lockedText = writePlaces(places)
    }
    /** Has the next search keep what is locked now. */
    fun keepLocked() { if (lockedText != null) wantedText = lockedText }

    // Library.
    var typeName by rememberSaveable { mutableStateOf(BrewerType.SEQUENTIAL.name) }
    var classes by rememberSaveable { mutableIntStateOf(5) }
    var onlyText by rememberSaveable { mutableStateOf("") }
    var schemeName by rememberSaveable { mutableStateOf("") }
    val type = BrewerType.entries.firstOrNull { it.name == typeName } ?: BrewerType.SEQUENTIAL
    val ofType = remember(type) { Brewer.schemes.filter { it.type == type } }
    val most = ofType.maxOf { it.classes.last }
    val n = classes.coerceIn(BrewerScheme.FEWEST, most)
    val only = Rated.entries.filter { it.name in onlyText.split(',') }
    val schemes = ofType.filter { s -> n in s.classes && only.all { it.of(s, n) == BrewerRating.YES } }
    val scheme = schemes.firstOrNull { it.name == schemeName } ?: schemes.firstOrNull()

    val baseWord = stringResource(R.string.base)
    val moved = stringResource(R.string.chart_moved)
    val made: Made = when (mode) {
        ChartMode.ORDERED -> {
            val through = if (several) set.take(RAMP_COLOURS) else listOf(base)
            val ramp = remember(through, steps) { ChartColours.sequential(through, steps) }
            val shown = if (darkFirst) ramp.reversed() else ramp
            val at = if (through.size == 1) shown.indexOfFirst { Formats.Hex.write(it) == Formats.Hex.write(base) } else -1
            Made(ChartLook.ORDERED, shown, stringResource(R.string.chart_name_ordered, Formats.Hex.write(through.first())), if (at < 0) emptyMap() else mapOf(at to baseWord))
        }
        ChartMode.TWO_SIDED -> {
            val ramp = remember(low, middle, high, steps, matched) { ChartColours.diverging(low, middle, high, steps, matched) }
            Made(ChartLook.TWO_SIDED, ramp, stringResource(R.string.chart_name_two_sided, Formats.Hex.write(low), Formats.Hex.write(high)))
        }
        ChartMode.CATEGORIES ->
            Made(ChartLook.CATEGORIES, found?.categories?.colours.orEmpty(), stringResource(R.string.chart_name_categories, found?.slots?.size ?: count))
        ChartMode.BETWEEN -> {
            val ramp = remember(first, last, steps, path) { ChartColours.between(first, last, steps, path) }
            val notes = ramp.indices.filter { ramp[it].mapped }.associateWith { moved }
            Made(ChartLook.ORDERED, ramp.map { it.colour }, stringResource(R.string.chart_name_between, Formats.Hex.write(first), Formats.Hex.write(last)), notes)
        }
        ChartMode.LIBRARY -> {
            val look = when (type) {
                BrewerType.SEQUENTIAL -> ChartLook.ORDERED
                BrewerType.DIVERGING -> ChartLook.TWO_SIDED
                BrewerType.QUALITATIVE -> ChartLook.CATEGORIES
            }
            Made(look, scheme?.colours(n).orEmpty(), stringResource(R.string.chart_name_scheme, scheme?.name.orEmpty(), n))
        }
    }
    val colours = made.colours
    // Only categories have to be told apart two by two. A ramp's neighbours are meant to be close.
    val spread = when {
        colours.isEmpty() -> null
        inCategories -> found?.categories?.spread
        mode == ChartMode.LIBRARY && type == BrewerType.QUALITATIVE -> remember(colours) { ChartColours.spread(colours) }
        else -> null
    }
    val saved = stringResource(R.string.chart_saved)

    fun put(place: String, c: Colour) {
        when (place) {
            "low" -> lowText = writeColour(c)
            "middle" -> middleText = writeColour(c)
            "high" -> highText = writeColour(c)
            "from" -> fromText = writeColour(c)
            "to" -> toText = writeColour(c)
            else -> place.removePrefix("category-").toIntOrNull()?.let { lock(locked + (it to c.copy(alpha = 1.0)), search = true) }
        }
    }

    LabScaffold(stringResource(R.string.chart_title), onBack, guide = CHART_GUIDE, tour = CHART_TOUR, base = true, set = true) {
        val controls: @Composable () -> Unit = {
            Column(Modifier.coachTarget("chart-controls")) {
                when (mode) {
                    ChartMode.ORDERED -> {
                        ToolNote(stringResource(R.string.chart_note_ordered))
                        Chips {
                            FilterChip(!several, { fromSet = false; haptics.tick() }, label = { Text(stringResource(R.string.chart_from_base)) })
                            FilterChip(several, { fromSet = true; haptics.tick() }, label = { Text(stringResource(R.string.chart_from_set)) }, enabled = set.size > 1)
                            FilterChip(darkFirst, { darkFirst = !darkFirst; haptics.tick() }, label = { Text(stringResource(R.string.chart_dark_first)) })
                        }
                        if (several) ToolNote(stringResource(R.string.chart_from_set_note, RAMP_COLOURS))
                        StepsSlider(steps) { steps = it }
                        ToolNote(stringResource(R.string.chart_lightness, lightness(colours.first()), lightness(colours.last())))
                    }
                    ChartMode.TWO_SIDED -> {
                        ToolNote(stringResource(R.string.chart_note_two_sided))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EndButton(stringResource(R.string.chart_low), low, Modifier.weight(1f)) { editing = "low"; haptics.click() }
                            EndButton(stringResource(R.string.chart_middle), middle, Modifier.weight(1f)) { editing = "middle"; haptics.click() }
                            EndButton(stringResource(R.string.chart_high), high, Modifier.weight(1f)) { editing = "high"; haptics.click() }
                        }
                        Chips {
                            FilterChip(middle == LIGHT_MIDDLE, { middleText = ""; haptics.tick() }, label = { Text(stringResource(R.string.chart_middle_light)) })
                            FilterChip(middle == DARK_MIDDLE, { middleText = writeColour(DARK_MIDDLE); haptics.tick() }, label = { Text(stringResource(R.string.chart_middle_dark)) })
                            FilterChip(matched, { matched = !matched; haptics.tick() }, label = { Text(stringResource(R.string.chart_matched)) })
                        }
                        ToolNote(stringResource(R.string.chart_middle_note))
                        StepsSlider(steps) { steps = it }
                        ToolNote(stringResource(R.string.chart_lightness_arms, lightness(colours.first()), lightness(middle), lightness(colours.last())))
                    }
                    ChartMode.CATEGORIES -> {
                        ToolNote(stringResource(R.string.chart_note_categories))
                        CountSlider(count, ChartColours.MIN_CATEGORIES..ChartColours.MAX_CATEGORIES, stringResource(R.string.chart_count_n, count)) { count = it; keepLocked() }
                        Chips {
                            FilledTonalButton(onClick = { haptics.click(); seed++; keepLocked() }, enabled = !searching && (0 until count).any { it !in locked }, shape = Corners.pill) {
                                Text(stringResource(R.string.chart_new))
                            }
                            OutlinedButton(onClick = {
                                haptics.click()
                                val kept = set.take(ChartColours.MAX_CATEGORIES)
                                count = maxOf(count, kept.size)
                                lock(kept.withIndex().associate { it.index to it.value }, search = true)
                            }, enabled = !searching && set.isNotEmpty(), shape = Corners.pill) { Text(stringResource(R.string.chart_lock_set)) }
                            OutlinedButton(onClick = { haptics.click(); lock(emptyMap(), search = false) }, enabled = !searching && (0 until count).any { it in locked }, shape = Corners.pill) {
                                Text(stringResource(R.string.chart_unlock_all))
                            }
                        }
                        SmallestLine(spread, searching)
                    }
                    ChartMode.BETWEEN -> {
                        ToolNote(stringResource(R.string.chart_note_between))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            EndButton(stringResource(R.string.chart_start), first, Modifier.weight(1f)) { editing = "from"; haptics.click() }
                            IconButton(onClick = {
                                haptics.click()
                                fromText = writeColour(last); toText = writeColour(first)
                            }) { Icon(Icons.Outlined.SwapHoriz, stringResource(R.string.swap)) }
                            EndButton(stringResource(R.string.chart_end), last, Modifier.weight(1f)) { editing = "to"; haptics.click() }
                        }
                        Chips {
                            for ((p, label) in listOf(HuePath.SHORTER to R.string.hue_shorter, HuePath.LONGER to R.string.hue_longer, HuePath.INCREASING to R.string.hue_increasing, HuePath.DECREASING to R.string.hue_decreasing)) {
                                FilterChip(path == p, { pathName = p.name; haptics.tick() }, label = { Text(stringResource(label)) })
                            }
                        }
                        StepsSlider(steps) { steps = it }
                        ToolNote(if (made.notes.isEmpty()) stringResource(R.string.chart_moved_none) else stringResource(R.string.chart_moved_n, made.notes.size, colours.size))
                    }
                    ChartMode.LIBRARY -> {
                        ToolNote(stringResource(R.string.chart_note_library))
                        Chips {
                            for ((t, label) in listOf(BrewerType.SEQUENTIAL to R.string.chart_ordered, BrewerType.DIVERGING to R.string.chart_two_sided, BrewerType.QUALITATIVE to R.string.chart_categories)) {
                                FilterChip(type == t, { typeName = t.name; haptics.tick() }, label = { Text(stringResource(label)) })
                            }
                        }
                        CountSlider(n, BrewerScheme.FEWEST..most, stringResource(R.string.chart_classes_n, n)) { classes = it }
                        ToolHeading(R.string.chart_only)
                        Chips {
                            for (r in Rated.entries) FilterChip(r in only, {
                                onlyText = (if (r in only) only - r else only + r).joinToString(",") { it.name }
                                haptics.tick()
                            }, label = { Text(stringResource(r.label)) })
                        }
                        ToolHeading(R.string.chart_scheme)
                        if (scheme == null) ToolNote(stringResource(R.string.chart_none_match))
                        else {
                            SchemeRow(schemes, scheme, n) { schemeName = it.name; haptics.tick() }
                            ToolHeading(R.string.chart_ratings)
                            for (r in Rated.entries) RatingRow(stringResource(r.label), r.of(scheme, n))
                        }
                        if (spread != null) SmallestLine(spread, searching = false)
                        ToolNote(stringResource(R.string.chart_credit))
                    }
                }
            }
        }
        val samples: @Composable () -> Unit = {
            if (colours.isNotEmpty()) ChartSamples(colours, made.look, numbers, Modifier.coachTarget("chart-samples")) { numbers = it; haptics.tick() }
        }
        val list: @Composable () -> Unit = {
            if (spread != null) {
                Apart(colours, spread)
                Clashes(colours, spread)
            }
            if (colours.isNotEmpty()) {
                ToolHeading(R.string.chart_colours)
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).coachTarget("chart-colours").clip(SquircleShape(18.dp)).animateContentSize(LocalMotion.current.glide())) {
                    colours.forEachIndexed { i, c ->
                        if (inCategories) {
                            val on = i in locked
                            ColourRow(i, c, if (on) stringResource(R.string.gen_locked) else null) { ink ->
                                IconButton(onClick = { editing = "category-$i"; haptics.click() }, enabled = !searching) {
                                    Icon(Icons.Outlined.Edit, stringResource(R.string.chart_change_place, i + 1), tint = ink)
                                }
                                IconButton(onClick = { lock(if (on) locked - i else locked + (i to c), search = false); haptics.click() }, enabled = !searching) {
                                    Icon(if (on) Icons.Outlined.Lock else Icons.Outlined.LockOpen, stringResource(if (on) R.string.chart_unlock_place else R.string.chart_lock_place, i + 1), tint = ink)
                                }
                            }
                        } else ColourRow(i, c, made.notes[i], warn = made.notes[i] == moved)
                    }
                }
                val names = List(colours.size) { "${it + 1}" }
                FlowRow(Modifier.fillMaxWidth().coachTarget("chart-save").padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalButton(onClick = {
                        haptics.confirm()
                        host.write { host.store.createPalette(made.title, colours, names = names, kind = if (made.look == ChartLook.CATEGORIES) PaletteKind.PALETTE else PaletteKind.SCALE) }
                        host.say(saved)
                    }, enabled = !searching, shape = Corners.pill) { Text(stringResource(R.string.save_as_palette)) }
                    TrayButton({ colours }, names = { names }) { click ->
                        OutlinedButton(onClick = click, enabled = !searching, shape = Corners.pill) { Text(stringResource(R.string.add_all_to_tray)) }
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize()) {
            SecondaryScrollableTabRow(mode.ordinal, Modifier.coachTarget("chart-modes"), edgePadding = 12.dp) {
                for (m in ChartMode.entries) Tab(mode == m, { haptics.tick(); modeId = m.id }, text = { Text(stringResource(m.label)) })
            }
            // Each mode opens at its top, not where the last one was scrolled to.
            key(mode) {
                // With room beside them, the sample charts stay in view while the controls and the list scroll.
                if (LocalRoom.current.split) {
                    SidePanes(Modifier.weight(1f), main = {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { samples() }
                    }) {
                        Spacer(Modifier.height(8.dp))
                        controls()
                        list()
                        Spacer(Modifier.height(24.dp))
                    }
                } else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp)) {
                    Centred(max = 720.dp) { Column { controls(); samples(); list() } }
                }
            }
        }
    }

    editing?.let { place ->
        val slot = place.removePrefix("category-").toIntOrNull()
        val title = when (place) {
            "low" -> stringResource(R.string.chart_low)
            "middle" -> stringResource(R.string.chart_middle)
            "high" -> stringResource(R.string.chart_high)
            "from" -> stringResource(R.string.chart_start)
            "to" -> stringResource(R.string.chart_end)
            else -> stringResource(R.string.chart_place, (slot ?: 0) + 1)
        }
        val now = when (place) {
            "low" -> low
            "middle" -> middle
            "high" -> high
            "from" -> first
            "to" -> last
            else -> slot?.let { found?.categories?.colours?.getOrNull(it) } ?: base
        }
        ColourChooser(title, now, "chart-$place", { editing = null }) { put(place, it) }
    }
    CollectedEffect("chart-") { key, c -> put(key.removePrefix("chart-"), c) }
}

/** Chips and buttons that go on to another line when they run out of room, as they do in a large font. */
@Composable
private fun Chips(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
}

@Composable
private fun StepsSlider(steps: Int, onChange: (Int) -> Unit) =
    CountSlider(steps, ChartColours.MIN_STEPS..ChartColours.MAX_STEPS, stringResource(R.string.steps_n, steps), onChange)

/** A slider for a whole number. It says [said] itself; left alone it would read a percentage. */
@Composable
private fun CountSlider(value: Int, range: IntRange, said: String, onChange: (Int) -> Unit) {
    val haptics = rememberHaptics()
    val name = stringResource(R.string.chart_count_name)
    Text(said, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
    Slider(
        value.toFloat(),
        { v -> val next = v.roundToInt(); if (next != value) { haptics.detent(); onChange(next) } },
        Modifier.padding(horizontal = 16.dp).semantics { contentDescription = name; stateDescription = said },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = range.last - range.first - 1,
    )
}

/** One end of a ramp, or its middle, on its own colour: tap to choose another. */
@Composable
private fun EndButton(label: String, colour: Colour, modifier: Modifier, onTap: () -> Unit) {
    val fill by animateColorAsState(colour.shown(), LocalMotion.current.glide(), label = "end")
    val ink = contentOn(fill)
    // Which end, then the colour: the value alone would not say which it is.
    val said = stringResource(R.string.chart_end_said, label, spoken(LocalHost.current.prefs, colour, nameOf(colour)))
    Column(
        modifier.fillMaxHeight().heightIn(min = 72.dp).clip(SquircleShape(16.dp)).background(fill)
            .border(1.dp, Color.Black.copy(alpha = 0.12f), SquircleShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.lab_set_change), onClick = onTap)
            .semantics { contentDescription = said }
            .padding(12.dp),
    ) {
        Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium, color = ink)
        Text(Formats.Hex.write(colour), Modifier.padding(top = 4.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = ink)
    }
}

/**
 * One colour of the list: its place, its hex, and a [note] on it, such as that it was moved into
 * sRGB, which also gets a sign when [warn]. A tap opens its details. [trailing] adds buttons, in the ink it is given.
 */
@Composable
private fun ColourRow(place: Int, colour: Colour, note: String? = null, warn: Boolean = false, trailing: @Composable (Color) -> Unit = {}) {
    val host = LocalHost.current
    val fill by animateColorAsState(colour.shown(), LocalMotion.current.glide(), label = "chart-colour")
    val ink = contentOn(fill)
    val hex = Formats.Hex.write(colour)
    val said = stringResource(R.string.chart_place_said, place + 1, spoken(host.prefs, colour, nameOf(colour)))
    val spot = rememberFlightSpot()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).flightSwatch(spot, 0.dp).flightPress(spot, colour).background(fill)
            .clickable(onClickLabel = stringResource(R.string.open_details)) { host.openDetail(colour) }
            .padding(start = 16.dp)
            .semantics { contentDescription = said; if (note != null) stateDescription = note },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${place + 1}", Modifier.padding(end = 16.dp).widthIn(min = 20.dp), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = ink)
        Column(Modifier.weight(1f).padding(vertical = 6.dp, horizontal = 4.dp)) {
            Text(hex, Modifier.flightLabel(spot, hex, ink), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = ink)
            if (note != null) Row(verticalAlignment = Alignment.CenterVertically) {
                if (warn) Icon(Icons.Outlined.Warning, null, Modifier.padding(end = 4.dp).size(16.dp), tint = ink)
                Text(note, style = MaterialTheme.typography.labelSmall, color = ink)
            }
        }
        trailing(ink)
    }
}

/** The smallest difference in the set, read out when a search is done. */
@Composable
private fun SmallestLine(spread: Spread?, searching: Boolean) {
    val gap = spread?.smallest
    val working = stringResource(R.string.working)
    val text = if (searching || gap == null) working else stringResource(R.string.chart_smallest, deText(gap.de2000), gap.first + 1, gap.second + 1, visionName(gap.vision))
    // "ΔE" is read out as a symbol, so it is said in words.
    val said = if (searching || gap == null) working else stringResource(R.string.chart_smallest_said, deText(gap.de2000), gap.first + 1, gap.second + 1, visionName(gap.vision))
    Text(
        text,
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = said },
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** For each kind of vision, the colours as it sees them and the closest two. */
@Composable
private fun Apart(colours: List<Colour>, spread: Spread) {
    val host = LocalHost.current
    ToolHeading(R.string.chart_apart)
    ToolNote(stringResource(R.string.chart_apart_note))
    for (v in ChartColours.VISIONS) {
        val gap = spread.smallest(v) ?: continue
        val seen = remember(colours, v) { colours.map { Vision.simulate(it, v) } }
        val names = seen.map { spoken(host.prefs, it, nameOf(it)) }.joinToString(", ")
        val said = stringResource(R.string.chart_closest_said, visionName(v), gap.first + 1, gap.second + 1, deText(gap.de2000), names)
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = said }) {
            Text(visionName(v), style = MaterialTheme.typography.labelLarge)
            Row(Modifier.padding(vertical = 4.dp).fillMaxWidth().heightIn(min = 36.dp).clip(SquircleShape(12.dp)).height(IntrinsicSize.Max)) {
                seen.forEachIndexed { i, c ->
                    // Already as that vision sees it, so the preview over the whole app is left off here.
                    val fill = c.toCompose()
                    Box(Modifier.weight(1f).fillMaxHeight().background(fill).padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelSmall, color = contentOn(fill), maxLines = 1, softWrap = false)
                    }
                }
            }
            Text(stringResource(R.string.chart_closest, gap.first + 1, gap.second + 1, deText(gap.de2000)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The pairs that clash, each with the kinds of vision they clash for, or a line saying there are none. */
@Composable
private fun Clashes(colours: List<Colour>, spread: Spread) {
    val cc = LocalChromaColors.current
    val clashes = remember(spread) { spread.clashes().groupBy { it.first to it.second } }
    val below = ChartColours.CLASH.roundToInt()
    ToolHeading(R.string.chart_clash)
    if (clashes.isEmpty()) {
        SaidNote(stringResource(R.string.chart_clash_none, below), stringResource(R.string.chart_clash_none_said, below))
        return
    }
    for ((pair, gaps) in clashes) {
        val (i, j) = pair
        val name = stringResource(R.string.chart_clash_pair, i + 1, j + 1)
        val lines = gaps.map { stringResource(R.string.chart_clash_seen, visionName(it.vision), deText(it.de2000)) }
        val said = gaps.map { stringResource(R.string.chart_clash_seen_said, visionName(it.vision), deText(it.de2000)) }
        val all = (listOf(name) + said).joinToString(". ")
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = all },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Warning, null, Modifier.size(20.dp), tint = cc.warn)
            Box(Modifier.padding(start = 12.dp).size(28.dp).clip(SquircleShape(8.dp)).background(colours[i].shown()))
            Box(Modifier.padding(start = 4.dp).size(28.dp).clip(SquircleShape(8.dp)).background(colours[j].shown()))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                for (line in lines) Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    SaidNote(stringResource(R.string.chart_clash_note, below), stringResource(R.string.chart_clash_note_said, below))
}

/** A [ToolNote] with a sign in it that a screen reader would read badly, so it says [said] instead. */
@Composable
private fun SaidNote(text: String, said: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clearAndSetSemantics { contentDescription = said }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The schemes to choose from, side by side. The chosen one has a thicker edge and a bold name. */
@Composable
private fun SchemeRow(schemes: List<BrewerScheme>, chosen: BrewerScheme, n: Int, onPick: (BrewerScheme) -> Unit) {
    val focus = rememberChipFocus(chosen.name)
    ChipRow(Modifier.selectableGroup(), state = focus.scroll) {
        for (s in schemes) key(s.name) {
            val on = s.name == chosen.name
            Column(
                with(focus) { Modifier.chip(s.name) }.heightIn(min = 64.dp).clip(SquircleShape(12.dp))
                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, SquircleShape(12.dp))
                    .selectable(on, role = Role.RadioButton) { onPick(s) }
                    .padding(8.dp),
            ) {
                // Read from the start edge, as the list below it is.
                ColourStrip(s.colours(n).orEmpty(), Modifier.size(96.dp, 28.dp).clip(SquircleShape(8.dp)))
                Text(s.name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium))
            }
        }
    }
}

/** One of ColorBrewer's ratings, as a sign and a word. */
@Composable
private fun RatingRow(label: String, rating: BrewerRating) {
    val cc = LocalChromaColors.current
    val (icon, word, tint) = when (rating) {
        BrewerRating.YES -> Triple(Icons.Outlined.Check, R.string.chart_yes, cc.pass)
        BrewerRating.MAYBE -> Triple(Icons.Outlined.Warning, R.string.chart_maybe, cc.warn)
        BrewerRating.NO -> Triple(Icons.Outlined.Close, R.string.chart_no, cc.fail)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = tint)
        Text(label, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(word), style = MaterialTheme.typography.labelLarge)
    }
}
