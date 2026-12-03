// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/library/PaletteScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.NameDialog
import com.wasimaster.wmchroma.ui.common.NestedMenu
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.common.trayMenu
import com.wasimaster.wmchroma.ui.common.sharedMorph
import com.wasimaster.wmchroma.ui.kit.DragOrigin
import com.wasimaster.wmchroma.ui.kit.LocalDrag
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.dragSource
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmchroma.ui.kit.flightName
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.lab.CollectedEffect
import com.wasimaster.wmchroma.ui.lab.ColourChooser
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronLeft
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Code
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ColorLens
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DragIndicator
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DriveFileRenameOutline
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Info
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Layers
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LightMode
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Opacity
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PushPin
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Sell
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Share
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Sort
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SortByAlpha
import com.wasimaster.wmsuite.settings.LocalSharedTransition
import androidx.compose.material3.LocalContentColor
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmsuite.settings.ReorderableColumn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Folder

/**
 * Palettes as the library last listed them, so one opening from its row is drawn from the first
 * frame, before it has loaded again: its title can fly up from the row and its colours grow out
 * of the row's strip.
 */
internal val knownPalettes = HashMap<Long, Palette>()

/** Ways to put a palette in order, once. */
private enum class Order { HUE, LIGHTNESS, CHROMA, NAME }

/** Greys go last when sorting by hue: they have none. */
private fun hueKey(s: Swatch): Double = s.colour.oklch.let { ok -> if (ok.c3.isNaN() || ok.c2 < 0.02) 999.0 else ok.c3 }

/**
 * The name a swatch sorts by: its own, or, for the many that have none, the name of the
 * nearest named colour. Sorting by the stored names alone left an unnamed palette as it was.
 */
private fun nameKey(s: Swatch): String = s.name.ifBlank {
    val names = Wiring.names.value.takeIf { it.size > 0 } ?: Wiring.cssNames
    names.nearest(s.colour).firstOrNull()?.name ?: Describe.plain(s.colour)
}.lowercase()

private fun sorted(list: List<Swatch>, o: Order): List<Swatch> = when (o) {
    Order.HUE -> list.sortedBy(::hueKey)
    Order.LIGHTNESS -> list.sortedByDescending { it.colour.oklch.c1 }
    Order.CHROMA -> list.sortedByDescending { it.colour.oklch.c2 }
    Order.NAME -> list.map { it to nameKey(it) }.sortedBy { it.second }.map { it.first }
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

/** The same swatch in the grid and in the reorder list, moving between them as the view changes. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.sharedSwatch(id: Long, scope: AnimatedVisibilityScope): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    return with(shared) { this@sharedSwatch.sharedElement(rememberSharedContentState("palette-swatch-$id"), scope) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaletteScreen(id: Long, open: (String) -> Unit, onBack: () -> Unit) {
    val host = LocalHost.current
    val p = host.prefs
    val palette by rememberQuery<Palette?>(null, id) { it.palette(id) }
    val pal = palette ?: knownPalettes[id]
    var menu by remember { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var tagging by rememberSaveable { mutableStateOf(false) }
    var filing by rememberSaveable { mutableStateOf(false) }
    var reordering by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val drag = LocalDrag.current
    val deleted = stringResource(R.string.palette_deleted)
    val sortedSay = stringResource(R.string.palette_sorted)
    val removed = stringResource(R.string.removed)
    val moved = stringResource(R.string.palette_moved)
    val addKey = "palette-$id-add"
    com.wasimaster.wmchroma.compat.BackHandler(reordering) { reordering = false }
    // Moving by hand only means something while the palette is shown in its own order.
    val manual = p[S.sort] == "manual"
    fun reorder(swatchId: Long, to: Int) {
        val list = pal?.swatches ?: return
        val ids = list.map { it.id }.toMutableList()
        val from = ids.indexOf(swatchId)
        if (from < 0) return
        ids.removeAt(from)
        ids.add(to.coerceIn(0, ids.size), swatchId)
        if (ids == list.map { it.id }) return
        haptics.click()
        host.change(moved) { host.store.reorderSwatches(id, ids) }
    }
    val title = pal?.name.orEmpty()
    ToolScaffold(
        title, onBack,
        titleKey = "palette/$id",
        titleSlot = { m -> EditableTitle(title, m, renaming, { renaming = it }) { host.write { host.store.renamePalette(id, it) } } },
        actions = {
            AnimatedContent(reordering, transitionSpec = { (scaleIn(initialScale = 0.7f) + fadeIn(motion.fadeIn())) togetherWith (scaleOut(targetScale = 0.7f) + fadeOut(motion.fadeOut())) }, label = "actions") { r ->
                androidx.compose.foundation.layout.Row {
                    if (r) IconButton(onClick = { reordering = false; haptics.confirm() }) { Icon(Icons.Outlined.Check, stringResource(R.string.done)) }
                    else {
                        IconButton(onClick = { adding = true; haptics.click() }) { Icon(Icons.Outlined.Add, stringResource(R.string.palette_add_colour)) }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more)) }
                            val sortWords = listOf(
                                Triple(Order.HUE, R.string.sort_hue, Icons.Outlined.ColorLens), Triple(Order.LIGHTNESS, R.string.sort_lightness, Icons.Outlined.LightMode),
                                Triple(Order.CHROMA, R.string.sort_chroma, Icons.Outlined.Opacity), Triple(Order.NAME, R.string.sort_name, Icons.Outlined.SortByAlpha),
                            ).map { (o, label, icon) ->
                                MenuEntry.Item(stringResource(label), icon) {
                                    val list = pal?.swatches ?: return@Item
                                    val order = sorted(list, o).map { it.id }
                                    host.change(sortedSay) { host.store.reorderSwatches(id, order) }
                                }
                            }
                            NestedMenu(menu, { menu = false }, listOf(
                                MenuEntry.Item(stringResource(R.string.rename), Icons.Outlined.DriveFileRenameOutline) { renaming = true },
                                MenuEntry.Item(stringResource(R.string.tags_edit), Icons.Outlined.Sell) { tagging = true },
                                MenuEntry.Item(stringResource(R.string.folder_move), Icons.Outlined.Folder) { filing = true },
                                MenuEntry.Item(stringResource(if (pal?.pinned == true) R.string.unpin else R.string.pin), Icons.Outlined.PushPin) { host.write { host.store.setPinned(id, pal?.pinned != true) } },
                                MenuEntry.Sub(stringResource(R.string.arrange), Icons.Outlined.Sort, children = listOf<MenuEntry>(
                                    MenuEntry.Item(stringResource(R.string.reorder), Icons.Outlined.DragIndicator, enabled = (pal?.swatches?.size ?: 0) > 1) { reordering = true },
                                    MenuEntry.Divider,
                                ) + sortWords),
                                MenuEntry.Divider,
                                trayMenu({ pal?.swatches?.map { it.colour }.orEmpty() }, { pal?.swatches?.map { it.name }.orEmpty() }, label = stringResource(R.string.load_tray), enabled = pal?.swatches?.isNotEmpty() == true),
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
                    }
                }
            }
        },
    ) {
        if (pal == null) return@ToolScaffold
        val o = formatOptions(p)
        AnimatedContent(reordering, transitionSpec = { fadeIn(motion.fadeIn()) togetherWith fadeOut(motion.fadeOut()) }, label = "reorder") { r ->
            val scope = this
            if (r) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.reorder_help), Modifier.padding(horizontal = 4.dp).padding(bottom = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Surface(shape = SquircleShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        ReorderableColumn(
                            items = pal.swatches,
                            label = { it.name.ifEmpty { spoken(p, it.colour, null) } },
                            onReorder = { list -> host.write { host.store.reorderSwatches(id, list.map { it.id }) } },
                            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            onDelete = { s -> host.change(removed) { host.store.deleteSwatch(s.id) } },
                            keepLast = false,
                            rowHeight = 64.dp,
                        ) { s ->
                            Swatch(s.colour, Modifier.size(44.dp).sharedSwatch(s.id, scope), SquircleShape(14.dp))
                            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                                Text(Formats.Hex.write(s.colour, o), style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace), maxLines = 1)
                                Text(
                                    s.name.ifEmpty { Describe.plain(s.colour) }, style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 24.dp))
                }
                return@AnimatedContent
            }
            val list = shownOrder(pal.swatches, p[S.sort])
            val hovering = drag.hovering == "palette-grid-$id"
            LazyVerticalGrid(
                GridCells.Adaptive(96.dp),
                Modifier.fillMaxSize().dropTarget("palette-grid-$id", accept = { it.paletteId != id }) { orig, _ -> host.write { host.store.addSwatch(id, orig.colour) } },
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (pal.note.isNotBlank() || pal.tags.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "head") {
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        if (pal.note.isNotBlank()) Text(pal.note, Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodyMedium)
                        if (pal.tags.isNotEmpty()) TagPills(pal.tags, onTag = { tagging = true }, tagLabel = stringResource(R.string.tags_edit))
                    }
                }
                if (list.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }, key = "empty") { EmptyNote(stringResource(R.string.palette_empty)) }
                itemsIndexed(list, key = { _, s -> s.id }) { i, s ->
                    SwatchCell(
                        s, i, list.size, manual,
                        onMove = { to -> reorder(s.id, to) },
                        onDropHere = { o2, before ->
                            val at = if (before) i else i + 1
                            if (o2.paletteId == id && o2.swatchId != null) reorder(o2.swatchId!!, if (pal.swatches.indexOfFirst { it.id == o2.swatchId } < at) at - 1 else at)
                            else host.write { host.store.addSwatch(id, o2.colour, at = at) }
                        },
                        shared = Modifier.sharedSwatch(s.id, scope),
                        modifier = Modifier.animateItem(fadeInSpec = motion.fadeIn(), placementSpec = motion.glide(), fadeOutSpec = motion.fadeOut()),
                    )
                }
                if (hovering) item(span = { GridItemSpan(maxLineSpan) }, key = "drop") { Text(stringResource(R.string.drop_here), color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
    if (adding) ColourChooser(stringResource(R.string.palette_add_colour), host.session.committed, addKey, { adding = false }) { c ->
        haptics.confirm()
        host.write { host.store.addSwatch(id, c) }
    }
    CollectedEffect(addKey) { _, c -> host.write { host.store.addSwatch(id, c) } }
    if (filing && pal != null) MoveToFolder(listOf(pal), onDismiss = { filing = false }) { filing = false }
    if (tagging && pal != null) TagsDialog(pal.tags, { tagging = false }) { tagging = false; host.write { host.store.setTags(id, it) } }
}

/**
 * The palette's name in its bar: tap it to rename it right there. Done on the keyboard, or
 * leaving the field, keeps the new name; back puts the old one back.
 */
@Composable
private fun EditableTitle(name: String, modifier: Modifier, editing: Boolean, onEditing: (Boolean) -> Unit, onRename: (String) -> Unit) {
    val renameLabel = stringResource(R.string.rename)
    if (!editing) {
        Text(
            name,
            modifier.clickable(onClickLabel = renameLabel) { onEditing(true) },
            style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        return
    }
    var value by remember { mutableStateOf(TextFieldValue(name, TextRange(0, name.length))) }
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    // Once, whichever comes first: the field losing focus as it leaves must not undo a Back.
    var done by remember { mutableStateOf(false) }
    fun finish(keep: Boolean) {
        if (done) return
        done = true
        val t = value.text.trim()
        if (keep && t.isNotEmpty() && t != name) onRename(t)
        onEditing(false)
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    com.wasimaster.wmchroma.compat.BackHandler { finish(false) }
    val line = MaterialTheme.colorScheme.primary
    // A bare field with no label of its own: named for a screen reader.
    val fieldName = stringResource(R.string.lib_palette_name)
    BasicTextField(
        value, { value = it.copy(text = it.text.take(200)) },
        Modifier
            .fillMaxWidth()
            .semantics { contentDescription = fieldName }
            .focusRequester(focus)
            .onFocusChanged { if (it.isFocused) focused = true else if (focused) finish(true) }
            .drawWithContent {
                drawContent()
                drawRect(line, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx()))
            }
            .padding(bottom = 4.dp),
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(line),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { finish(true) }),
    )
}

/**
 * One colour in the palette. A tap shows its details; a hold opens its menu; a hold and a move
 * carries it: along the palette to move it, onto the zone at the bottom to take it out, or into
 * the tray or a tool. While a colour is carried over it, a bar shows on the side it will land.
 */
@Composable
private fun SwatchCell(
    s: Swatch, index: Int, count: Int, canMove: Boolean,
    onMove: (Int) -> Unit, onDropHere: (DragOrigin, Boolean) -> Unit,
    shared: Modifier, modifier: Modifier,
) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val drag = LocalDrag.current
    val o = formatOptions(host.prefs)
    var menu by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    val remove = stringResource(R.string.delete)
    val removed = stringResource(R.string.removed)
    val left = stringResource(R.string.move_left)
    val right = stringResource(R.string.move_right)
    val sent = stringResource(R.string.sent_to_pick)
    val target = "palette-swatch-${s.id}"
    val over = drag.hovering == target
    var width by remember { mutableFloatStateOf(0f) }
    val before = over && (drag.pointer.x - (drag.boundsOf(target)?.left ?: 0f)) < width / 2
    val bar = MaterialTheme.colorScheme.primary
    val hex = Formats.Hex.write(s.colour, o)
    val said = spoken(host.prefs, s.colour, nameOf(s.colour))
    val openLabel = stringResource(R.string.open_details)
    val optionsLabel = stringResource(R.string.colour_options)
    // The swatch and its hex fly into the detail sheet's header, and its name when the header says the same.
    val spot = rememberFlightSpot()
    val ink = LocalContentColor.current
    // One stop for a screen reader: the colour as the settings ask, then its own name, with the
    // swatch's tap and hold and the moves below. The hex alone would be read a letter at a time.
    Column(
        modifier.semantics(mergeDescendants = true) {
            customActions = listOfNotNull(
                if (canMove && index > 0) CustomAccessibilityAction(left) { onMove(index - 1); true } else null,
                if (canMove && index < count - 1) CustomAccessibilityAction(right) { onMove(index + 1); true } else null,
                CustomAccessibilityAction(remove) { host.change(removed) { host.store.deleteSwatch(s.id) }; true },
            )
        },
    ) {
        Box {
            Swatch(
                s.colour,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .sharedMorph("palette-cell-${s.id}")
                    .then(shared)
                    .onSizeChanged { width = it.width.toFloat() }
                    .drawWithContent {
                        drawContent()
                        if (over) {
                            val x = if (before) 0f else size.width - 4.dp.toPx()
                            drawRect(bar, Offset(x, 0f), Size(4.dp.toPx(), size.height))
                        }
                    }
                    // Over a colour, a colour from this palette moves there and one from elsewhere is copied in.
                    .dropTarget(target, accept = { it.swatchId != s.id && (it.paletteId != s.paletteId || canMove) }, priority = 1) { orig, at ->
                        onDropHere(orig, at.x < width / 2)
                    }
                    .dragSource(
                        { DragOrigin(s.colour, s.id, s.paletteId, removable = true) },
                        onTap = { host.openDetail(s.colour, s.id) },
                        onHold = { menu = true },
                        tapLabel = openLabel, holdLabel = optionsLabel,
                    ),
                SquircleShape(16.dp),
                spot = spot,
            )
            NestedMenu(menu, { menu = false }, listOfNotNull(
                MenuEntry.Item(stringResource(R.string.tray_use), Icons.Outlined.Colorize) { host.session.commit(s.colour); haptics.click(); host.say(sent) },
                MenuEntry.Item(stringResource(R.string.detail_title), Icons.Outlined.Info) { host.openDetail(s.colour, s.id) },
                MenuEntry.Item(stringResource(R.string.copy), Icons.Outlined.ContentCopy) { host.copy(Formats.Hex.write(s.colour)) },
                MenuEntry.Item(stringResource(R.string.swatch_rename), Icons.Outlined.DriveFileRenameOutline) { naming = true },
                trayMenu({ listOf(s.colour) }, { listOf(s.name) }, label = stringResource(R.string.add_to_tray_short)),
                if (canMove && index > 0) MenuEntry.Item(left, Icons.Outlined.ChevronLeft) { onMove(index - 1) } else null,
                if (canMove && index < count - 1) MenuEntry.Item(right, Icons.Outlined.ChevronRight) { onMove(index + 1) } else null,
                MenuEntry.Divider,
                MenuEntry.Item(remove, Icons.Outlined.Delete, danger = true) { haptics.confirm(); host.change(removed) { host.store.deleteSwatch(s.id) } },
            ))
        }
        Text(hex, Modifier.padding(top = 4.dp).flightLabel(spot, hex, ink).clearAndSetSemantics { text = AnnotatedString(said) }, style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace), maxLines = 1)
        if (s.name.isNotEmpty()) Text(s.name, Modifier.flightName(spot, s.name, MaterialTheme.colorScheme.onSurfaceVariant), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (naming) NameDialog(stringResource(R.string.swatch_rename), s.name, { naming = false }) { naming = false; host.write { host.store.renameSwatch(s.id, it.trim()) } }
}

/**
 * A palette's tags as chips: each one there can be taken off with a tap, a new one typed in
 * (a comma or Done adds it), and the tags already used on other palettes added with a tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsDialog(initial: List<String>, onDismiss: () -> Unit, onDone: (List<String>) -> Unit) {
    val all by rememberQuery(emptyList<String>()) { it.tags() }
    val chosen = remember { mutableStateListOf<String>().apply { addAll(initial) } }
    var text by remember { mutableStateOf("") }
    fun addText() {
        for (t in text.split(',').map { it.trim().take(40) }.filter { it.isNotEmpty() }) if (chosen.none { it.equals(t, ignoreCase = true) }) chosen += t
        text = ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tags)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.tags_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (chosen.isNotEmpty()) FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (t in chosen.toList()) InputChip(
                        selected = true, onClick = { chosen.remove(t) }, label = { Text(t) },
                        leadingIcon = { Icon(Icons.Outlined.Sell, null, Modifier.size(InputChipDefaults.IconSize)) },
                        trailingIcon = { Icon(Icons.Outlined.Close, stringResource(R.string.delete), Modifier.size(InputChipDefaults.IconSize)) },
                    )
                }
                OutlinedTextField(
                    text, { t -> text = t.take(400); if (t.endsWith(',')) addText() },
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    singleLine = true,
                    label = { Text(stringResource(R.string.tags_new)) },
                    placeholder = { Text(stringResource(R.string.tags_hint)) },
                    trailingIcon = { IconButton(onClick = ::addText, enabled = text.isNotBlank()) { Icon(Icons.Outlined.Add, stringResource(R.string.tags_add)) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addText() }),
                )
                val others = all.filter { a -> chosen.none { it.equals(a, ignoreCase = true) } }
                if (others.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text(stringResource(R.string.tags_yours), style = MaterialTheme.typography.labelLarge)
                    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (t in others) SuggestionChip(onClick = { chosen += t }, label = { Text(t) }, icon = { Icon(Icons.Outlined.Add, null, Modifier.size(InputChipDefaults.IconSize)) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { addText(); onDone(chosen.toList()) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
