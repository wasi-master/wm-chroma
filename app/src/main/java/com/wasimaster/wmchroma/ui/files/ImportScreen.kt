package com.wasimaster.wmchroma.ui.files

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.formats.Backup
import com.wasimaster.wmchroma.formats.PaletteFile
import com.wasimaster.wmchroma.formats.PaletteFiles
import com.wasimaster.wmchroma.formats.ReadResult
import com.wasimaster.wmchroma.formats.Reason
import com.wasimaster.wmchroma.formats.ShareCode
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ColourStrip
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.lab.ToolHeading
import com.wasimaster.wmchroma.ui.lab.ToolNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.wasimaster.wmchroma.ui.kit.Corners

@Composable
private fun reasonText(r: Reason): String = stringResource(
    when (r) {
        Reason.EMPTY -> R.string.import_empty
        Reason.TOO_BIG -> R.string.import_too_big
        Reason.NOT_THIS_FORMAT, Reason.UNSUPPORTED -> R.string.import_unknown
        Reason.TRUNCATED -> R.string.import_truncated
        Reason.NO_COLOURS -> R.string.import_no_colours
    },
)

/**
 * What the import screen found and is showing, before anything is saved. It can be a whole
 * library, too much for saved state, so it is held here and the screen saves only [key]: turned,
 * the screen finds its preview again, and a new visit starts empty.
 */
private class ImportPreview(val key: Long) {
    val found = mutableStateListOf<PaletteFile>()
    val chosen = mutableStateListOf<Boolean>()
    var backup by mutableStateOf<Backup.Data?>(null)
    var problem by mutableStateOf<Reason?>(null)
}

private var lastPreview: ImportPreview? = null

/**
 * Brings palettes in from files (ASE, ACO, GPL, Procreate, tokens, CSS, text), pasted text,
 * share codes and QR codes, and backs the library up and restores it.
 */
@Composable
fun ImportScreen(open: (String) -> Unit, onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val previewKey = rememberSaveable { kotlin.random.Random.nextLong() }
    val preview = remember { lastPreview?.takeIf { it.key == previewKey } ?: ImportPreview(previewKey).also { lastPreview = it } }
    val found = preview.found
    val chosen = preview.chosen
    var backup by preview::backup
    var withSettings by rememberSaveable { mutableStateOf(false) }
    var problem by preview::problem
    var text by rememberSaveable { mutableStateOf("") }
    var asReference by rememberSaveable { mutableStateOf(false) }
    val pendingFile by Wiring.pendingFile.collectAsState()

    fun show(r: ReadResult) {
        found.clear(); chosen.clear(); problem = null
        when (r) {
            is ReadResult.Ok -> {
                found.addAll(r.palettes); repeat(r.palettes.size) { chosen += true }
                // The list appears below the fold, so what was found is said.
                host.say(context.resources.getQuantityString(R.plurals.import_found_n, r.palettes.size, r.palettes.size))
            }
            is ReadResult.Bad -> problem = r.reason
        }
    }
    fun take(name: String, bytes: ByteArray) {
        scope.launch {
            val head = String(bytes, 0, minOf(bytes.size, 200), Charsets.UTF_8)
            val b = if (head.contains(Backup.FORMAT)) withContext(Dispatchers.Default) { Backup.read(String(bytes, Charsets.UTF_8)) } else null
            backup = b
            if (b != null) { found.clear(); chosen.clear(); problem = null; return@launch }
            val code = if (ShareCode.mentions(head)) ShareCode.decode(String(bytes, Charsets.UTF_8).trim()) else null
            show(if (code != null) ReadResult.Ok(listOf(code)) else withContext(Dispatchers.Default) { PaletteFiles.read(bytes, name) })
        }
    }
    LaunchedEffect(pendingFile) {
        pendingFile?.let { (n, b) -> Wiring.pendingFile.value = null; take(n, b) }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val r = withContext(Dispatchers.IO) { readUri(context, uri) }
            if (r == null) problem = Reason.TOO_BIG else take(r.first, r.second)
        }
    }
    val pastedName = stringResource(R.string.import_pasted_name)
    val backedUp = stringResource(R.string.backup_saved)
    val failed = stringResource(R.string.save_failed)
    val restoredWord = stringResource(R.string.backup_restored)
    val saver = rememberSaver { ok -> host.say(if (ok) backedUp else failed) }

    ToolScaffold(stringResource(R.string.import_title), onBack) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { picker.launch(arrayOf("*/*")) }, shape = Corners.pill) { Text(stringResource(R.string.import_open)) }
                    FilledTonalButton(onClick = { open("capture/scan") }, shape = Corners.pill) { Text(stringResource(R.string.import_scan)) }
                }
                ToolNote(stringResource(R.string.import_kinds))
            }
            item {
                OutlinedTextField(
                    text, { text = it.take(200_000) },
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 96.dp),
                    label = { Text(stringResource(R.string.import_paste_label)) },
                    placeholder = { Text(stringResource(R.string.import_paste_hint)) },
                    maxLines = 6,
                )
                Row(Modifier.padding(horizontal = 16.dp)) {
                    OutlinedButton(enabled = text.isNotBlank(), onClick = {
                        backup = null
                        val code = ShareCode.decode(text)
                        show(if (code != null) ReadResult.Ok(listOf(code)) else PaletteFiles.readText(text, pastedName))
                    }, shape = Corners.pill) { Text(stringResource(R.string.import_find)) }
                }
            }
            problem?.let { p -> item { Text(reasonText(p), Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) } }
            backup?.let { b ->
                item {
                    Surface(Modifier.fillMaxWidth().padding(16.dp), shape = SquircleShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.backup_found), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.backup_found_sum, b.palettes.size, b.history.size, b.gradients.size),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(Modifier.padding(top = 8.dp).toggleable(withSettings, role = Role.Switch) { withSettings = it }, verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.backup_with_settings), Modifier.weight(1f))
                                Switch(withSettings, null)
                            }
                            Button(onClick = {
                                haptics.confirm()
                                val data = b; backup = null
                                host.write { BackupIo.restore(host.store, host.prefs, data, withSettings) }
                                host.say(restoredWord)
                            }, Modifier.padding(top = 8.dp), shape = Corners.pill) { Text(stringResource(R.string.backup_restore)) }
                        }
                    }
                }
            }
            if (found.isNotEmpty()) {
                item { ToolHeading(R.string.import_found) }
                itemsIndexed(found) { i, p ->
                    val on = chosen.getOrElse(i) { false }
                    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { chosen[i] = it }.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(on, null)
                        Column(Modifier.weight(1f).padding(start = 4.dp, end = 16.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(pluralStringResource(R.plurals.colours_n, p.entries.size, p.entries.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            ColourStrip(p.colours.take(64), Modifier.padding(top = 6.dp).fillMaxWidth().height(28.dp).clip(SquircleShape(8.dp)))
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!asReference, { asReference = false }, label = { Text(stringResource(R.string.import_as_palettes)) })
                        FilterChip(asReference, { asReference = true }, label = { Text(stringResource(R.string.import_as_reference)) })
                    }
                    if (asReference) ToolNote(stringResource(R.string.import_reference_note))
                    Button(enabled = chosen.any { it }, modifier = Modifier.padding(16.dp), onClick = {
                        haptics.confirm()
                        val pick = found.filterIndexed { i, _ -> chosen.getOrElse(i) { false } }
                        val ref = asReference
                        host.write {
                            for (p in pick.asReversed()) {
                                if (ref) host.store.importLibrary(p.name, "import", p.entries.map { e -> Triple(e.name.ifBlank { Formats.Hex.write(e.colour) }, e.name, e.colour) })
                                else host.store.createPalette(p.name, p.colours, names = p.entries.map { it.name })
                            }
                        }
                        host.say(context.resources.getQuantityString(R.plurals.import_saved_n, pick.size, pick.size))
                        found.clear(); chosen.clear()
                        if (!ref) open("library")
                    }, shape = Corners.pill) { Text(stringResource(R.string.import_save)) }
                }
            }
            item { ToolHeading(R.string.backup_title) }
            item { ToolNote(stringResource(R.string.backup_note)) }
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        scope.launch {
                            val bytes = withContext(Dispatchers.IO) { BackupIo.write(host.store, host.prefs) }
                            saver(OutFile("wm-chroma-backup-${java.time.LocalDate.now()}.json", "application/json", bytes))
                        }
                    }, shape = Corners.pill) { Text(stringResource(R.string.backup_save)) }
                    OutlinedButton(onClick = { picker.launch(arrayOf("application/json", "*/*")) }, shape = Corners.pill) { Text(stringResource(R.string.backup_open)) }
                }
            }
        }
    }
}
