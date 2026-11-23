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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.kit.DragOrigin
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
 * The colours being worked with, on every screen above the bar. A tap puts one in the editor;
 * a hold opens its detail; a hold and a move carries it to any tool. Anything dropped here is
 * copied in.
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
        if (lastSize >= 0 && swatches.size > lastSize) list.animateScrollToItem(swatches.size)
        lastSize = swatches.size
    }
    val edit = stringResource(R.string.edit)
    val remove = stringResource(R.string.tray_remove)
    val removed = stringResource(R.string.tray_removed)
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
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
            Text(stringResource(R.string.tray_empty), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        } else {
            LazyRow(Modifier.weight(1f), state = list, contentPadding = PaddingValues(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(swatches, key = { it.id }) { s ->
                    Box(Modifier.animateItem(fadeInSpec = motion.fadeIn(), placementSpec = motion.glide(), fadeOutSpec = motion.fadeOut())) {
                        Swatch(
                            s.colour,
                            Modifier
                                .size(38.dp)
                                .semantics {
                                    customActions = listOf(
                                        CustomAccessibilityAction(edit) { host.session.commit(s.colour); true },
                                        CustomAccessibilityAction(remove) { host.change(removed) { host.store.deleteSwatch(s.id) }; true },
                                    )
                                }
                                .dragSource(
                                    origin = { DragOrigin(s.colour, s.id, s.paletteId) },
                                    onTap = { host.session.commit(s.colour); haptics.click() },
                                    onHold = { host.openDetail(s.colour, s.id) },
                                ),
                            SquircleShape(10.dp),
                            label = s.name.ifEmpty { Describe.plain(s.colour) },
                        )
                    }
                }
            }
        }
        TrayMenu(swatches)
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
            DropdownMenuItem(text = { Text(stringResource(R.string.tray_save)) }, enabled = swatches.isNotEmpty(), onClick = {
                open = false
                host.write { host.store.createPalette(name, swatches.map { it.colour }, Kind.PALETTE, names = swatches.map { it.name }) }
                host.say(saved)
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.tray_clear)) }, enabled = swatches.isNotEmpty(), onClick = {
                open = false
                host.change(cleared) { host.store.clearPalette(host.store.trayId) }
            })
        }
    }
}
