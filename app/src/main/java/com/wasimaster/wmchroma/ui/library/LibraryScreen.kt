package com.wasimaster.wmchroma.ui.library

import androidx.compose.ui.semantics.contentDescription
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightLabel
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.wasimaster.wmchroma.data.ColourText
import com.wasimaster.wmchroma.data.HistoryItem
import com.wasimaster.wmchroma.data.Near
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.NameDialog
import com.wasimaster.wmchroma.ui.common.TabScaffold
import com.wasimaster.wmchroma.ui.common.searchItemMotion
import com.wasimaster.wmchroma.ui.common.formatOptions
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.kit.DragOrigin
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.dragSource
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.AltRoute
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.CheckCircle
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Edit
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Folder
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Layers
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Inventory2
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LibraryAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SelectAll
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Sell
import com.wasimaster.wmchroma.ui.common.sharedTitle
import com.wasimaster.wmchroma.ui.common.sharedMorph
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DeleteSweep
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FileOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PushPin
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Search
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where a colour captured for the library's colour filter is sent back to. */
private const val NEAR_SLOT = "library-near"

/** Palettes and history: what the person has kept, and everything they have picked. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(open: (String) -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val motion = LocalMotion.current
    val context = LocalContext.current
    // Palettes and History sit side by side: a swipe moves between them as the tabs do.
    val pager = rememberPagerState { 2 }
    val tab = pager.currentPage
    var creating by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    // Search happens in the bar: the title gives way to a field and the palettes below are the results.
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val closeSearch = { searchOpen = false; query = "" }
    var tag by rememberSaveable { mutableStateOf<String?>(null) }
    var folder by rememberSaveable { mutableStateOf<Long?>(null) }
    val folders by rememberQuery(emptyList<com.wasimaster.wmchroma.data.Folder>()) { it.folders() }
    // A folder deleted while it was showing: back to every palette.
    LaunchedEffect(folders) { if (folder != null && folders.none { it.id == folder }) folder = null }
    // Only palettes with a colour near this one: Pick's, as it changes, or one chosen here.
    var nearKey by rememberSaveable { mutableStateOf<String?>(null) }
    var nearWithin by rememberSaveable { mutableStateOf(NEAR_WITHIN) }
    var choosingNear by remember { mutableStateOf(false) }
    val nearChosen = remember(nearKey) { nearKey?.takeIf { it != NEAR_PICK }?.let { ColourText.decode(it) } }
    val nearColour = if (nearKey == NEAR_PICK) host.session.committed else nearChosen
    val near = nearColour?.let { Near(it, nearWithin / 100.0) }
    com.wasimaster.wmchroma.ui.lab.CollectedEffect(NEAR_SLOT) { _, c -> nearKey = ColourText.encode(c) }
    val palettes by rememberQuery(emptyList<Palette>(), query, tag, folder, near) { it.palettes(tag, query, folder, near) }
    LaunchedEffect(palettes) { palettes.forEach { knownPalettes[it.id] = it } }
    // Palettes chosen with a long press; while any are, the bar acts on them.
    val selected = rememberSaveable(saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<Long>, Long>({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf() }
    // A palette deleted elsewhere leaves the selection with it.
    LaunchedEffect(palettes) { selected.retainAll(palettes.map { it.id }.toSet()) }
    val chosen = palettes.filter { it.id in selected }
    // History has its own filter and its own long-press choice, kept here so the bar can act on them.
    var source by rememberSaveable { mutableStateOf<Source?>(null) }
    val history by rememberQuery(emptyList<HistoryItem>(), source) { it.history(host.prefs[S.historyLimit], source) }
    val picked = rememberSaveable(saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<Long>, Long>({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf() }
    LaunchedEffect(history) { picked.retainAll(history.map { it.id }.toSet()) }
    val cleared = stringResource(R.string.history_cleared)
    val short = com.wasimaster.wmchroma.ui.common.LocalRoom.current.short
    val anyChosen = selected.isNotEmpty() || picked.isNotEmpty()
    androidx.activity.compose.BackHandler(anyChosen) { selected.clear(); picked.clear() }
    androidx.activity.compose.BackHandler(searchOpen && !anyChosen) { closeSearch() }
    // The query filters palettes only, so the field goes when History is shown.
    LaunchedEffect(tab) { if (tab != 0 && searchOpen) closeSearch() }
    val selecting = when {
        selected.isNotEmpty() -> com.wasimaster.wmchroma.ui.common.Selecting(
            context.resources.getQuantityString(R.plurals.selected_n, selected.size, selected.size),
            onClose = { selected.clear() },
        ) { SelectionActions(chosen, palettes, selected, open) }
        picked.isNotEmpty() -> com.wasimaster.wmchroma.ui.common.Selecting(
            context.resources.getQuantityString(R.plurals.selected_n, picked.size, picked.size),
            onClose = { picked.clear() },
        ) { HistoryActions(history.filter { it.id in picked }, history, picked) }
        else -> null
    }
    val searching = if (searchOpen) com.wasimaster.wmchroma.ui.common.Searching(query, { query = it }, stringResource(R.string.library_search), closeSearch) else null
    TabScaffold(stringResource(R.string.tab_library), open, selecting = selecting, searching = searching, actions = {
        AnimatedVisibility(tab == 0, enter = fadeIn(motion.fadeIn()) + expandHorizontally(motion.glide()), exit = fadeOut(motion.fadeOut()) + shrinkHorizontally(motion.glide())) {
            IconButton(onClick = { searchOpen = true }) { Icon(Icons.Outlined.Search, stringResource(R.string.library_search)) }
        }
        // The import button is on both pages; the others come and go beside it as the page
        // changes, so the one that stays slides over instead of the whole row blinking.
        // Where the window is short the floating button would sit on the first palettes, so it moves up here.
        AnimatedVisibility(tab == 0 && short, enter = fadeIn(motion.fadeIn()) + expandHorizontally(motion.glide()), exit = fadeOut(motion.fadeOut()) + shrinkHorizontally(motion.glide())) {
            IconButton(onClick = { creating = true }) { Icon(Icons.Outlined.Add, stringResource(R.string.new_palette)) }
        }
        IconButton(onClick = { open("library/import") }) { Icon(Icons.Outlined.FileOpen, stringResource(R.string.import_title)) }
        AnimatedVisibility(tab == 1, enter = fadeIn(motion.fadeIn()) + expandHorizontally(motion.glide()), exit = fadeOut(motion.fadeOut()) + shrinkHorizontally(motion.glide())) {
            IconButton(onClick = { host.change(cleared) { host.store.clearHistory() } }) { Icon(Icons.Outlined.DeleteSweep, stringResource(R.string.history_clear)) }
        }
    }) {
        Column(Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab) {
                for ((i, label) in listOf(R.string.palettes, R.string.history).withIndex()) {
                    Tab(tab == i, { haptics.tick(); selected.clear(); picked.clear(); host.scope.launch { pager.animateScrollToPage(i) } }, text = { Text(stringResource(label)) })
                }
            }
            Box(Modifier.weight(1f)) {
                HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !anyChosen, beyondViewportPageCount = 1, key = { it }) { page ->
                    if (page == 0) Palettes(palettes, query, tag, { tag = it }, folders, folder, { folder = it }, selected, open, near != null) {
                        NearFilter(
                            nearColour, nearKey == NEAR_PICK, nearWithin,
                            onPick = { nearKey = NEAR_PICK }, onChoose = { choosingNear = true },
                            onWithin = { nearWithin = it }, onRemove = { nearKey = null },
                        )
                    } else History(history, source, { source = it }, picked)
                }
                androidx.compose.animation.AnimatedVisibility(
                    tab == 0 && !short && selected.isEmpty(),
                    Modifier.align(Alignment.BottomEnd).padding(16.dp),
                    enter = androidx.compose.animation.scaleIn(motion.lively()) + androidx.compose.animation.fadeIn(motion.fadeIn()),
                    exit = androidx.compose.animation.scaleOut(motion.glide()) + androidx.compose.animation.fadeOut(motion.fadeOut()),
                ) {
                    // Named outright: the button's words sit inside its own animation, and a
                    // reader can find it nameless while it grows in.
                    val newPalette = stringResource(R.string.new_palette)
                    ExtendedFloatingActionButton(
                        onClick = { creating = true },
                        modifier = Modifier.semantics { contentDescription = newPalette },
                        icon = { Icon(Icons.Outlined.Add, null) },
                        text = { Text(stringResource(R.string.new_palette)) },
                    )
                }
            }
        }
    }
    if (choosingNear) com.wasimaster.wmchroma.ui.lab.ColourChooser(stringResource(R.string.pk2_near_title), nearColour ?: host.session.committed, NEAR_SLOT, { choosingNear = false }) { c ->
        nearKey = ColourText.encode(c)
    }
    if (creating) NameDialog(stringResource(R.string.new_palette), "", onDismiss = { creating = false }) { name ->
        creating = false
        host.scope.launch {
            val id = withContext(Dispatchers.IO) { host.store.createPalette(name) }
            open("palette/$id")
        }
    }
}

/** What can be done with the palettes chosen with a long press. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.SelectionActions(chosen: List<Palette>, all: List<Palette>, selected: MutableList<Long>, open: (String) -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    val allPinned = chosen.isNotEmpty() && chosen.all { it.pinned }
    IconButton(onClick = {
        val ids = chosen.map { it.id }
        host.write { ids.forEach { host.store.setPinned(it, !allPinned) } }
        haptics.click(); selected.clear()
    }) { Icon(Icons.Outlined.PushPin, stringResource(if (allPinned) R.string.unpin else R.string.pin)) }
    IconButton(onClick = {
        val ids = chosen.map { it.id }
        val label = context.resources.getQuantityString(R.plurals.palettes_deleted_n, ids.size, ids.size)
        haptics.confirm(); selected.clear()
        host.change(label) {
            val undos = ids.map { host.store.deletePalette(it) }
            com.wasimaster.wmchroma.data.Undo { undos.forEach { it.run() } }
        }
    }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
    Box {
        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more)) }
        val colours = { chosen.flatMap { p -> p.swatches.map { it.colour } } }
        val names = { chosen.flatMap { p -> p.swatches.map { it.name } } }
        com.wasimaster.wmchroma.ui.common.NestedMenu(menu, { menu = false }, listOf(
            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.select_all), Icons.Outlined.SelectAll, enabled = chosen.size < all.size) {
                selected.clear(); selected.addAll(all.map { it.id })
            },
            com.wasimaster.wmchroma.ui.common.MenuEntry.Divider,
            com.wasimaster.wmchroma.ui.common.trayMenu(colours, names, after = { selected.clear() }),
            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.merge_palettes), Icons.Outlined.AltRoute, enabled = chosen.size > 1) {
                val first = chosen.first().name
                val name = context.getString(R.string.merged_name, first, chosen.size - 1)
                val cs = colours(); val ns = names()
                selected.clear()
                host.scope.launch {
                    val id = withContext(Dispatchers.IO) { host.store.createPalette(name, cs, names = ns) }
                    host.say(context.getString(R.string.palettes_merged))
                    open("palette/$id")
                }
            },
            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.duplicate), Icons.Outlined.Layers) {
                val ids = chosen.map { it.id }
                host.write { ids.forEach { host.store.duplicatePalette(it) } }
                selected.clear()
            },
            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.folder_move), Icons.Outlined.Folder) { moving = true },
        ))
    }
    if (moving) MoveToFolder(chosen, onDismiss = { moving = false }) { moving = false; selected.clear() }
}

/** Asks which folder [palettes] go in and puts them there, with Undo. [onDone] runs once a choice is made. */
@Composable
fun MoveToFolder(palettes: List<Palette>, onDismiss: () -> Unit, onDone: () -> Unit) {
    val host = LocalHost.current
    val context = LocalContext.current
    val ids = palettes.map { it.id }
    // Marked only when they all share one place.
    val shared = palettes.map { it.folderId }.distinct().singleOrNull()
    com.wasimaster.wmchroma.ui.common.FolderDialog(
        if (palettes.isNotEmpty() && palettes.all { it.folderId == shared }) shared else -1L,
        onDismiss,
        onNew = { name -> host.change(context.getString(R.string.folder_moved, name)) { host.store.setFolder(ids, host.store.folderNamed(name)) }; onDone() },
    ) { f ->
        host.scope.launch {
            val name = withContext(Dispatchers.IO) { host.store.folders().firstOrNull { it.id == f }?.name }
            host.change(if (name == null) context.getString(R.string.folder_unfiled) else context.getString(R.string.folder_moved, name)) { host.store.setFolder(ids, f) }
        }
        onDone()
    }
}

@Composable
private fun Palettes(
    palettes: List<Palette>,
    query: String,
    tag: String?, onTag: (String?) -> Unit,
    folders: List<com.wasimaster.wmchroma.data.Folder>, folder: Long?, onFolder: (Long?) -> Unit,
    selected: MutableList<Long>,
    open: (String) -> Unit,
    near: Boolean,
    nearFilter: @Composable () -> Unit,
) {
    val host = LocalHost.current
    val tags by rememberQuery(emptyList<String>()) { it.tags() }
    var folderMenu by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf(false) }
    val folderDeleted = stringResource(R.string.folder_deleted)
    val openWord = stringResource(R.string.open)
    val selectWord = stringResource(R.string.lib_select)
    val deselectWord = stringResource(R.string.lib_deselect)
    val tagWord = stringResource(R.string.lib_tag_filter)
    val motion = LocalMotion.current
    val haptics = rememberHaptics()
    // One column on a phone; on a wider window the palettes sit side by side, each still a phone's width.
    val full: (androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan) = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(androidx.compose.foundation.lazy.grid.GridCells.Adaptive(340.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        // The colour filter, unless there are no palettes to filter. First and keyed, so it stays
        // under the finger on its slider while the list below it changes.
        val filtered = near || query.isNotBlank() || tag != null || folder != null
        if (filtered || palettes.isNotEmpty()) item(key = "near", span = full) { nearFilter() }
        // Folders: tap one to see only what it holds. They are made from a palette's "Move to folder".
        if (folders.isNotEmpty()) item(span = full) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(folders, key = { it.id }) { f ->
                    FilterChip(
                        selected = folder == f.id, onClick = { onFolder(if (folder == f.id) null else f.id) },
                        label = { Text(stringResource(R.string.folder_chip, f.name, f.count)) },
                        leadingIcon = { Icon(Icons.Outlined.Folder, null, Modifier.size(androidx.compose.material3.FilterChipDefaults.IconSize)) },
                    )
                }
                if (folder != null) item {
                    Box {
                        IconButton(onClick = { folderMenu = true }) { Icon(Icons.Outlined.Edit, stringResource(R.string.folder_options)) }
                        com.wasimaster.wmchroma.ui.common.NestedMenu(folderMenu, { folderMenu = false }, listOf(
                            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.rename), Icons.Outlined.Edit) { renamingFolder = true },
                            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.folder_delete), Icons.Outlined.Delete) {
                                val id = folder ?: return@Item
                                onFolder(null)
                                host.change(folderDeleted) { host.store.deleteFolder(id) }
                            },
                        ))
                    }
                }
            }
        }
        if (tags.isNotEmpty()) item(span = full) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tags) { t ->
                    FilterChip(
                        selected = tag == t, onClick = { onTag(if (tag == t) null else t) }, label = { Text(t) },
                        leadingIcon = { Icon(Icons.Outlined.Sell, null, Modifier.size(androidx.compose.material3.FilterChipDefaults.IconSize)) },
                    )
                }
            }
        }
        if (palettes.isEmpty()) item(span = full) { EmptyNote(stringResource(if (near) R.string.pk2_near_none else if (!filtered) R.string.palettes_empty else R.string.palettes_none), Modifier.height(240.dp)) }
        gridItems(palettes, key = { it.id }) { p ->
            val on = p.id in selected
            val toggle = { haptics.click(); if (on) selected.remove(p.id) else selected.add(p.id); Unit }
            val toggleWord = if (on) deselectWord else selectWord
            PaletteRow(
                p, on, searchItemMotion(motion),
                clickLabel = if (selected.isNotEmpty()) toggleWord else openWord,
                longClickLabel = if (selected.isEmpty()) selectWord else toggleWord,
                tagLabel = tagWord,
                onClick = { if (selected.isNotEmpty()) toggle() else open("palette/${p.id}") },
                onLongClick = { if (selected.isEmpty()) { haptics.lift(); selected.add(p.id) } else toggle() },
                onTag = { t -> onTag(t) },
            )
        }
    }
    val shown = folders.firstOrNull { it.id == folder }
    if (renamingFolder && shown != null) NameDialog(stringResource(R.string.folder_rename), shown.name, onDismiss = { renamingFolder = false }) { name ->
        renamingFolder = false
        host.write { host.store.renameFolder(shown.id, name) }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PaletteRow(
    p: Palette, chosen: Boolean, modifier: Modifier,
    clickLabel: String, longClickLabel: String, tagLabel: String,
    onClick: () -> Unit, onLongClick: () -> Unit, onTag: (String) -> Unit,
) {
    val host = LocalHost.current
    val motion = LocalMotion.current
    val bg by androidx.compose.animation.animateColorAsState(if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, motion.snap(), label = "chosen")
    val stripInset by androidx.compose.animation.core.animateDpAsState(if (chosen) 6.dp else 0.dp, motion.snap(), label = "inset")
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(SquircleShape(20.dp))
            .background(bg)
            .combinedClickable(onClickLabel = clickLabel, onLongClickLabel = longClickLabel, onClick = onClick, onLongClick = onLongClick)
            // Chosen shows as a tint and a tick; said as well.
            .semantics { selected = chosen }
            .dropTarget("palette-${p.id}", accept = { it.paletteId != p.id }) { o, _ -> host.write { host.store.addSwatch(p.id, o.colour) } }
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.animation.AnimatedVisibility(chosen) {
                Icon(Icons.Outlined.CheckCircle, null, Modifier.padding(end = 6.dp).size(20.dp), tint = MaterialTheme.colorScheme.primary)
            }
            if (p.pinned) Icon(Icons.Outlined.PushPin, stringResource(R.string.pinned), Modifier.size(16.dp).padding(end = 4.dp), tint = MaterialTheme.colorScheme.primary)
            // Flies up into the palette's bar when it opens, and back down on the way out.
            Box(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(p.name, Modifier.sharedTitle("palette/${p.id}"), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(LocalContext.current.resources.getQuantityString(R.plurals.colours_n, p.swatches.size, p.swatches.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        if (p.swatches.isEmpty()) Box(Modifier.fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp)).padding(0.dp)) {
            Text(stringResource(R.string.palette_empty_short), Modifier.align(Alignment.CenterStart), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else Row(Modifier.padding(horizontal = stripInset.coerceAtLeast(0.dp)).fillMaxWidth().height(40.dp).clip(SquircleShape(12.dp))) {
            // Each band grows into its own square in the palette as it opens, and shrinks back.
            for (sw in p.swatches.take(24)) Swatch(sw.colour, Modifier.weight(1f).fillMaxHeight().sharedMorph("palette-cell-${sw.id}"), androidx.compose.ui.graphics.RectangleShape)
        }
        if (p.tags.isNotEmpty()) TagPills(p.tags, Modifier.padding(top = 6.dp), onTag, tagLabel)
    }
}

/** A palette's tags as small labels, each one a way to show only the palettes that share it. [tagLabel] names what a tap does. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TagPills(tags: List<String>, modifier: Modifier = Modifier, onTag: ((String) -> Unit)? = null, tagLabel: String? = null) {
    androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (t in tags) Row(
            Modifier
                .clip(SquircleShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .then(if (onTag != null) Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = tagLabel) { onTag(t) } else Modifier)
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Sell, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(t, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** What can be done with the history colours chosen with a long press. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.HistoryActions(chosen: List<HistoryItem>, all: List<HistoryItem>, picked: MutableList<Long>) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf<List<com.wasimaster.wmchroma.engine.Colour>?>(null) }
    val o = formatOptions(host.prefs)
    com.wasimaster.wmchroma.ui.common.TrayButton({ chosen.map { it.colour } }, after = { haptics.confirm(); picked.clear() }) { click ->
        IconButton(onClick = click) { Icon(Icons.Outlined.Inventory2, stringResource(R.string.add_all_to_tray)) }
    }
    IconButton(onClick = { saving = chosen.map { it.colour } }) { Icon(Icons.Outlined.LibraryAdd, stringResource(R.string.save_as_palette)) }
    IconButton(onClick = {
        val ids = chosen.map { it.id }
        val label = context.resources.getQuantityString(R.plurals.history_removed_n, ids.size, ids.size)
        haptics.confirm(); picked.clear()
        host.change(label) {
            val undos = ids.map { host.store.deleteHistory(it) }
            com.wasimaster.wmchroma.data.Undo { undos.forEach { it.run() } }
        }
    }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
    Box {
        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more)) }
        com.wasimaster.wmchroma.ui.common.NestedMenu(menu, { menu = false }, listOf(
            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.select_all), Icons.Outlined.SelectAll, enabled = chosen.size < all.size) {
                picked.clear(); picked.addAll(all.map { it.id })
            },
            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.copy), Icons.Outlined.ContentCopy) {
                host.copy(chosen.joinToString("\n") { Formats.Hex.write(it.colour, o) })
                picked.clear()
            },
            com.wasimaster.wmchroma.ui.common.MenuEntry.Item(stringResource(R.string.lab_use_set), Icons.Outlined.Science) {
                host.lab.replaceAll(chosen.map { it.colour }, context.getString(R.string.history))
                host.say(context.getString(R.string.lab_set_loaded))
                picked.clear()
            },
        ))
    }
    saving?.let { cs -> com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog(cs, onCreated = { picked.clear() }) { saving = null } }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun History(items: List<HistoryItem>, source: Source?, onSource: (Source?) -> Unit, picked: MutableList<Long>) {
    val host = LocalHost.current
    val p = host.prefs
    val context = LocalContext.current
    val motion = LocalMotion.current
    val o = formatOptions(p)
    val removed = stringResource(R.string.removed)
    val openWord = stringResource(R.string.open_details)
    val selectWord = stringResource(R.string.lib_select)
    val deselectWord = stringResource(R.string.lib_deselect)
    val deleteWord = stringResource(R.string.delete)
    val saveWord = stringResource(R.string.save_to_palette)
    // A colour to add to a palette without dragging it onto one.
    var saving by remember { mutableStateOf<com.wasimaster.wmchroma.engine.Colour?>(null) }
    val haptics = rememberHaptics()
    val choosing = picked.isNotEmpty()
    val days = items.groupBy { DateUtils.formatDateTime(context, it.ts, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL) }
    // On a tablet the day's rows stop at a width that still reads as one list.
    val gutter = com.wasimaster.wmchroma.ui.common.sideGutter(com.wasimaster.wmchroma.ui.common.LocalRoom.current.width, 720.dp)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = gutter, end = gutter, bottom = 24.dp)) {
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(source == null, { onSource(null) }, label = { Text(stringResource(R.string.source_all)) }) }
                items(Source.entries.filter { it != Source.TOOL }) { s -> FilterChip(source == s, { onSource(if (source == s) null else s) }, label = { Text(stringResource(sourceLabel(s))) }) }
            }
        }
        if (items.isEmpty()) item { EmptyNote(stringResource(R.string.history_empty), Modifier.height(240.dp)) }
        for ((day, list) in days) {
            item(key = "day-$day") {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(day, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    // While choosing, a day's colours can be taken all at once.
                    AnimatedVisibility(choosing, enter = fadeIn(motion.fadeIn()) + expandHorizontally(motion.glide()), exit = fadeOut(motion.fadeOut()) + shrinkHorizontally(motion.glide())) {
                        val all = list.all { it.id in picked }
                        androidx.compose.material3.TextButton(onClick = {
                            haptics.click()
                            if (all) picked.removeAll(list.map { it.id }.toSet()) else picked.addAll(list.map { it.id }.filter { it !in picked })
                        }) { Text(stringResource(if (all) R.string.deselect_day else R.string.select_day)) }
                    }
                }
            }
            items(list, key = { it.id }) { h ->
                val on = h.id in picked
                val toggle = { haptics.click(); if (on) picked.remove(h.id) else picked.add(h.id); Unit }
                // Swipe left to remove it from history; it springs back, and removal is offered back
                // through Undo. A swipe right belongs to the pages, back to Palettes.
                val bg by androidx.compose.animation.animateColorAsState(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface, motion.snap(), label = "picked")
                val toggleWord = if (on) deselectWord else selectWord
                val tapWord = if (choosing) toggleWord else openWord
                val holdWord = if (choosing) toggleWord else selectWord
                val said = spoken(p, h.colour, nameOf(h.colour))
                SwipeLeftToRemove(
                    enabled = !choosing,
                    onRemove = { haptics.confirm(); host.change(removed) { host.store.deleteHistory(h.id) } },
                    modifier = Modifier.animateItem(fadeInSpec = motion.fadeIn(), placementSpec = motion.glide(), fadeOutSpec = motion.fadeOut()),
                ) {
                val spot = rememberFlightSpot()
                Row(
                    Modifier.fillMaxWidth().background(bg)
                        .flightPress(spot, h.colour)
                        .combinedClickable(
                            onClickLabel = tapWord, onLongClickLabel = holdWord,
                            onClick = { if (choosing) toggle() else host.openDetail(h.colour) },
                            onLongClick = { if (!choosing) { haptics.lift(); picked.add(h.id) } else toggle() },
                        )
                        .semantics {
                            selected = on
                            // The swipe and the row's buttons, which go while choosing, as actions that are always there.
                            customActions = listOf(
                                CustomAccessibilityAction(deleteWord) { host.change(removed) { host.store.deleteHistory(h.id) }; true },
                                CustomAccessibilityAction(saveWord) { saving = h.colour; true },
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        Swatch(
                            h.colour,
                            Modifier.size(44.dp).dragSource(
                                { DragOrigin(h.colour) },
                                onTap = { if (choosing) toggle() else host.openDetail(h.colour) },
                                onHold = { if (choosing) toggle() else { haptics.lift(); picked.add(h.id) } },
                                tapLabel = tapWord, holdLabel = holdWord,
                            ),
                            SquircleShape(12.dp),
                            spot = spot,
                        )
                        androidx.compose.animation.AnimatedVisibility(on, Modifier.align(Alignment.Center), enter = androidx.compose.animation.scaleIn(motion.lively()) + androidx.compose.animation.fadeIn(motion.fadeIn()), exit = androidx.compose.animation.scaleOut(motion.glide()) + androidx.compose.animation.fadeOut(motion.fadeOut())) {
                            Icon(Icons.Outlined.CheckCircle, null, Modifier.size(24.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape), tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        // Shown as hex, said as the accessibility settings ask: a hex is read a letter at a time.
                        Text(Formats.Hex.write(h.colour, o), Modifier.flightLabel(spot, Formats.Hex.write(h.colour, o), LocalContentColor.current).clearAndSetSemantics { text = AnnotatedString(said) }, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace))
                        Text(stringResource(R.string.source_at, stringResource(sourceLabel(h.source)), DateFormat.getTimeFormat(context).format(java.util.Date(h.ts))), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AnimatedVisibility(!choosing, enter = fadeIn(motion.fadeIn()) + expandHorizontally(motion.glide()), exit = fadeOut(motion.fadeOut()) + shrinkHorizontally(motion.glide())) {
                        Row {
                            com.wasimaster.wmchroma.ui.common.TrayButton({ listOf(h.colour) }, after = { haptics.confirm() }) { click ->
                                IconButton(onClick = click) {
                                    Icon(Icons.Outlined.Inventory2, stringResource(R.string.add_to_tray_short), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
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
    }
    saving?.let { c -> com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog(listOf(c)) { saving = null } }
}

/**
 * A row that a swipe to the left takes away. Only a leftward drag is claimed, so a swipe to the
 * right passes through to whatever holds the row (the pages, here), unlike Material's
 * swipe-to-dismiss, which keeps every horizontal drag even with one direction turned off.
 */
@Composable
private fun SwipeLeftToRemove(enabled: Boolean, onRemove: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val offset = remember { androidx.compose.animation.core.Animatable(0f) }
    var width by remember { mutableStateOf(1) }
    val remove by androidx.compose.runtime.rememberUpdatedState(onRemove)
    val motion = LocalMotion.current
    Box(modifier.onSizeChanged { width = it.width.coerceAtLeast(1) }) {
        if (offset.value < 0f) Row(
            Modifier.matchParentSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            Icon(Icons.Outlined.Delete, null, Modifier.padding(end = 8.dp).size(20.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(stringResource(R.string.delete), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
        }
        Box(
            Modifier
                .graphicsLayer { translationX = offset.value }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Claimed only once it heads left; rightward, it is never consumed, so the
                        // pages take it as soon as they see it go past their own slop.
                        val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                            if (over < 0f) { change.consume(); scope.launch { offset.snapTo((offset.value + over).coerceAtMost(0f)) } }
                        } ?: return@awaitEachGesture
                        val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                        tracker.addPosition(start.uptimeMillis, start.position)
                        horizontalDrag(start.id) { ch ->
                            tracker.addPosition(ch.uptimeMillis, ch.position)
                            val x = (offset.value + ch.positionChange().x).coerceAtMost(0f)
                            scope.launch { offset.snapTo(x) }
                            ch.consume()
                        }
                        val fling = tracker.calculateVelocity().x
                        scope.launch {
                            if (offset.value < -width * 0.4f || fling < -1800f) {
                                offset.animateTo(-width.toFloat(), motion.glide())
                                remove()
                                offset.snapTo(0f)
                            } else offset.animateTo(0f, motion.glide())
                        }
                    }
                },
        ) { content() }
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
