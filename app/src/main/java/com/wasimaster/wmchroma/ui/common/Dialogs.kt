package com.wasimaster.wmchroma.ui.common

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import androidx.compose.material.icons.Icons
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Folder
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FolderOpen

/** Hands [text] to the system's share sheet. */
fun shareText(context: Context, text: String, title: String? = null) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        if (title != null) putExtra(Intent.EXTRA_TITLE, title)
    }
    context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** A strip of colours, edge to edge, each taking an equal share. */
@Composable
fun ColourStrip(colours: List<Colour>, modifier: Modifier = Modifier) {
    Row(modifier) {
        if (colours.isEmpty()) return@Row
        for (c in colours.take(24)) Swatch(c, Modifier.weight(1f).fillMaxHeight(), androidx.compose.ui.graphics.RectangleShape)
    }
}

/** Picks a palette to put [colours] in, or names a new one. */
@Composable
fun SaveToPaletteDialog(colours: List<Colour>, kind: com.wasimaster.wmchroma.data.Kind = com.wasimaster.wmchroma.data.Kind.PALETTE, onCreated: ((Long) -> Unit)? = null, onDismiss: () -> Unit) {
    val host = LocalHost.current
    val palettes by rememberQuery(emptyList<Palette>()) { it.palettes() }
    var name by remember { mutableStateOf("") }
    val saved = stringResource(R.string.saved_to)
    val fallback = stringResource(R.string.palette_default_name)
    val addTo = stringResource(R.string.save_to_palette)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_to_palette)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(name, { name = it.take(80) }, Modifier.weight(1f), singleLine = true, label = { Text(stringResource(R.string.new_palette)) }, placeholder = { Text(stringResource(R.string.new_palette_name)) })
                    TextButton(onClick = {
                        val n = name.trim().ifEmpty { fallback }
                        host.write { val id = host.store.createPalette(n, colours, kind = kind); onCreated?.invoke(id) }
                        host.say(saved.format(n)); onDismiss()
                    }) { Text(stringResource(R.string.create)) }
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(palettes, key = { it.id }) { p ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = addTo) {
                                host.write { host.store.addSwatches(p.id, colours) }
                                host.say(saved.format(p.name)); onDismiss()
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ColourStrip(p.swatches.map { it.colour }, Modifier.size(56.dp, 24.dp).clip(SquircleShape(6.dp)))
                            Text(p.name, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Picks where some palettes are kept: a folder there is, a new one by name, or none.
 * [current] is the folder they are all in now, which is marked.
 */
@Composable
fun FolderDialog(current: Long?, onDismiss: () -> Unit, onNew: (String) -> Unit, onPick: (Long?) -> Unit) {
    val folders by rememberQuery(emptyList<com.wasimaster.wmchroma.data.Folder>()) { it.folders() }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_move)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(name, { name = it.take(80) }, Modifier.weight(1f), singleLine = true, label = { Text(stringResource(R.string.folder_new)) })
                    TextButton(onClick = { onNew(name.trim()) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.create)) }
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    item {
                        FolderRow(stringResource(R.string.folder_none), Icons.Outlined.FolderOpen, current == null) { onPick(null) }
                    }
                    items(folders, key = { it.id }) { f ->
                        FolderRow(f.name, Icons.Outlined.Folder, current == f.id) { onPick(f.id) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun FolderRow(name: String, icon: androidx.compose.ui.graphics.vector.ImageVector, here: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(SquircleShape(12.dp)).selectable(here, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick).padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(icon, null, tint = if (here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(name, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge, color = if (here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

/** A one-field dialog for a name. */
@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it.take(200) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.field_name)) }) },
        confirmButton = { TextButton(onClick = { onDone(text.trim()) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** A small swatch row item that opens the detail sheet. */
@Composable
fun MiniSwatch(c: Colour, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalHost.current.prefs
    Swatch(c, modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = stringResource(R.string.open_details), onClick = onClick), SquircleShape(10.dp), label = spoken(p, c, nameOf(c)))
}
