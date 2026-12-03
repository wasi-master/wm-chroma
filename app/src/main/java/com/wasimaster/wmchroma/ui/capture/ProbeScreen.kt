package com.wasimaster.wmchroma.ui.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.Wiring
import com.wasimaster.wmchroma.capture.Snapshots
import com.wasimaster.wmchroma.data.Kind
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.image.Quantise
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.EmptyNote
import com.wasimaster.wmchroma.ui.common.SaveToPaletteDialog
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.wasimaster.wmchroma.ui.kit.Corners

/** Reads a picture at no more than [maxSide] pixels on its long side, as a software bitmap. */
fun decodeImage(context: Context, uri: Uri, maxSide: Int = 1600): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val s = info.size
            val k = maxOf(s.width, s.height).toFloat() / maxSide
            if (k > 1f) d.setTargetSize((s.width / k).toInt().coerceAtLeast(1), (s.height / k).toInt().coerceAtLeast(1))
            d.setTargetColorSpace(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB))
        }.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val o = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
    }
}.getOrNull()

/** Places pins on the picture's main colours, found in OKLab. */
suspend fun findPalette(state: ProbeState, count: Int) {
    val clusters = withContext(Dispatchers.Default) { Quantise.palette(state.pixels, state.width, state.height, count) }
    state.place(clusters.map { Offset(it.x.toFloat(), it.y.toFloat()) })
}

/**
 * A photo from the gallery or a share, with pins on its main colours. The photo picker needs no
 * permission and shows only what the person chooses.
 */
@Composable
fun PhotoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val shared by Wiring.pendingImage.collectAsState()
    // Where the photo came from is kept, not its pixels: after the phone turns, or the app is
    // ended in the background, the photo is read again instead of the picker opening once more.
    var source by rememberSaveable { mutableStateOf<String?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun load(uri: String) {
        source = uri
        loading = true; failed = false
        scope.launch {
            val b = withContext(Dispatchers.IO) { decodeImage(context, Uri.parse(uri)) }
            loading = false
            if (b == null) failed = true else bitmap = b
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { load(it.toString()) } }
    fun choose() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    LaunchedEffect(shared) {
        shared?.let { load(it.toString()); Wiring.pendingImage.value = null }
    }
    LaunchedEffect(Unit) {
        val kept = source
        if (shared == null) { if (kept != null) load(kept) else choose() }
    }
    val b = bitmap
    ToolScaffold(stringResource(R.string.capture_photo), onBack, actions = {
        IconButton(onClick = { choose() }) { Icon(Icons.Outlined.PhotoLibrary, stringResource(R.string.choose_photo)) }
    }) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val working = stringResource(R.string.working)
                CircularProgressIndicator(Modifier.semantics { contentDescription = working })
            }
            b != null -> ProbeBody(b, Source.PHOTO, autoFind = true, onDelivered = onBack)
            else -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(stringResource(if (failed) R.string.photo_failed else R.string.photo_none), Modifier.padding(32.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { choose() }, shape = Corners.pill) { Text(stringResource(R.string.choose_photo)) }
            }
        }
    }
}

/** The last screen snapshot, to pick from at leisure. */
@Composable
fun SnapshotScreen(onBack: () -> Unit) {
    val b = remember { Snapshots.last }
    ToolScaffold(stringResource(R.string.capture_screen), onBack) {
        if (b == null) EmptyNote(stringResource(R.string.snap_none)) else ProbeBody(b, Source.SCREEN, autoFind = false, onDelivered = onBack)
    }
}

@Composable
fun ProbeBody(bitmap: Bitmap, source: Source, autoFind: Boolean, onDelivered: () -> Unit = {}, extra: @Composable () -> Unit = {}) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val state = rememberProbe(bitmap)
    val scope = rememberCoroutineScope()
    var finding by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    // How many colours to find: starts at the setting, and can be changed here for this picture.
    var count by remember { mutableIntStateOf(host.prefs[S.photoCount].coerceIn(1, MAX_PINS)) }
    val res = context.resources
    // The pins land on the picture with no sound: what was found is said.
    suspend fun find() {
        finding = true
        findPalette(state, count)
        finding = false
        host.say(res.getQuantityString(R.plurals.probe_found_n, state.pins.size, state.pins.size))
    }
    LaunchedEffect(bitmap) {
        if (autoFind) find()
    }
    val added = stringResource(R.string.added_to_tray)
    val working = stringResource(R.string.working)
    val countName = stringResource(R.string.s_photo_count)
    val picture: @Composable (Modifier) -> Unit = { sizing ->
        Box(sizing.background(LocalChromaColors.current.surround)) {
            Probe(state, Modifier.fillMaxSize())
            if (finding) CircularProgressIndicator(Modifier.align(Alignment.Center).semantics { contentDescription = working })
        }
    }
    val controls: @Composable () -> Unit = {
        val collect = host.collecting
        Text(
            if (collect != null) stringResource(R.string.collect_tap_pin, collect.label) else stringResource(R.string.probe_help),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall,
            color = if (collect != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PinStrip(state, onUse = if (collect == null) null else { c -> haptics.confirm(); host.remember(c, source); if (host.deliver(c)) onDelivered() })
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.probe_count, count), Modifier.widthIn(min = 96.dp), style = MaterialTheme.typography.labelLarge)
            Slider(
                count.toFloat(),
                { v -> val n = v.toInt(); if (n != count) { count = n; haptics.tick() } },
                Modifier.weight(1f).semantics { contentDescription = countName; stateDescription = count.toString() },
                valueRange = 1f..MAX_PINS.toFloat(),
                steps = MAX_PINS - 2,
                onValueChangeFinished = { scope.launch { find(); haptics.confirm() } },
            )
        }
        extra()
        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = {
                round++
                scope.launch { find() }
            }, shape = Corners.pill) { Text(stringResource(R.string.find_palette)) }
            com.wasimaster.wmchroma.ui.common.TrayButton({ state.colours }, after = { cs -> haptics.confirm(); cs.forEach { host.remember(it, source) } }) { click ->
                FilledTonalButton(enabled = state.pins.isNotEmpty(), onClick = click, shape = Corners.pill) { Text(stringResource(R.string.to_tray)) }
            }
            Button(enabled = state.pins.isNotEmpty(), onClick = { saving = true }, shape = Corners.pill) { Text(stringResource(R.string.save)) }
        }
    }
    // With room beside it, the picture takes the full height and its pins and buttons sit beside it.
    if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {
        picture(Modifier.weight(1f).fillMaxHeight())
        Column(Modifier.width(340.dp).fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState())) { controls() }
    } else Column(Modifier.fillMaxSize()) {
        picture(Modifier.weight(1f).fillMaxWidth())
        controls()
    }
    if (saving) {
        val cs = state.colours
        SaveToPaletteDialog(cs, kind = if (source == Source.PHOTO) Kind.IMAGE else Kind.PALETTE, onCreated = { id ->
            cs.forEach { host.remember(it, source) }
            if (host.prefs[S.keepPhotos]) keepPhoto(context, bitmap, id)?.let { path -> host.store.setExtra(id, "{\"photo\":\"$path\"}") }
        }) { saving = false }
    }
}

/** Keeps a small copy of the picture with the palette made from it, in the app's own files. */
private fun keepPhoto(context: Context, bitmap: Bitmap, paletteId: Long): String? = runCatching {
    val dir = File(context.filesDir, "photos").apply { mkdirs() }
    val f = File(dir, "$paletteId.jpg")
    val k = 1024f / maxOf(bitmap.width, bitmap.height)
    val small = if (k < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).toInt(), (bitmap.height * k).toInt(), true) else bitmap
    f.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    f.name
}.getOrNull()
