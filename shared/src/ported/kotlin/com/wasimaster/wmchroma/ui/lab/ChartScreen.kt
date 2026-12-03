// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ChartScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmchroma.res.pluralStringResource
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Kind as PaletteKind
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
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.CoachStep
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.MenuEntry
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
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Adjust
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Compress
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.HourglassEmpty
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Numbers
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SwapHoriz
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Warning
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val CHART_GUIDE = Guide(
    "chart", R.string.chart_title, R.string.chart_guide_what,
    listOf(
        R.string.chart_guide_modes, R.string.chart_guide_chart, R.string.chart_guide_colours, R.string.chart_guide_ordered,
        R.string.chart_guide_two_sided, R.string.chart_guide_categories, R.string.chart_guide_library, R.string.chart_guide_save,
    ),
    legend = { ChartLegend() },
)

val CHART_TOUR = listOf(
    CoachStep("chart-samples", R.string.chart_tour_chart_title, R.string.chart_tour_chart_body),
    CoachStep("chart-colours", R.string.chart_tour_colours_title, R.string.chart_tour_colours_body),
    CoachStep("chart-modes", R.string.chart_tour_modes_title, R.string.chart_tour_modes_body),
    CoachStep("chart-controls", R.string.chart_tour_controls_title, R.string.chart_tour_controls_body),
    CoachStep("chart-save", R.string.chart_tour_save_title, R.string.chart_tour_save_body),
)

/** What each mark on the colours means, drawn as it appears there. */
@Composable
private fun ChartLegend() {
    for ((icon, words) in listOf(
        Icons.Outlined.Adjust to R.string.chart_guide_marks_base,
        Icons.Outlined.Lock to R.string.chart_guide_marks_locked,
        Icons.Outlined.Warning to R.string.chart_guide_marks_clash,
        Icons.Outlined.Compress to R.string.chart_guide_marks_moved,
    )) LegendRow({ Icon(icon, null, Modifier.size(20.dp)) }, stringResource(words))
}

private enum class ChartMode(val id: String, val label: Int) {
    ORDERED("ordered", R.string.chart_ordered),
    TWO_SIDED("two-sided", R.string.chart_two_sided),
    CATEGORIES("categories", R.string.chart_categories),
    BETWEEN("between", R.string.chart_between),
    LIBRARY("library", R.string.chart_library),
}

/** The sheets an option can open. */
private enum class ChartSheet { DIRECTION, ENDS, PATH, SHOWN, APART, VALUES, CREDIT }

/**
 * What a mode made: its colours, the charts they suit and the name they are saved under. [base]
 * is the place of the base colour when it is one of them, and [moved] the places that had to be
 * moved into sRGB.
 */
private class Made(val look: ChartLook, val colours: List<Colour>, val title: String, val base: Int = -1, val moved: Set<Int> = emptySet())

/** The category colours found for [slots] and [seed]. */
private class Found(val slots: List<Colour?>, val seed: Long, val categories: Categories)

/** The most of the Lab's colours an ordered ramp goes through: more only make its hue wander. */
private const val RAMP_COLOURS = 5

/** The stage's share of the window: its buttons, a chart, two rows of colours and the tabs. */
private const val STAGE = 0.46f

private val LIGHT_MIDDLE = Colour(Space.OKLCH, 0.96, 0.0, Double.NaN)
private val DARK_MIDDLE = Colour(Space.OKLCH, 0.25, 0.0, Double.NaN)

private val PATHS = listOf(
    HuePath.SHORTER to R.string.hue_shorter, HuePath.LONGER to R.string.hue_longer,
    HuePath.INCREASING to R.string.hue_increasing, HuePath.DECREASING to R.string.hue_decreasing,
)

private val TYPES = listOf(
    BrewerType.SEQUENTIAL to R.string.chart_ordered, BrewerType.DIVERGING to R.string.chart_two_sided, BrewerType.QUALITATIVE to R.string.chart_categories,
)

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

/**
 * Colours for charts: ramps with even lightness for amounts, categories kept as far apart as a
 * search can get them to typical vision and to colour-vision deficiency, the steps between two
 * colours, and ColorBrewer's schemes. They stay in view on a sample chart, and under it as a
 * strip, while the controls change them.
 */
@Composable
fun ChartScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val base = host.lab.base.copy(alpha = 1.0)
    val set = host.lab.set.map { it.copy(alpha = 1.0) }
    var modeId by rememberSaveable { mutableStateOf(ChartMode.ORDERED.id) }
    val mode = ChartMode.entries.firstOrNull { it.id == modeId } ?: ChartMode.ORDERED
    // How the sample chart looks. Each mode, and each type in the Library, keeps the chart chosen for it.
    var numbers by rememberSaveable { mutableStateOf(true) }
    var dark by rememberSaveable { mutableStateOf(false) }
    var chartsText by rememberSaveable { mutableStateOf("") }
    var sheetName by rememberSaveable { mutableStateOf<String?>(null) }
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
        // Tapping through several counts asks for each; only the one it stops on is searched.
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
    val only = ChartRating.entries.filter { it.name in onlyText.split(',') }
    val schemes = ofType.filter { s -> n in s.classes && only.all { it.of(s, n) == BrewerRating.YES } }
    val scheme = schemes.firstOrNull { it.name == schemeName } ?: schemes.firstOrNull()

    val made: Made = when (mode) {
        ChartMode.ORDERED -> {
            val through = if (several) set.take(RAMP_COLOURS) else listOf(base)
            val ramp = remember(through, steps) { ChartColours.sequential(through, steps) }
            val shown = if (darkFirst) ramp.reversed() else ramp
            val at = if (through.size == 1) shown.indexOfFirst { Formats.Hex.write(it) == Formats.Hex.write(base) } else -1
            Made(ChartLook.ORDERED, shown, stringResource(R.string.chart_name_ordered, Formats.Hex.write(through.first())), base = at)
        }
        ChartMode.TWO_SIDED -> {
            val ramp = remember(low, middle, high, steps, matched) { ChartColours.diverging(low, middle, high, steps, matched) }
            Made(ChartLook.TWO_SIDED, ramp, stringResource(R.string.chart_name_two_sided, Formats.Hex.write(low), Formats.Hex.write(high)))
        }
        ChartMode.CATEGORIES ->
            Made(ChartLook.CATEGORIES, found?.categories?.colours.orEmpty(), stringResource(R.string.chart_name_categories, found?.slots?.size ?: count))
        ChartMode.BETWEEN -> {
            val ramp = remember(first, last, steps, path) { ChartColours.between(first, last, steps, path) }
            Made(
                ChartLook.ORDERED, ramp.map { it.colour }, stringResource(R.string.chart_name_between, Formats.Hex.write(first), Formats.Hex.write(last)),
                moved = ramp.indices.filter { ramp[it].mapped }.toSet(),
            )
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
    // For each colour that clashes, the numbers of the ones it clashes with.
    val alike = remember(spread) {
        spread?.clashes().orEmpty().flatMap { listOf(it.first to it.second, it.second to it.first) }.distinct().sortedBy { it.second }.groupBy({ it.first }, { it.second + 1 })
    }
    val baseMark = ChartMark(Icons.Outlined.Adjust, stringResource(R.string.base))
    val lockedMark = ChartMark(Icons.Outlined.Lock, stringResource(R.string.gen_locked))
    val movedMark = ChartMark(Icons.Outlined.Compress, stringResource(R.string.chart_moved))
    val marks = colours.indices.associateWith { i ->
        listOfNotNull(
            if (i == made.base) baseMark else null,
            if (inCategories && i in locked) lockedMark else null,
            if (i in made.moved) movedMark else null,
            alike[i]?.let { ChartMark(Icons.Outlined.Warning, stringResource(R.string.chart_mixed_up, it.joinToString(", "))) },
        )
    }
    val chartKey = if (mode == ChartMode.LIBRARY) "${mode.id}-${type.name}" else mode.id
    val charts = remember(chartsText) { chartsText.split(';').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') } }
    val chart = ChartType.entries.firstOrNull { it.name == charts[chartKey] } ?: made.look.opensOn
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
    fun edit(place: String) { editing = place; haptics.click() }
    fun open(sheet: ChartSheet) { sheetName = sheet.name; haptics.click() }

    // Details and the colour chooser open in place of a sheet: details would be behind it.
    val places = if (!inCategories) null else ChartPlaces(
        locked.keys, ready = !searching,
        onEdit = { sheetName = null; edit("category-$it") },
        onLock = { i ->
            if (i in locked) lock(locked - i, search = false) else colours.getOrNull(i)?.let { lock(locked + (i to it), search = false) }
            haptics.click()
        },
    )

    val menu: List<MenuEntry> = listOfNotNull(
        MenuEntry.Item(stringResource(if (numbers) R.string.chart_numbers_hide else R.string.chart_numbers_show), Icons.Outlined.Numbers) { numbers = !numbers; haptics.tick() },
        if (inCategories) MenuEntry.Divider else null,
        if (inCategories) MenuEntry.Item(stringResource(R.string.chart_lock_set), Icons.Outlined.Lock, enabled = !searching && set.isNotEmpty()) {
            haptics.click()
            val kept = set.take(ChartColours.MAX_CATEGORIES)
            count = maxOf(count, kept.size)
            lock(kept.withIndex().associate { it.index to it.value }, search = true)
        } else null,
        if (inCategories) MenuEntry.Item(stringResource(R.string.chart_unlock_all), Icons.Outlined.LockOpen, enabled = !searching && (0 until count).any { it in locked }) {
            haptics.click(); lock(emptyMap(), search = false)
        } else null,
    )

    // With a pane to itself, the stage leaves the tabs to the controls.
    val apart = LocalRoom.current.apart
    val scope = rememberCoroutineScope()
    val top = remember { BringIntoViewRequester() }
    val tabs: @Composable () -> Unit = {
        SecondaryScrollableTabRow(mode.ordinal, Modifier.fillMaxWidth().coachTarget("chart-modes"), edgePadding = 12.dp) {
            for (m in ChartMode.entries) Tab(mode == m, {
                haptics.tick()
                modeId = m.id
                // Each mode opens at its first control, not where the last one was scrolled to.
                scope.launch { top.bringIntoView() }
            }, text = { Text(stringResource(m.label)) })
        }
    }
    val valuesTitle = stringResource(
        when (mode) {
            ChartMode.CATEGORIES -> R.string.chart_values_locks
            ChartMode.LIBRARY -> R.string.chart_ratings_values
            ChartMode.ORDERED, ChartMode.TWO_SIDED, ChartMode.BETWEEN -> R.string.chart_values
        },
    )

    LabScaffold(stringResource(R.string.chart_title), onBack, guide = CHART_GUIDE, tour = CHART_TOUR, base = true, set = true, menu = menu) {
        ToolStage(
            stage = { m ->
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val room = maxWidth
                    // With no limit on its height, the stage is scrolling with the controls, so it
                    // can be as tall as the colours need.
                    val pinned = constraints.hasBoundedHeight
                    Column(if (pinned) m else Modifier.fillMaxWidth()) {
                        ChartPicture(
                            colours, made.look, chart, dark, both = room >= 480.dp, numbers = numbers,
                            empty = stringResource(if (mode == ChartMode.LIBRARY) R.string.chart_no_scheme else R.string.working),
                            onType = { chartsText = (charts + (chartKey to it.name)).entries.joinToString(";") { (k, v) -> "$k=$v" }; haptics.tick() },
                            onDark = { dark = it; haptics.tick() },
                            onCredit = if (mode == ChartMode.LIBRARY) ({ open(ChartSheet.CREDIT) }) else null,
                            modifier = (if (pinned) Modifier.weight(1f) else Modifier.height(240.dp)).coachTarget("chart-samples"),
                        )
                        ChartStrip(colours, marks, places, room, Modifier.coachTarget("chart-colours"))
                        if (!apart) tabs()
                    }
                }
            },
            share = STAGE,
            actions = {
                val names = List(colours.size) { "${it + 1}" }
                val ready = !searching && colours.isNotEmpty()
                // Equal shares and less padding leave both their words in a large font.
                val inside = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                Button(
                    onClick = {
                        haptics.confirm()
                        host.write { host.store.createPalette(made.title, colours, names = names, kind = if (made.look == ChartLook.CATEGORIES) PaletteKind.PALETTE else PaletteKind.SCALE) }
                        host.say(saved)
                    },
                    Modifier.weight(1f).coachTarget("chart-save"), enabled = ready, shape = Corners.pill, contentPadding = inside,
                ) { Text(stringResource(R.string.save_as_palette), textAlign = TextAlign.Center) }
                TrayButton({ colours }, Modifier.weight(1f), names = { names }) { click ->
                    FilledTonalButton(onClick = click, Modifier.fillMaxWidth(), enabled = ready, shape = Corners.pill, contentPadding = inside) {
                        Text(stringResource(R.string.add_all_to_tray), textAlign = TextAlign.Center)
                    }
                }
            },
        ) {
            Spacer(Modifier.height(1.dp).bringIntoViewRequester(top))
            if (apart) tabs()
            Column(Modifier.fillMaxWidth().coachTarget("chart-controls").padding(top = 8.dp)) {
                when (mode) {
                    ChartMode.ORDERED -> {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            SegmentedButton(!several, { fromSet = false; haptics.tick() }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.chart_from_base)) }
                            SegmentedButton(several, { fromSet = true; haptics.tick() }, SegmentedButtonDefaults.itemShape(1, 2), enabled = set.size > 1) { Text(stringResource(R.string.chart_from_set)) }
                        }
                        if (several && set.size > RAMP_COLOURS) ToolNote(stringResource(R.string.chart_from_set_first, RAMP_COLOURS))
                        StepCount(steps) { steps = it; haptics.tick() }
                        OptionRow(stringResource(R.string.chart_direction), stringResource(if (darkFirst) R.string.chart_dark_first else R.string.chart_light_first)) { open(ChartSheet.DIRECTION) }
                        OptionRow(valuesTitle, stringResource(R.string.chart_lightness, chartLightness(colours.first()), chartLightness(colours.last()))) { open(ChartSheet.VALUES) }
                    }
                    ChartMode.TWO_SIDED -> {
                        EndRow(Modifier.padding(horizontal = 16.dp)) {
                            EndSwatch(stringResource(R.string.chart_low), low, Modifier.weight(1f)) { edit("low") }
                            EndSwatch(stringResource(R.string.chart_middle), middle, Modifier.weight(1f)) { edit("middle") }
                            EndSwatch(stringResource(R.string.chart_high), high, Modifier.weight(1f)) { edit("high") }
                        }
                        StepCount(steps) { steps = it; haptics.tick() }
                        val centre = when (middle) {
                            LIGHT_MIDDLE -> stringResource(R.string.chart_middle_light)
                            DARK_MIDDLE -> stringResource(R.string.chart_middle_dark)
                            else -> stringResource(R.string.chart_middle_own, Formats.Hex.write(middle))
                        }
                        OptionRow(stringResource(R.string.chart_ends), stringResource(if (matched) R.string.chart_ends_matched else R.string.chart_ends_own, centre)) { open(ChartSheet.ENDS) }
                        OptionRow(valuesTitle, stringResource(R.string.chart_lightness_arms, chartLightness(colours.first()), chartLightness(middle), chartLightness(colours.last()))) { open(ChartSheet.VALUES) }
                    }
                    ChartMode.CATEGORIES -> {
                        CountRow(stringResource(R.string.chart_colours), count, ChartColours.MIN_CATEGORIES..ChartColours.MAX_CATEGORIES) { count = it; keepLocked(); haptics.tick() }
                        FilledTonalButton(
                            onClick = { haptics.click(); seed++; keepLocked() },
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            enabled = !searching && (0 until count).any { it !in locked }, shape = Corners.pill,
                        ) { Text(stringResource(R.string.chart_new)) }
                        VerdictRow(spread, searching) { open(ChartSheet.APART) }
                        OptionRow(valuesTitle, stringResource(R.string.chart_locked_n, (0 until count).count { it in locked }, count)) { open(ChartSheet.VALUES) }
                    }
                    ChartMode.BETWEEN -> {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                            // Their words keep to the outer sides, clear of the swap button.
                            EndRow {
                                EndSwatch(stringResource(R.string.chart_start), first, Modifier.weight(1f), PaddingValues(start = 12.dp, top = 12.dp, end = 28.dp, bottom = 12.dp)) { edit("from") }
                                EndSwatch(stringResource(R.string.chart_end), last, Modifier.weight(1f), PaddingValues(start = 28.dp, top = 12.dp, end = 12.dp, bottom = 12.dp), Alignment.End) { edit("to") }
                            }
                            FilledTonalIconButton(onClick = {
                                haptics.click()
                                fromText = writeColour(last); toText = writeColour(first)
                            }) { Icon(Icons.Outlined.SwapHoriz, stringResource(R.string.swap)) }
                        }
                        StepCount(steps) { steps = it; haptics.tick() }
                        OptionRow(stringResource(R.string.chart_path), stringResource(PATHS.first { it.first == path }.second)) { open(ChartSheet.PATH) }
                        OptionRow(
                            valuesTitle,
                            if (made.moved.isEmpty()) stringResource(R.string.chart_moved_none) else stringResource(R.string.chart_moved_n, made.moved.size, colours.size),
                            lead = if (made.moved.isEmpty()) null else ({ Icon(Icons.Outlined.Compress, null) }),
                        ) { open(ChartSheet.VALUES) }
                    }
                    ChartMode.LIBRARY -> {
                        if (scheme == null) {
                            NoScheme { onlyText = ""; haptics.click() }
                        } else SchemeRow(schemes, scheme, n) { schemeName = it.name; haptics.tick() }
                        CountRow(stringResource(R.string.chart_classes), n, BrewerScheme.FEWEST..most) { classes = it; haptics.tick() }
                        val shownAs = listOf(stringResource(TYPES.first { it.first == type }.second)) + only.map { stringResource(it.label) }
                        OptionRow(stringResource(R.string.chart_shown), shownAs.joinToString(", ")) { open(ChartSheet.SHOWN) }
                        if (spread != null) VerdictRow(spread, searching = false) { open(ChartSheet.APART) }
                        if (scheme != null) {
                            val good = ChartRating.entries.filter { it.of(scheme, n) == BrewerRating.YES }.map { stringResource(it.label) }
                            OptionRow(valuesTitle, if (good.isEmpty()) stringResource(R.string.chart_rated_none) else good.joinToString(", ")) { open(ChartSheet.VALUES) }
                        }
                    }
                }
            }
        }
    }

    val close = { sheetName = null }
    when (ChartSheet.entries.firstOrNull { it.name == sheetName }) {
        null -> Unit
        ChartSheet.DIRECTION -> OptionSheet(stringResource(R.string.chart_direction), close) {
            val lightFirst = if (darkFirst) colours.reversed() else colours
            Column(Modifier.selectableGroup()) {
                ChartChoice(stringResource(R.string.chart_light_first), !darkFirst, lightFirst) { darkFirst = false; haptics.tick(); close() }
                ChartChoice(stringResource(R.string.chart_dark_first), darkFirst, lightFirst.reversed()) { darkFirst = true; haptics.tick(); close() }
            }
        }
        // This one stays open, since its two options work together.
        ChartSheet.ENDS -> OptionSheet(stringResource(R.string.chart_ends), close, preview = { ChartPreview(colours) }) {
            Column(Modifier.selectableGroup()) {
                ChartChoice(stringResource(R.string.chart_middle_light), middle == LIGHT_MIDDLE, remember(low, high, steps, matched) { ChartColours.diverging(low, LIGHT_MIDDLE, high, steps, matched) }) { middleText = ""; haptics.tick() }
                ChartChoice(stringResource(R.string.chart_middle_dark), middle == DARK_MIDDLE, remember(low, high, steps, matched) { ChartColours.diverging(low, DARK_MIDDLE, high, steps, matched) }) { middleText = writeColour(DARK_MIDDLE); haptics.tick() }
            }
            // One switch, label and all: the row is what a screen reader and a tap both toggle.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(matched, role = Role.Switch) { matched = it; haptics.tick() }.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.chart_matched), Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleSmall)
                Switch(matched, null)
            }
        }
        ChartSheet.PATH -> OptionSheet(stringResource(R.string.chart_path), close) {
            Column(Modifier.selectableGroup()) {
                for ((p, label) in PATHS) {
                    val ramp = remember(first, last, steps, p) { ChartColours.between(first, last, steps, p).map { it.colour } }
                    ChartChoice(stringResource(label), path == p, ramp) { pathName = p.name; haptics.tick(); close() }
                }
            }
        }
        ChartSheet.SHOWN -> OptionSheet(stringResource(R.string.chart_shown), close, preview = if (colours.isEmpty()) null else ({ ChartPreview(colours) })) {
            if (scheme == null) NoScheme { onlyText = ""; haptics.click() }
            ToolHeading(R.string.chart_type)
            ChartChips { for ((t, label) in TYPES) ChartChip(label, type == t) { typeName = t.name; haptics.tick() } }
            ToolHeading(R.string.chart_only)
            ChartChips {
                for (r in ChartRating.entries) ChartChip(r.label, r in only) {
                    onlyText = (if (r in only) only - r else only + r).joinToString(",") { it.name }
                    haptics.tick()
                }
            }
        }
        ChartSheet.APART -> OptionSheet(stringResource(R.string.chart_apart), close) { ChartApart(colours, spread.takeIf { !searching }) }
        ChartSheet.VALUES -> OptionSheet(valuesTitle, close) {
            if (mode == ChartMode.LIBRARY && scheme != null) {
                ToolHeading(R.string.chart_ratings)
                for (r in ChartRating.entries) ChartRatingRow(stringResource(r.label), r.of(scheme, n))
                ToolHeading(R.string.chart_values)
            }
            ChartValueList(colours, marks, places) { close(); haptics.click(); host.openDetail(it) }
        }
        ChartSheet.CREDIT -> OptionSheet(stringResource(R.string.chart_brewer), close) {
            for (words in listOf(R.string.chart_brewer_what, R.string.chart_credit)) Text(stringResource(words), Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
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

@Composable
private fun StepCount(steps: Int, onChange: (Int) -> Unit) =
    CountRow(stringResource(R.string.chart_colours), steps, ChartColours.MIN_STEPS..ChartColours.MAX_STEPS, onChange = onChange)

/** The colours a ramp is made from, touching. */
@Composable
private fun EndRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val shape = SquircleShape(16.dp)
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Max).clip(shape).border(1.dp, Color.Black.copy(alpha = 0.12f), shape), content = content)
}

/** One end of a ramp, or its middle, on its own colour: tap to choose another. */
@Composable
private fun EndSwatch(
    label: String,
    colour: Colour,
    modifier: Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
    side: Alignment.Horizontal = Alignment.Start,
    onTap: () -> Unit,
) {
    val fill by animateColorAsState(colour.shown(), LocalMotion.current.glide(), label = "end")
    val ink = contentOn(fill)
    // Which end, then the colour: the value alone would not say which it is.
    val said = stringResource(R.string.chart_end_said, label, spoken(LocalHost.current.prefs, colour, nameOf(colour)))
    Column(
        modifier.fillMaxHeight().heightIn(min = 64.dp).background(fill)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.lab_set_change), onClick = onTap)
            .semantics { contentDescription = said }
            .padding(padding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = side,
    ) {
        Text(label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium, color = ink)
        Text(Formats.Hex.write(colour), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = ink)
    }
}

/** Whether every two categories can be told apart, read out when it changes. The rest is a tap away. */
@Composable
private fun VerdictRow(spread: Spread?, searching: Boolean, onClick: () -> Unit) {
    val cc = LocalChromaColors.current
    val pairs = remember(spread) { spread?.clashes()?.distinctBy { it.first to it.second }?.size }
    val working = searching || pairs == null
    val text = when {
        searching || pairs == null -> stringResource(R.string.working)
        pairs == 0 -> stringResource(R.string.chart_apart_all)
        else -> pluralStringResource(R.plurals.chart_apart_alike, pairs, pairs)
    }
    OptionRow(
        stringResource(R.string.chart_apart), text,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        lead = {
            when {
                working -> Icon(Icons.Outlined.HourglassEmpty, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                pairs == 0 -> Icon(Icons.Outlined.Check, null, tint = cc.pass)
                else -> Icon(Icons.Outlined.Warning, null, tint = cc.warn)
            }
        },
        onClick = onClick,
    )
}

/** Says no scheme passes the ratings chosen, and clears them. There is always one without them. */
@Composable
private fun NoScheme(onClear: () -> Unit) {
    ToolNote(stringResource(R.string.chart_none_match))
    TextButton(onClick = onClear, Modifier.padding(horizontal = 8.dp)) { Text(stringResource(R.string.chart_clear)) }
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
                // Read from the start edge, as the colours under the chart are.
                ColourStrip(s.colours(n).orEmpty(), Modifier.size(96.dp, 28.dp).clip(SquircleShape(8.dp)))
                Text(s.name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium))
            }
        }
    }
}
