package com.wasimaster.wmchroma.ui.library

import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.HistoryItem
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.NameDialog
import com.wasimaster.wmchroma.ui.common.TabScaffold
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.kit.DragOrigin
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.dragSource
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DeleteSweep
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FileOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PushPin
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Search
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Palettes and history: what the person has kept, and everything they have picked. */
@Composable
fun LibraryScreen(open: (String) -> Unit) {
    val host = LocalHost.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val cleared = stringResource(R.string.history_cleared)
    val short = com.wasimaster.wmchroma.ui.common.LocalRoom.current.short
    TabScaffold(stringResource(R.string.tab_library), open, actions = {
        // Where the window is short the floating button would sit on the first palettes, so it moves up here.
        if (tab == 0 && short) IconButton(onClick = { creating = true }) { Icon(Icons.Outlined.Add, stringResource(R.string.new_palette)) }
        IconButton(onClick = { open("library/import") }) { Icon(Icons.Outlined.FileOpen, stringResource(R.string.import_title)) }
        if (tab == 1) IconButton(onClick = { host.change(cleared) { host.store.clearHistory() } }) { Icon(Icons.Outlined.DeleteSweep, stringResource(R.string.history_clear)) }
    }) {
        Column(Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.palettes)) })
                Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.history)) })
            }
            Box(Modifier.weight(1f)) {
                if (tab == 0) Palettes(open) else History()
                if (tab == 0 && !short) ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Outlined.Add, null) },
                    text = { Text(stringResource(R.string.new_palette)) },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
    }
    if (creating) NameDialog(stringResource(R.string.new_palette), "", onDismiss = { creating = false }) { name ->
        creating = false
        host.scope.launch {
            val id = withContext(Dispatchers.IO) { host.store.createPalette(name) }
            open("palette/$id")
        }
    }
}

@Composable
private fun Palettes(open: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    val palettes by rememberQuery(emptyList<Palette>(), query, tag) { it.palettes(tag, query) }
    val tags by rememberQuery(emptyList<String>()) { it.tags() }
    val motion = LocalMotion.current
    // One column on a phone; on a wider window the palettes sit side by side, each still a phone's width.
    val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan) = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Adaptive(340.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item(span = full) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text(stringResource(R.string.library_search)) },
            )
        }
        if (tags.isNotEmpty()) item(span = full) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tags) { t -> FilterChip(selected = tag == t, onClick = { tag = if (tag == t) null else t }, label = { Text(t) }) }
            }
        }
        if (palettes.isEmpty()) item(span = full) { EmptyNote(stringResource(if (query.isBlank() && tag == null) R.string.palettes_empty else R.string.palettes_none), Modifier.height(240.dp)) }
        gridItems(palettes, key = { it.id }) { p ->
            PaletteRow(p, Modifier.animateItem(fadeInSpec = motion.fadeIn(), placementSpec = motion.glide(), fadeOutSpec = motion.fadeOut())) { open("palette/${p.id}") }
        }
    }
}

@Composable
private fun PaletteRow(p: Palette, modifier: Modifier, onClick: () -> Unit) {
    val host = LocalHost.current
    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .dropTarget("palette-${p.id}", accept = { it.paletteId != p.id }) { o, _ -> host.write { host.store.addSwatch(p.id, o.colour) } }
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (p.pinned) Icon(Icons.Outlined.PushPin, stringResource(R.string.pinned), Modifier.size(16.dp).padding(end = 4.dp), tint = MaterialTheme.colorScheme.primary)
            Text(p.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(LocalContext.current.resources.getQuantityString(R.plurals.colours_n, p.swatches.size, p.swatches.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        if (p.swatches.isEmpty()) Box(Modifier.fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)).padding(0.dp)) {
            Text(stringResource(R.string.palette_empty_short), Modifier.align(Alignment.CenterStart), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else ColourStrip(p.swatches.map { it.colour }, Modifier.fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)))
        if (p.tags.isNotEmpty()) Text(p.tags.joinToString(" · "), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun History() {
    val host = LocalHost.current
    val p = host.prefs
    val context = LocalContext.current
    var source by rememberSaveable { mutableStateOf<Source?>(null) }
    val items by rememberQuery(emptyList<HistoryItem>(), source) { it.history(p[S.historyLimit], source) }
    val o = formatOptions(p)
    val removed = stringResource(R.string.removed)
    val added = stringResource(R.string.added_to_tray)
    val haptics = rememberHaptics()
    val days = items.groupBy { DateUtils.formatDateTime(context, it.ts, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL) }
    // On a tablet the day's rows stop at a width that still reads as one list.
    val gutter = com.wasimaster.wmchroma.ui.common.sideGutter(com.wasimaster.wmchroma.ui.common.LocalRoom.current.width, 720.dp)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = gutter, end = gutter, bottom = 24.dp)) {
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(source == null, { source = null }, label = { Text(stringResource(R.string.source_all)) }) }
                items(Source.entries.filter { it != Source.TOOL }) { s -> FilterChip(source == s, { source = if (source == s) null else s }, label = { Text(stringResource(sourceLabel(s))) }) }
            }
        }
        if (items.isEmpty()) item { EmptyNote(stringResource(R.string.history_empty), Modifier.height(240.dp)) }
        for ((day, list) in days) {
            item(key = "day-$day") { Text(day, Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
            items(list, key = { it.id }) { h ->
                // Swipe right to put the colour in the tray, left to remove it from history. The row
                // springs back either way; removal is offered back through Undo.
                val swipe = androidx.compose.material3.rememberSwipeToDismissBoxState()
                LaunchedEffect(swipe.currentValue) {
                    when (swipe.currentValue) {
                        androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> { host.addToTray(h.colour); haptics.confirm(); host.say(added); swipe.reset() }
                        androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> { haptics.confirm(); host.change(removed) { host.store.deleteHistory(h.id) }; swipe.reset() }
                        else -> {}
                    }
                }
                androidx.compose.material3.SwipeToDismissBox(
                    swipe,
                    backgroundContent = {
                        val toTray = swipe.dismissDirection == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd
                        Row(
                            Modifier.fillMaxSize().background(if (toTray) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (toTray) Arrangement.Start else Arrangement.End,
                        ) {
                            Text(stringResource(if (toTray) R.string.tray_add_short else R.string.delete), style = MaterialTheme.typography.labelLarge)
                        }
                    },
                ) {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Swatch(
                        h.colour,
                        Modifier.size(44.dp).dragSource({ DragOrigin(h.colour) }, onTap = { host.openDetail(h.colour) }, onHold = { host.openDetail(h.colour) }),
                        SquircleShape(12.dp),
                    )
                    Column(Modifier.weight(1f).padding(start = 12.dp).clickable { host.openDetail(h.colour) }) {
                        Text(Formats.Hex.write(h.colour, o), style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace))
                        Text("${stringResource(sourceLabel(h.source))} · ${DateFormat.getTimeFormat(context).format(java.util.Date(h.ts))}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { host.change(removed) { host.store.deleteHistory(h.id) } }) {
                        Icon(Icons.Outlined.DeleteSweep, stringResource(R.string.delete), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                }
            }
        }
    }
}

fun sourceLabel(s: Source) = when (s) {
    Source.EDITOR -> R.string.source_editor
    Source.CAMERA -> R.string.source_camera
    Source.PHOTO -> R.string.source_photo
    Source.SCREEN -> R.string.source_screen
    Source.PASTE -> R.string.source_paste
    Source.IMPORT -> R.string.source_import
    Source.SHARED -> R.string.source_shared
    Source.TOOL -> R.string.source_tool
}
