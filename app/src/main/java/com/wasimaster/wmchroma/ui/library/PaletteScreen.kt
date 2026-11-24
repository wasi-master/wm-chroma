package com.wasimaster.wmchroma.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.NameDialog
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.kit.DragOrigin
import com.wasimaster.wmchroma.ui.kit.LocalDrag
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.dragSource
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.NestedMenu
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Code
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ColorLens
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DragIndicator
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DriveFileRenameOutline
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Inventory2
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Layers
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LightMode
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Opacity
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PushPin
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Sell
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Share
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Sort
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SortByAlpha
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert
import com.wasimaster.wmsuite.settings.ReorderableColumn

/** Ways to put a palette in order, once. */
private enum class Order { HUE, LIGHTNESS, CHROMA, NAME }

/** Greys go last when sorting by hue: they have none. */
private fun hueKey(s: Swatch): Double = s.colour.oklch.let { ok -> if (ok.c3.isNaN() || ok.c2 < 0.02) 999.0 else ok.c3 }

private fun sorted(list: List<Swatch>, o: Order): List<Swatch> = when (o) {
    Order.HUE -> list.sortedBy(::hueKey)
    Order.LIGHTNESS -> list.sortedByDescending { it.colour.oklch.c1 }
    Order.CHROMA -> list.sortedByDescending { it.colour.oklch.c2 }
    Order.NAME -> list.sortedBy { it.name.lowercase() }
}

/** The swatches of a palette in the order the setting asks for, without changing what is stored. */
fun shownOrder(list: List<Swatch>, setting: String): List<Swatch> = when (setting) {
    "hue" -> sorted(list, Order.HUE)
    "lightness" -> sorted(list, Order.LIGHTNESS)
    "chroma" -> sorted(list, Order.CHROMA)
    "name" -> sorted(list, Order.NAME)
    "recent" -> list.sortedByDescending { it.created }
    else -> list
}

@Composable
fun PaletteScreen(id: Long, open: (String) -> Unit, onBack: () -> Unit) {
    val host = LocalHost.current
    val p = host.prefs
    val palette by rememberQuery<Palette?>(null, id) { it.palette(id) }
    val pal = palette
    var menu by remember { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var tagging by rememberSaveable { mutableStateOf(false) }
    var reordering by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val drag = LocalDrag.current
    val deleted = stringResource(R.string.palette_deleted)
    val sorted = stringResource(R.string.palette_sorted)
    val removed = stringResource(R.string.removed)
    val loaded = stringResource(R.string.tray_loaded)
    ToolScaffold(pal?.name ?: "", onBack = onBack, actions = {
        IconButton(onClick = { host.write { host.store.addSwatch(id, host.session.committed) }; haptics.click() }) { Icon(Icons.Outlined.Add, stringResource(R.string.palette_add_current)) }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more)) }
            val sortWords = listOf(
                Triple(Order.HUE, R.string.sort_hue, Icons.Outlined.ColorLens), Triple(Order.LIGHTNESS, R.string.sort_lightness, Icons.Outlined.LightMode),
                Triple(Order.CHROMA, R.string.sort_chroma, Icons.Outlined.Opacity), Triple(Order.NAME, R.string.sort_name, Icons.Outlined.SortByAlpha),
            ).map { (o, label, icon) ->
                MenuEntry.Item(stringResource(label), icon) {
                    val list = pal?.swatches ?: return@Item
                    val order = sorted(list, o).map { it.id }
                    host.change(sorted) { host.store.reorderSwatches(id, order) }
                }
            }
            NestedMenu(menu, { menu = false }, listOf(
                MenuEntry.Item(stringResource(R.string.rename), Icons.Outlined.DriveFileRenameOutline) { renaming = true },
                MenuEntry.Item(stringResource(R.string.tags), Icons.Outlined.Sell) { tagging = true },
                MenuEntry.Item(stringResource(if (pal?.pinned == true) R.string.unpin else R.string.pin), Icons.Outlined.PushPin) { host.write { host.store.setPinned(id, pal?.pinned != true) } },
                MenuEntry.Sub(stringResource(R.string.arrange), Icons.Outlined.Sort, children = listOf<MenuEntry>(
                    MenuEntry.Item(stringResource(R.string.reorder), Icons.Outlined.DragIndicator) { reordering = true },
                    MenuEntry.Divider,
                ) + sortWords),
                MenuEntry.Divider,
                MenuEntry.Item(stringResource(R.string.load_tray), Icons.Outlined.Inventory2) {
                    host.write { host.store.addSwatches(host.store.trayId, pal?.swatches?.map { it.colour }.orEmpty()) }
                    host.say(loaded)
                },
                MenuEntry.Item(stringResource(R.string.export_code), Icons.Outlined.Code) { open("export?palette=$id") },
                MenuEntry.Item(stringResource(R.string.share), Icons.Outlined.Share) { open("share?palette=$id") },
                MenuEntry.Item(stringResource(R.string.duplicate), Icons.Outlined.Layers) { host.write { host.store.duplicatePalette(id) } },
                MenuEntry.Divider,
                MenuEntry.Item(stringResource(R.string.delete), Icons.Outlined.Delete, danger = true) {
                    onBack()
                    host.change(deleted) { host.store.deletePalette(id) }
                },
            ))
        }
    }) {
        if (pal == null) return@ToolScaffold
        val o = formatOptions(p)
        if (reordering) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                TextButton(onClick = { reordering = false }, Modifier.align(Alignment.End).padding(8.dp)) { Text(stringResource(R.string.done)) }
                ReorderableColumn(
                    items = pal.swatches,
                    label = { it.name.ifEmpty { Formats.Hex.write(it.colour, o) } },
                    onReorder = { list -> host.write { host.store.reorderSwatches(id, list.map { it.id }) } },
                    onDelete = { s -> host.change(removed) { host.store.deleteSwatch(s.id) } },
                    keepLast = false,
                ) { s ->
                    Swatch(s.colour, Modifier.size(32.dp), SquircleShape(8.dp))
                    Text(s.name.ifEmpty { Formats.Hex.write(s.colour, o) }, Modifier.padding(start = 12.dp).weight(1f), maxLines = 1)
                }
            }
            return@ToolScaffold
        }
        val list = shownOrder(pal.swatches, p[S.sort])
        val hovering = drag.hovering == "palette-grid-$id"
        LazyVerticalGrid(
            GridCells.Adaptive(96.dp),
            Modifier.fillMaxSize().dropTarget("palette-grid-$id", accept = { it.paletteId != id }) { orig, _ -> host.write { host.store.addSwatch(id, orig.colour) } },
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (pal.note.isNotBlank()) item(span = { GridItemSpan(maxLineSpan) }) { Text(pal.note, style = MaterialTheme.typography.bodyMedium) }
            if (list.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { EmptyNote(stringResource(R.string.palette_empty)) }
            items(list, key = { it.id }) { s ->
                SwatchCell(s, Modifier.animateItem(fadeInSpec = motion.fadeIn(), placementSpec = motion.glide(), fadeOutSpec = motion.fadeOut()))
            }
            if (hovering) item(span = { GridItemSpan(maxLineSpan) }) { Text(stringResource(R.string.drop_here), color = MaterialTheme.colorScheme.primary) }
        }
    }
    if (renaming && pal != null) NameDialog(stringResource(R.string.rename), pal.name, { renaming = false }) { renaming = false; host.write { host.store.renamePalette(id, it) } }
    if (tagging && pal != null) TagsDialog(pal.tags, { tagging = false }) { tagging = false; host.write { host.store.setTags(id, it) } }
}

@Composable
private fun SwatchCell(s: Swatch, modifier: Modifier) {
    val host = LocalHost.current
    val o = formatOptions(host.prefs)
    val remove = stringResource(R.string.delete)
    val toTray = stringResource(R.string.tray_add)
    val removed = stringResource(R.string.removed)
    Column(modifier) {
        Swatch(
            s.colour,
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.15f)
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(toTray) { host.addToTray(s.colour); true },
                        CustomAccessibilityAction(remove) { host.change(removed) { host.store.deleteSwatch(s.id) }; true },
                    )
                }
                .dragSource({ DragOrigin(s.colour, s.id, s.paletteId) }, onTap = { host.openDetail(s.colour, s.id) }, onHold = { host.openDetail(s.colour, s.id) }),
            SquircleShape(16.dp),
            label = s.name.ifEmpty { Describe.plain(s.colour) },
        )
        Text(Formats.Hex.write(s.colour, o), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace), maxLines = 1)
        if (s.name.isNotEmpty()) Text(s.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TagsDialog(initial: List<String>, onDismiss: () -> Unit, onDone: (List<String>) -> Unit) {
    var text by remember { mutableStateOf(initial.joinToString(", ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tags)) },
        text = {
            Column {
                OutlinedTextField(text, { text = it.take(400) }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.tags_hint)) })
            }
        },
        confirmButton = { TextButton(onClick = { onDone(text.split(',').map { it.trim() }.filter { it.isNotEmpty() }) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
