package com.wasimaster.wmchroma.ui.lab

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import com.wasimaster.wmchroma.ui.capture.decodeImage
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.style.TextOverflow
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ScreenPickActivity
import com.wasimaster.wmchroma.data.HistoryItem
import com.wasimaster.wmchroma.data.Palette
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.data.Swatch
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.names.Describe
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.ui.Collect
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.LocalOpen
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.common.wallpaperColours
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.pickers.ChannelSlider
import com.wasimaster.wmchroma.ui.pickers.PlaneView
import com.wasimaster.wmchroma.ui.pickers.PlaneWords
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoCamera
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoLibrary
import com.wasimaster.wmchroma.ui.kit.Corners

/**
 * A sheet for choosing one colour, anywhere in the Lab. Three ways in: pick it on a square,
 * take one already kept (in Pick, the Lab, the tray, history or a palette), or capture one (the
 * wallpaper, recent captures, the camera or a photo right in the sheet, or the screen, which
 * sends it back here). A tap shows a colour in the preview; Use hands it to the tool.
 *
 * [key] names the slot the colour is for, so a capture screen knows where to send its colour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColourChooser(title: String, initial: Colour, key: String, onDismiss: () -> Unit, onPick: (Colour) -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var current by remember { mutableStateOf(initial) }
    var hue by remember { mutableDoubleStateOf(initial.to(Space.HSV).c1.takeUnless { it.isNaN() } ?: 0.0) }
    var text by remember(current) { mutableStateOf(Formats.Hex.write(current)) }
    // Pick, Saved and Capture sit side by side: a swipe moves between them as the tabs do.
    val pager = androidx.compose.foundation.pager.rememberPagerState { 3 }
    val tab = pager.currentPage
    val pagerScope = androidx.compose.runtime.rememberCoroutineScope()
    // A colour captured here goes into the history as a capture, as one from the capture screens
    // does, once it is used: only if the preview still shows it.
    var caught by remember { mutableStateOf<Pair<String, Source>?>(null) }
    val use = {
        haptics.confirm()
        caught?.let { (hex, source) -> if (hex == Formats.Hex.write(current)) host.remember(current, source) }
        onPick(current); onDismiss()
    }
    // On a phone on its side the sheet cannot hold a fixed-height body under its header, so the
    // whole of it scrolls as one and the picker keeps to a height that leaves the header in view.
    val short = com.wasimaster.wmchroma.ui.common.LocalRoom.current.short
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().then(if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(bottom = 16.dp)) {
            Text(title, Modifier.padding(horizontal = 20.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Swatch(current, Modifier.size(56.dp), SquircleShape(16.dp), label = spoken(host.prefs, current, nameOf(current)))
                OutlinedTextField(
                    text,
                    { t -> text = t; Parse.colour(t)?.let { current = it; it.to(Space.HSV).c1.takeUnless { h -> h.isNaN() }?.let { h -> hue = h } } },
                    Modifier.weight(1f).padding(horizontal = 12.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                    label = { Text(stringResource(R.string.chooser_value)) },
                    // A value that reads as no colour says so, rather than leaving the preview as it was.
                    isError = Parse.colour(text) == null,
                    supportingText = if (Parse.colour(text) == null) ({ Text(stringResource(R.string.chooser_value_invalid)) }) else null,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { use() }),
                )
                Button(onClick = use, shape = Corners.pill) { Text(stringResource(R.string.chooser_use)) }
            }
            SecondaryTabRow(tab, containerColor = androidx.compose.ui.graphics.Color.Transparent) {
                for ((i, label) in listOf(R.string.chooser_tab_pick, R.string.chooser_tab_saved, R.string.chooser_tab_capture).withIndex()) {
                    Tab(tab == i, { pagerScope.launch { pager.animateScrollToPage(i) }; haptics.tick() }, text = { Text(stringResource(label)) })
                }
            }
            val choose: (Colour) -> Unit = { c ->
                current = c; haptics.click()
                c.to(Space.HSV).c1.takeUnless { it.isNaN() }?.let { hue = it }
            }
            androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, beyondViewportPageCount = 2) { page ->
            Column(Modifier.fillMaxWidth().then(if (short) Modifier else Modifier.heightIn(min = 320.dp, max = 560.dp).verticalScroll(rememberScrollState())).padding(top = 12.dp)) {
                when (page) {
                    0 -> {
                        var settled by remember { mutableStateOf(current) }
                        com.wasimaster.wmchroma.ui.pick.PickerPanel(current, settled, hue, onHue = { hue = it }, onPreview = { current = it }, onCommit = { current = it; settled = it }, aspect = 1.5f, areaMaxHeight = if (short) 180.dp else androidx.compose.ui.unit.Dp.Unspecified)
                    }
                    1 -> SavedPart(current, choose)
                    else -> CapturePart(
                        current, choose, title, key, onLeave = onDismiss, active = pager.currentPage == 2,
                        preview = { c -> current = c; c.to(Space.HSV).c1.takeUnless { it.isNaN() }?.let { hue = it } },
                        caught = { c, source -> caught = Formats.Hex.write(c) to source },
                    )
                }
            }
            }
        }
    }
}

/** Colours already kept somewhere in the app, each group in its own row. Also the Saved tab of the picker other apps open. */
@Composable
internal fun SavedPart(current: Colour, choose: (Colour) -> Unit) {
    val host = LocalHost.current
    val tray by rememberQuery(emptyList<Swatch>()) { it.swatches(it.trayId) }
    val recent by rememberQuery(emptyList<HistoryItem>()) { it.history(40) }
    val palettes by rememberQuery(emptyList<Palette>()) { s -> s.palettes().take(12) }
    ChoiceRow(stringResource(R.string.chooser_in_pick), listOf(host.session.committed), current, choose)
    ChoiceRow(stringResource(R.string.chooser_lab), listOf(host.lab.base) + host.lab.set, current, choose)
    ChoiceRow(stringResource(R.string.chooser_tray), tray.map { it.colour }, current, choose, empty = stringResource(R.string.chooser_tray_empty))
    ChoiceRow(stringResource(R.string.chooser_recent), recent.map { it.colour }.distinctBy { Formats.Hex.write(it) }.take(16), current, choose)
    val untitled = stringResource(R.string.lab_palette_untitled)
    for (p in palettes) ChoiceRow(p.name.ifBlank { untitled }, p.swatches.map { it.colour }, current, choose)
}

/** What the Capture tab shows in place of its list: the camera, or a photo, right in the sheet. */
private enum class Live { CAMERA, PHOTO }

/**
 * Colours from outside the app: the wallpaper and recent captures, the camera and a photo right
 * here, or the screen, which leaves the app and sends its colour back to the tool when it is done.
 * The camera runs only while this tab is [active].
 */
@Composable
private fun CapturePart(
    current: Colour,
    choose: (Colour) -> Unit,
    title: String,
    key: String,
    onLeave: () -> Unit,
    active: Boolean,
    preview: (Colour) -> Unit,
    caught: (Colour, Source) -> Unit,
) {
    val host = LocalHost.current
    val context = LocalContext.current
    val open = LocalOpen.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val wall = remember { wallpaperColours(context) }
    val captured by rememberQuery(emptyList<HistoryItem>()) { s -> s.history(80).filter { it.source == Source.CAMERA || it.source == Source.PHOTO || it.source == Source.SCREEN }.take(16) }
    var live by remember { mutableStateOf<Live?>(null) }
    var photo by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    // Swiped to another tab, the camera stops; a photo stays for when the tab is back.
    LaunchedEffect(active) { if (!active && live == Live.CAMERA) live = null }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true; failed = false
        scope.launch {
            val b = withContext(Dispatchers.IO) { decodeImage(context, uri) }
            loading = false
            if (b == null) failed = true else { photo = b; live = Live.PHOTO }
        }
    }
    fun choosePhoto() = photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun go(route: String?) {
        host.collecting = Collect(key, title)
        onLeave()
        if (route != null) open(route)
        else context.startActivity(Intent(context, ScreenPickActivity::class.java).putExtra(ScreenPickActivity.EXTRA_DELAY, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    val shot = photo
    when {
        live == Live.CAMERA -> InlineCamera(onTake = { c -> choose(c); caught(c, Source.CAMERA) }, onFull = { go("capture/camera") }, onClose = { live = null })
        live == Live.PHOTO && shot != null -> InlinePhoto(
            shot, current,
            preview = { c -> preview(c); caught(c, Source.PHOTO) },
            choose = { c -> choose(c); caught(c, Source.PHOTO) },
            onAnother = { choosePhoto() },
            onClose = { live = null; photo = null },
        )
        else -> {
            if (wall.isNotEmpty()) ChoiceRow(stringResource(R.string.chooser_wallpaper), wall, current, choose)
            ChoiceRow(stringResource(R.string.chooser_captured), captured.map { it.colour }, current, choose, empty = stringResource(R.string.chooser_captured_none))
            Text(stringResource(R.string.chooser_capture_new), Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.chooser_capture_note), Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChipRow(Modifier.padding(vertical = 8.dp), padding = 20.dp) {
                CaptureButton(Icons.Outlined.PhotoCamera, R.string.capture_camera) { live = Live.CAMERA }
                CaptureButton(Icons.Outlined.PhotoLibrary, R.string.capture_photo) { choosePhoto() }
                if (Build.VERSION.SDK_INT >= 26) CaptureButton(Icons.Outlined.Colorize, R.string.capture_screen) { go(null) }
            }
            if (loading) {
                val working = stringResource(R.string.working)
                CircularProgressIndicator(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).size(32.dp).semantics { contentDescription = working })
            } else if (failed) {
                Text(stringResource(R.string.photo_failed), Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun CaptureButton(icon: ImageVector, label: Int, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, shape = Corners.pill) {
        Icon(icon, null, Modifier.size(18.dp))
        Text(stringResource(label), Modifier.padding(start = 8.dp))
    }
}

/** A labelled row of colours to choose from; the one in the preview is ringed. */
@Composable
fun ChoiceRow(label: String, colours: List<Colour>, current: Colour?, choose: (Colour) -> Unit, empty: String? = null) {
    if (colours.isEmpty() && empty == null) return
    Text(label, Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (colours.isEmpty()) {
        Text(empty.orEmpty(), Modifier.padding(horizontal = 20.dp).heightIn(min = 40.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val curHex = current?.let { Formats.Hex.write(it) }
    val ring = MaterialTheme.colorScheme.onSurface
    val prefs = LocalHost.current.prefs
    val show = stringResource(R.string.chooser_show)
    ChipRow(padding = 20.dp) {
        for (c in colours) {
            val hex = Formats.Hex.write(c)
            val on = hex == curHex
            val said = spoken(prefs, c, nameOf(c))
            Box(
                Modifier.minimumInteractiveComponentSize().size(40.dp).clip(SquircleShape(12.dp)).background(c.shown())
                    .border(if (on) 3.dp else 1.dp, if (on) ring else Color.Black.copy(alpha = 0.12f), SquircleShape(12.dp))
                    .clickable(onClickLabel = show) { choose(c) }
                    .semantics { contentDescription = said; selected = on },
            )
        }
    }
}
