// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/tray/Tray.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.tray

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onSizeChanged
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.ui.kit.DragOrigin
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronLeft
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DeleteSweep
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Info
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LibraryAdd
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.kit.LocalDrag
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.dragSource
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert

/**
 * The colours being worked with, on every screen above the bar. A tap puts one in the editor; a
 * hold opens a menu to move or remove it; a hold and a move carries it to any tool, along the
 * tray to put it somewhere else, or onto the Remove zone. Anything dropped here is copied in.
 */
@Composable
fun Tray() {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val drag = LocalDrag.current
    val motion = LocalMotion.current
    val swatches by rememberQuery(emptyList<Swatch>()) { it.swatches(it.trayId) }
    val hovering = drag.hovering == "tray"
    val border by animateColorAsState(if (hovering) MaterialTheme.colorScheme.primary else Color.Transparent, motion.snap(), label = "tray")
    val list = rememberLazyListState()
    var lastSize by remember { mutableStateOf(-1) }
    LaunchedEffect(swatches.size) {
        // A colour added at the end scrolls into view; the first load stays where it is.
        if (lastSize >= 0 && swatches.size > lastSize) {
            if (motion.reduced) list.scrollToItem(swatches.size) else list.animateScrollToItem(swatches.size)
        }
        lastSize = swatches.size
    }
    val moved = stringResource(R.string.tray_moved)
    fun reorder(id: Long, to: Int) {
        val ids = swatches.map { it.id }.toMutableList()
        val from = ids.indexOf(id)
        if (from < 0) return
        ids.removeAt(from)
        ids.add(to.coerceIn(0, ids.size), id)
        if (ids == swatches.map { it.id }) return
        host.change(moved) { host.store.reorderSwatches(host.store.trayId, ids) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .coachTarget("tray")
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(2.dp, border)
            .dropTarget("tray", accept = { it.paletteId != host.store.trayId }) { o, _ ->
                host.addToTray(o.colour)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { host.addToTray(host.session.committed); haptics.click() }) {
            Icon(Icons.Outlined.Add, stringResource(R.string.tray_add))
        }
        if (swatches.isEmpty()) {
            Text(stringResource(R.string.tray_empty), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        } else {
            // Each item is a 48dp button round its 34dp swatch, so they sit side by side with no gap.
            LazyRow(Modifier.weight(1f), state = list, contentPadding = PaddingValues(horizontal = 4.dp)) {
                itemsIndexed(swatches, key = { _, s -> s.id }) { i, s ->
                    Box(Modifier.animateItem(fadeInSpec = motion.fadeIn(), placementSpec = motion.glide(), fadeOutSpec = motion.fadeOut())) {
                        TraySwatch(s, i, swatches.size, onMove = { to -> reorder(s.id, to) }, onDropHere = { o, before -> reorder(o.swatchId ?: return@TraySwatch, if (before) i else i + 1) })
                    }
                }
            }
        }
        TrayMenu(swatches)
    }
}

/**
 * One colour in the tray. While another tray colour is carried over it, a bar shows on the side
 * it will land.
 */
@Composable
private fun TraySwatch(s: Swatch, index: Int, count: Int, onMove: (Int) -> Unit, onDropHere: (DragOrigin, Boolean) -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val drag = LocalDrag.current
    var menu by remember { mutableStateOf(false) }
    val edit = stringResource(R.string.edit)
    val remove = stringResource(R.string.tray_remove)
    val removed = stringResource(R.string.tray_removed)
    val left = stringResource(R.string.move_left)
    val right = stringResource(R.string.move_right)
    val use = stringResource(R.string.tray_use)
    val options = stringResource(R.string.colour_options)
    val detail = stringResource(R.string.detail_title)
    val copy = stringResource(R.string.copy)
    val near = nameOf(s.colour)
    val said = spoken(host.prefs, s.colour, s.name.ifEmpty { near })
    val position = stringResource(R.string.tray_position, index + 1, count)
    val target = "tray-${s.id}"
    val over = drag.hovering == target
    var width by remember { mutableStateOf(0f) }
    val before = over && (drag.pointer.x - leftEdge(target, drag)) < width / 2
    val bar = MaterialTheme.colorScheme.primary
    Box {
        Box(
            Modifier
                .size(48.dp)
                .onSizeChanged { width = it.width.toFloat() }
                .semantics {
                    contentDescription = said
                    stateDescription = position
                    customActions = listOfNotNull(
                        CustomAccessibilityAction(edit) { host.session.commit(s.colour); true },
                        CustomAccessibilityAction(detail) { host.openDetail(s.colour, s.id); true },
                        CustomAccessibilityAction(copy) { host.copy(Formats.Hex.write(s.colour)); true },
                        if (index > 0) CustomAccessibilityAction(left) { onMove(index - 1); true } else null,
                        if (index < count - 1) CustomAccessibilityAction(right) { onMove(index + 1); true } else null,
                        CustomAccessibilityAction(remove) { host.change(removed) { host.store.deleteSwatch(s.id) }; true },
                    )
                }
                .dropTarget(target, accept = { it.paletteId == host.store.trayId && it.swatchId != s.id }) { o, at ->
                    onDropHere(o, at.x < width / 2)
                }
                .dragSource(
                    origin = { DragOrigin(s.colour, s.id, s.paletteId) },
                    onTap = { host.session.commit(s.colour); haptics.click() },
                    onHold = { menu = true },
                    tapLabel = use,
                    holdLabel = options,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Swatch(
                s.colour,
                Modifier
                    .size(34.dp)
                    .drawWithContent {
                        drawContent()
                        if (over) {
                            val x = if (before) 0f else size.width - 3.dp.toPx()
                            drawRect(bar, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                        }
                    },
                SquircleShape(10.dp),
            )
        }
        DropdownMenu(menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.tray_use)) }, leadingIcon = { Icon(Icons.Outlined.Colorize, null) }, onClick = {
                menu = false; host.session.commit(s.colour); haptics.click()
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.detail_title)) }, leadingIcon = { Icon(Icons.Outlined.Info, null) }, onClick = {
                menu = false; host.openDetail(s.colour, s.id)
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.copy)) }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) }, onClick = {
                // Says nothing more: below Android 13 copy() says what was copied, and above it the system does.
                menu = false; host.copy(Formats.Hex.write(s.colour))
            })
            if (index > 0) DropdownMenuItem(text = { Text(left) }, leadingIcon = { Icon(Icons.Outlined.ChevronLeft, null) }, onClick = { menu = false; onMove(index - 1) })
            if (index < count - 1) DropdownMenuItem(text = { Text(right) }, leadingIcon = { Icon(Icons.Outlined.ChevronRight, null) }, onClick = { menu = false; onMove(index + 1) })
            HorizontalDivider()
            DropdownMenuItem(text = { Text(remove) }, leadingIcon = { Icon(Icons.Outlined.Delete, null) }, onClick = {
                menu = false; haptics.confirm(); host.change(removed) { host.store.deleteSwatch(s.id) }
            })
        }
    }
}

/** The left edge, in the root, of the drop target [id], or 0 before it has been placed. */
private fun leftEdge(id: String, drag: com.wasimaster.wmchroma.ui.kit.DragState): Float = drag.boundsOf(id)?.left ?: 0f

/**
 * While a tray colour, or a colour from the palette being edited, is carried, a zone over the
 * bottom of the screen takes it out. Place it last in the shell, over everything it covers.
 */
@Composable
fun TrayRemoveZone(modifier: Modifier = Modifier) {
    val host = LocalHost.current
    val drag = LocalDrag.current
    val motion = LocalMotion.current
    val trayRemoved = stringResource(R.string.tray_removed)
    val removed = stringResource(R.string.removed)
    val takes: (DragOrigin) -> Boolean = { it.swatchId != null && (it.paletteId == host.store.trayId || it.removable) }
    val carried = drag.dragging?.takeIf(takes)
    // Kept while the zone slides away, so its words do not change on the way out.
    var fromTray by remember { mutableStateOf(true) }
    if (carried != null) fromTray = carried.paletteId == host.store.trayId
    androidx.compose.animation.AnimatedVisibility(
        carried != null, modifier,
        enter = androidx.compose.animation.fadeIn(motion.fadeIn()) + androidx.compose.animation.slideInVertically(motion.glide()) { it },
        exit = androidx.compose.animation.fadeOut(motion.fadeOut()) + androidx.compose.animation.slideOutVertically(motion.glide()) { it },
    ) {
        val over = drag.hovering == "tray-remove"
        val bg by animateColorAsState(if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer, motion.snap(), label = "remove")
        val ink = if (over) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
        Row(
            Modifier.fillMaxWidth().height(72.dp).background(bg).navigationBarsPadding()
                .dropTarget("tray-remove", accept = takes, priority = 10) { o, _ ->
                    val id = o.swatchId ?: return@dropTarget
                    host.change(if (o.paletteId == host.store.trayId) trayRemoved else removed) { host.store.deleteSwatch(id) }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.Delete, null, tint = ink)
            Text(stringResource(if (fromTray) R.string.tray_drop_remove else R.string.palette_drop_remove), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleSmall, color = ink)
        }
    }
}

@Composable
private fun TrayMenu(swatches: List<Swatch>) {
    val host = LocalHost.current
    var open by remember { mutableStateOf(false) }
    val saved = stringResource(R.string.tray_saved)
    val cleared = stringResource(R.string.tray_cleared)
    val name = stringResource(R.string.tray_palette_name)
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more)) }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.tray_save)) }, leadingIcon = { Icon(Icons.Outlined.LibraryAdd, null) }, enabled = swatches.isNotEmpty(), onClick = {
                open = false
                host.write { host.store.createPalette(name, swatches.map { it.colour }, Kind.PALETTE, names = swatches.map { it.name }) }
                host.say(saved)
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.tray_clear)) }, leadingIcon = { Icon(Icons.Outlined.DeleteSweep, null) }, enabled = swatches.isNotEmpty(), onClick = {
                open = false
                host.change(cleared) { host.store.clearPalette(host.store.trayId) }
            })
        }
    }
}
