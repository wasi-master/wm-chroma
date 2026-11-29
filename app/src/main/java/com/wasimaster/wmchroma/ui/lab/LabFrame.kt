package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.ui.common.sharedPiece
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.RequestTour
import com.wasimaster.wmchroma.ui.common.CoachStep
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.HistoryItem
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Generator
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.NestedMenu
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.common.wallpaperColours
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.HelpOutline
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ArrowDropDown
import androidx.compose.foundation.layout.widthIn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Adjust
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronLeft
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.History
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Inventory2
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Palette as PaletteIcon
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PlaylistAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Today
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Wallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import com.wasimaster.wmchroma.ui.kit.Corners

/**
 * How to use one tool, shown as a sheet: a line on what it is for, then the steps, and for
 * pictures that need it, what each mark means. Opened by the ? in the tool's bar, and once on
 * its own the first time the tool is opened.
 */
data class Guide(val id: String, @StringRes val title: Int, @StringRes val what: Int, val steps: List<Int>, val legend: (@Composable () -> Unit)? = null)

/**
 * A Lab tool's frame: its bar with the base colour chip (for tools grown from one colour), a ?
 * for the guide and a menu of grouped actions; under it, the Lab's colour set for tools that
 * work on several colours.
 */
@Composable
fun LabScaffold(
    title: String,
    onBack: () -> Unit,
    guide: Guide? = null,
    tour: List<CoachStep> = emptyList(),
    actionCount: Int = 0,
    base: Boolean = false,
    set: Boolean = false,
    menu: List<MenuEntry> = emptyList(),
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
    val host = LocalHost.current
    val lab = host.lab
    LaunchedEffect(Unit) { lab.load() }
    var help by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    // The first time a tool opens, a tour points out its parts; the ? holds the whole guide.
    if (guide != null) RequestTour("coach_${guide.id}", tour + listOfNotNull(
        if (base) CoachStep("lab-base", R.string.coach_lab_base_title, R.string.coach_lab_base_body) else null,
        if (set) CoachStep("lab-set", R.string.coach_lab_set_title, R.string.coach_lab_set_body) else null,
        CoachStep("lab-help", R.string.coach_lab_help_title, R.string.coach_lab_help_body),
    ))
    // The base colour's hex shows when the title leaves room for it; a long title keeps only the swatch.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val titleStyle = MaterialTheme.typography.titleLarge
    val density = androidx.compose.ui.platform.LocalDensity.current
    val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val titleW = with(density) { measurer.measure(title, titleStyle, maxLines = 1).size.width.toDp() }
    val icons = actionCount + (if (guide != null) 1 else 0) + (if (menu.isNotEmpty()) 1 else 0)
    val showHex = titleW + 72.dp + 40.dp * icons + 128.dp <= screenW
    ToolScaffold(title, onBack, actions = {
        actions()
        if (base) BaseChip(Modifier.coachTarget("lab-base"), showHex = showHex)
        if (guide != null) IconButton(onClick = { help = true }, Modifier.size(40.dp).coachTarget("lab-help")) { Icon(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.guide_open)) }
        if (menu.isNotEmpty()) Box {
            IconButton(onClick = { more = true }, Modifier.size(40.dp)) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more)) }
            NestedMenu(more, { more = false }, menu)
        }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(end = 4.dp))
    }) {
        Column(Modifier.fillMaxSize()) {
            if (set) ColourSetBar(Modifier.coachTarget("lab-set"))
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
    if (help && guide != null) GuideSheet(guide) { help = false }
}

/** Takes a colour a capture screen sent back for a slot whose key starts with [prefix], once. */
@Composable
fun CollectedEffect(prefix: String, onColour: (String, Colour) -> Unit) {
    val host = LocalHost.current
    val got = host.collected
    LaunchedEffect(got) {
        if (got != null && got.first.startsWith(prefix)) { host.collected = null; onColour(got.first, got.second) }
    }
    // Back from a capture screen with nothing sent: stop waiting, so later captures go to Pick.
    LaunchedEffect(Unit) {
        if (host.collected == null && host.collecting?.key?.startsWith(prefix) == true) host.collecting = null
    }
}

/** The Lab's base colour as a chip: tap to choose another from anywhere. */
@Composable
fun BaseChip(modifier: Modifier = Modifier, showHex: Boolean = true) {
    val host = LocalHost.current
    val lab = host.lab
    val haptics = rememberHaptics()
    var choosing by remember { mutableStateOf(false) }
    val fill by animateColorAsState(lab.base.shown(), LocalMotion.current.glide(), label = "base")
    val hex = Formats.Hex.write(lab.base)
    val said = stringResource(R.string.lab_base_said, spoken(host.prefs, lab.base, nameOf(lab.base)))
    Row(
        // The chip and its swatch move from the Lab's bar into a tool's, losing the hex there when the title needs the room.
        modifier.padding(horizontal = 2.dp).sharedPiece("base-chip", remeasure = true).clip(SquircleShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClickLabel = stringResource(R.string.lab_base_change)) { haptics.click(); choosing = true }
            .padding(start = 4.dp, end = if (showHex) 10.dp else 4.dp, top = 4.dp, bottom = 4.dp)
            .semantics { contentDescription = said },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.sharedPiece("base-swatch").size(28.dp).clip(SquircleShape(9.dp)).background(fill).border(1.dp, Color.Black.copy(alpha = 0.12f), SquircleShape(9.dp)))
        if (showHex) Text(hex, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium))
    }
    val title = stringResource(R.string.lab_base_title)
    if (choosing) ColourChooser(title, lab.base, "lab-base", { choosing = false }) { lab.changeBase(it) }
    CollectedEffect("lab-base") { _, c -> lab.changeBase(c) }
}

/**
 * The Lab's set of colours, under the bar of the tools that use several: tap one to change,
 * move or remove it, + to add one, and the list button to load a whole set at once.
 */
@Composable
fun ColourSetBar(modifier: Modifier = Modifier) {
    val host = LocalHost.current
    val lab = host.lab
    val haptics = rememberHaptics()
    val context = LocalContext.current
    var menuFor by remember { mutableStateOf<Int?>(null) }
    var choosing by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(false) }
    val tray by rememberQuery(emptyList<Swatch>()) { it.swatches(it.trayId) }
    val palettes by rememberQuery(emptyList<Palette>()) { s -> s.palettes().filter { it.swatches.size >= 2 }.take(20) }
    val captured by rememberQuery(emptyList<HistoryItem>()) { s -> s.history(80).filter { it.source == Source.CAMERA || it.source == Source.PHOTO || it.source == Source.SCREEN } }
    val loaded = stringResource(R.string.lab_set_loaded)
    val untitled = stringResource(R.string.lab_palette_untitled)
    val trayShort = stringResource(R.string.lab_tray_short)
    fun load(cs: List<Colour>, label: String) { if (cs.isNotEmpty()) { lab.replaceAll(cs, label); haptics.confirm(); host.say(loaded) } }
    val sourceName = when (val src = lab.source) {
        is LabSource.Loose -> src.label
        is LabSource.Stored -> if (lab.madeUp) stringResource(R.string.lab_source_made) else src.name ?: stringResource(R.string.chooser_tray)
    }
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Where the colours come from: tap to take them from somewhere else.
            Box {
                Row(
                    Modifier.padding(start = 12.dp).clip(SquircleShape(10.dp)).clickable(onClickLabel = stringResource(R.string.lab_set_load)) { loading = true }
                        .padding(horizontal = 6.dp, vertical = 8.dp).widthIn(max = 110.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(sourceName, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                NestedMenu(loading, { loading = false }, listOfNotNull(
                    // With fewer than two colours in it the tray cannot be the set, so the Lab makes one
                    // from the base colour instead; choosing the tray then says why rather than nothing.
                    MenuEntry.Item(stringResource(R.string.lab_load_tray), Icons.Outlined.Inventory2) {
                        lab.useTray()
                        if (tray.size < 2) { haptics.reject(); host.say(trayShort) } else haptics.click()
                    },
                    MenuEntry.Sub(stringResource(R.string.lab_load_palette), Icons.Outlined.PaletteIcon, enabled = palettes.isNotEmpty(), children = palettes.map { p ->
                        MenuEntry.Item(p.name.ifBlank { untitled }, Icons.Outlined.PaletteIcon) { lab.usePalette(p.id, p.name); haptics.click() }
                    }),
                    MenuEntry.Divider,
                    MenuEntry.Item(stringResource(R.string.lab_load_wallpaper), Icons.Outlined.Wallpaper) { load(wallpaperColours(context).take(LAB_MAX), context.getString(R.string.lab_load_wallpaper)) },
                    MenuEntry.Item(stringResource(R.string.lab_load_captured), Icons.Outlined.Colorize, enabled = captured.isNotEmpty()) { load(captured.map { it.colour }.distinctBy { Formats.Hex.write(it) }.take(8), context.getString(R.string.lab_load_captured)) },
                    MenuEntry.Item(stringResource(R.string.lab_load_history), Icons.Outlined.History) {
                        host.scope.launch {
                            load(withContext(Dispatchers.IO) { host.store.history(60).map { it.colour }.distinctBy { Formats.Hex.write(it) }.take(8) }, context.getString(R.string.lab_load_history))
                        }
                    },
                    MenuEntry.Item(stringResource(R.string.lab_load_daily), Icons.Outlined.Today) { load(Generator.daily(LocalDate.now().toEpochDay()), context.getString(R.string.lab_load_daily)) },
                ))
            }
            ChipRow(Modifier.weight(1f).padding(vertical = 8.dp), padding = 8.dp, spacing = 6.dp) {
                lab.set.forEachIndexed { i, c ->
                    Box {
                        val said = spoken(host.prefs, c, nameOf(c))
                        Box(
                            Modifier.size(36.dp).clip(SquircleShape(10.dp)).background(c.shown())
                                .border(1.dp, Color.Black.copy(alpha = 0.12f), SquircleShape(10.dp))
                                .clickable(onClickLabel = stringResource(R.string.lab_set_options)) { haptics.click(); menuFor = i }
                                .semantics { contentDescription = said },
                        )
                        NestedMenu(menuFor == i, { menuFor = null }, listOfNotNull(
                            MenuEntry.Item(stringResource(R.string.lab_set_change), Icons.Outlined.Edit) { choosing = i },
                            MenuEntry.Item(stringResource(R.string.lab_set_make_base), Icons.Outlined.Adjust) { lab.changeBase(c) },
                            if (i > 0) MenuEntry.Item(stringResource(R.string.move_left), Icons.Outlined.ChevronLeft) { lab.move(i, i - 1) } else null,
                            if (i < lab.set.lastIndex) MenuEntry.Item(stringResource(R.string.move_right), Icons.Outlined.ChevronRight) { lab.move(i, i + 1) } else null,
                            MenuEntry.Divider,
                            MenuEntry.Item(stringResource(R.string.lab_set_remove), Icons.Outlined.Delete, enabled = lab.set.size > 1, danger = true) { lab.remove(i) },
                        ))
                    }
                }
                if (lab.set.size < LAB_MAX) Box(
                    Modifier.size(36.dp).clip(SquircleShape(10.dp)).border(1.5.dp, MaterialTheme.colorScheme.outline, SquircleShape(10.dp))
                        .clickable(onClickLabel = stringResource(R.string.lab_set_add)) { haptics.click(); choosing = -1 },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Add, stringResource(R.string.lab_set_add), Modifier.size(20.dp)) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
    val which = choosing
    if (which != null) {
        val title = stringResource(if (which < 0) R.string.lab_set_add else R.string.lab_set_change)
        ColourChooser(title, lab.set.getOrNull(which) ?: lab.base, "lab-set-$which", { choosing = null }) { c ->
            if (which < 0) lab.add(c) else lab.replace(which, c)
        }
    }
    CollectedEffect("lab-set-") { key, c ->
        val i = key.removePrefix("lab-set-").toIntOrNull() ?: -1
        if (i < 0) lab.add(c) else lab.replace(i, c)
    }
}

/** The guide for a tool, as a sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideSheet(guide: Guide, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(stringResource(guide.title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(guide.what), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
            if (guide.legend != null) {
                Text(stringResource(R.string.guide_reading), Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                guide.legend.invoke()
            }
            if (guide.steps.isNotEmpty()) {
                Text(stringResource(R.string.guide_how), Modifier.padding(top = 20.dp, bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                guide.steps.forEachIndexed { i, s ->
                    // The number and its step are read as one.
                    Row(Modifier.padding(vertical = 6.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(26.dp).clip(SquircleShape(9.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Text(stringResource(s), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Button(onClick = onDismiss, Modifier.padding(top = 20.dp).align(Alignment.End), shape = Corners.pill) { Text(stringResource(R.string.guide_done)) }
        }
    }
}

/** One mark of a picture and what it means, for a guide's legend. */
@Composable
fun LegendRow(mark: @Composable () -> Unit, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { mark() }
        Text(text, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
