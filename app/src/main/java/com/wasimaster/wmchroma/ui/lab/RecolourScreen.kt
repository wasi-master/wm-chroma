package com.wasimaster.wmchroma.ui.lab

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.image.Recolour
import com.wasimaster.wmchroma.engine.image.RecolourMode
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.capture.decodeImage
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.common.WallpaperTargetDialog
import com.wasimaster.wmchroma.ui.common.applyWallpaper
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.files.OutFile
import com.wasimaster.wmchroma.ui.files.rememberSaver
import com.wasimaster.wmchroma.ui.files.shareFile
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import com.wasimaster.wmchroma.ui.kit.Corners

private fun RecolourMode.label(): Int = when (this) {
    RecolourMode.SWAP -> R.string.recolour_swap
    RecolourMode.MAP -> R.string.recolour_map
    RecolourMode.DUOTONE -> R.string.recolour_duotone
    RecolourMode.POSTER -> R.string.recolour_poster
    RecolourMode.GRADE -> R.string.recolour_grade
}

private fun RecolourMode.about(): Int = when (this) {
    RecolourMode.SWAP -> R.string.recolour_swap_sum
    RecolourMode.MAP -> R.string.recolour_map_sum
    RecolourMode.DUOTONE -> R.string.recolour_duotone_sum
    RecolourMode.POSTER -> R.string.recolour_poster_sum
    RecolourMode.GRADE -> R.string.recolour_grade_sum
}

/** The order the ways are offered in: the one that keeps the photo most like itself first. */
private val MODES = listOf(RecolourMode.GRADE, RecolourMode.SWAP, RecolourMode.MAP, RecolourMode.DUOTONE, RecolourMode.POSTER)

/** A setting that is on or off, with a line on what it does. */
@Composable
private fun SwitchRow(title: Int, summary: Int, on: Boolean, onChange: (Boolean) -> Unit) {
    // One switch, label and all: the row is what TalkBack and a tap both toggle.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (summary != 0) Text(stringResource(summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, null)
    }
}

/** A slider with its name above and what each end does beside it. */
@Composable
private fun TuneSlider(label: Int, value: Float, range: ClosedFloatingPointRange<Float>, low: Int, high: Int, onChange: (Float) -> Unit) {
    val name = stringResource(label)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(low), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(value, onChange, Modifier.weight(1f).padding(horizontal = 8.dp).semantics { contentDescription = name }, valueRange = range)
            Text(stringResource(high), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The pixels of [b], row by row. */
private fun pixelsOf(b: Bitmap): IntArray = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

/**
 * A photo in the Lab's colours: chosen from the photo picker (no permission), recoloured four
 * ways, the original a hold away, and out as a picture or the wallpaper.
 */
@Composable
fun RecolourScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val lab = host.lab
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = lab.set.toList().ifEmpty { fallbackColours(lab.base) }
    var uri by rememberSaveable { mutableStateOf<String?>(null) }
    var modeId by rememberSaveable { mutableStateOf(RecolourMode.GRADE.id) }
    val mode = RecolourMode.of(modeId)
    var strength by rememberSaveable { mutableFloatStateOf(1f) }
    var reverse by rememberSaveable { mutableStateOf(false) }
    var keepLight by rememberSaveable { mutableStateOf(true) }
    var balance by rememberSaveable { mutableFloatStateOf(0f) }
    var softness by rememberSaveable { mutableFloatStateOf(0.25f) }
    var greys by rememberSaveable { mutableFloatStateOf(0f) }
    var skin by rememberSaveable { mutableStateOf(false) }
    var colourfulness by rememberSaveable { mutableFloatStateOf(0f) }
    var contrast by rememberSaveable { mutableFloatStateOf(0f) }
    var split by rememberSaveable { mutableStateOf(false) }
    var splitAt by remember { mutableFloatStateOf(0.5f) }
    val options = com.wasimaster.wmchroma.engine.image.RecolourOptions(
        strength = strength.toDouble(), keepLight = keepLight, balance = balance.toDouble(), softness = softness.toDouble(),
        protectGreys = greys.toDouble(), protectSkin = skin, colourfulness = colourfulness.toDouble(), contrast = contrast.toDouble(),
    )
    fun reset() { strength = 1f; reverse = false; keepLight = true; balance = 0f; softness = 0.25f; greys = 0f; skin = false; colourfulness = 0f; contrast = 0f }
    var original by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val photo by produceState<Bitmap?>(null, uri) {
        value = uri?.let { u -> withContext(Dispatchers.IO) { decodeImage(context, Uri.parse(u), 900) } }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked -> if (picked != null) { uri = picked.toString(); haptics.click() } }
    fun choose() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    val pixels = remember(photo) { photo?.let(::pixelsOf) }
    // The plan is made once from the preview's pixels and applied to the full photo too, so the
    // file that goes out looks as the preview did.
    val plan by produceState<Recolour.Plan?>(null, pixels, palette, mode, reverse) {
        val p = pixels ?: run { value = null; return@produceState }
        val b = photo ?: return@produceState
        value = withContext(Dispatchers.Default) { Recolour.plan(p, b.width, b.height, palette, mode, reverse) }
    }
    val result by produceState<ImageBitmap?>(null, plan, options) {
        val pl = plan ?: return@produceState
        val p = pixels ?: return@produceState
        val b = photo ?: return@produceState
        delay(16)
        value = withContext(Dispatchers.Default) { Bitmap.createBitmap(pl.apply(p, options), b.width, b.height, Bitmap.Config.ARGB_8888).asImageBitmap() }
    }
    val title = stringResource(R.string.tool_recolour)
    val saved = stringResource(R.string.file_saved)
    val failed = stringResource(R.string.save_failed)
    val done = stringResource(R.string.wall_set_done)
    val refused = stringResource(R.string.wall_set_failed)
    val saver = rememberSaver { ok -> host.say(if (ok) saved else failed) }
    val working = stringResource(R.string.working)
    /** The whole photo, up to 4096 pixels on its long side, recoloured as the preview is. */
    suspend fun full(): Bitmap? {
        val u = uri ?: return null
        val pl = plan ?: return null
        return withContext(Dispatchers.Default) {
            val big = withContext(Dispatchers.IO) { decodeImage(context, Uri.parse(u), 4096) } ?: return@withContext null
            Bitmap.createBitmap(pl.apply(pixelsOf(big), options), big.width, big.height, Bitmap.Config.ARGB_8888)
        }
    }
    suspend fun jpeg(): OutFile? = full()?.let { b ->
        withContext(Dispatchers.Default) { OutFile("recoloured.jpg", "image/jpeg", ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()) }
    }
    fun busyWith(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { try { block() } finally { busy = false } }
    }

    LabScaffold(title, onBack, guide = RECOLOUR_GUIDE, tour = RECOLOUR_TOUR, set = true, actionCount = 1, actions = {
        if (uri != null) IconButton(onClick = { choose() }) { Icon(Icons.Outlined.PhotoLibrary, stringResource(R.string.recolour_choose)) }
    }) {
        val b = photo
        if (uri == null || b == null) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (uri != null) CircularProgressIndicator(Modifier.semantics { contentDescription = working })
                else {
                    Text(stringResource(R.string.recolour_empty), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { choose() }, Modifier.padding(top = 16.dp).coachTarget("recolour-photo"), shape = Corners.pill) {
                        Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp))
                        Text(stringResource(R.string.recolour_choose), Modifier.padding(start = 8.dp))
                    }
                }
            }
            return@LabScaffold
        }
        val picture: @Composable (Modifier) -> Unit = { m ->
            val said = stringResource(R.string.recolour_said)
            val showingOriginal = stringResource(R.string.recolour_showing_original)
            val showingNew = stringResource(R.string.recolour_showing_new)
            val toggleLabel = stringResource(R.string.recolour_toggle_original)
            val lineName = stringResource(R.string.recolour_split_line)
            Box(
                m.aspectRatio(b.width.toFloat() / b.height).clip(SquircleShape(20.dp)).background(LocalChromaColors.current.surround)
                    .pointerInput(split) { if (!split) detectTapGestures(onPress = { original = true; haptics.tick(); tryAwaitRelease(); original = false }) }
                    .semantics {
                        contentDescription = said
                        // Holding is a gesture only a finger can make: an action does the same, and stays until it is used again.
                        if (!split) {
                            stateDescription = if (original) showingOriginal else showingNew
                            customActions = listOf(CustomAccessibilityAction(toggleLabel) { original = !original; true })
                        }
                    }
                    .coachTarget("recolour-photo"),
                contentAlignment = Alignment.Center,
            ) {
                val shown = if (original) b.asImageBitmap() else result
                if (shown == null) CircularProgressIndicator(Modifier.semantics { contentDescription = working })
                else Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                // Side by side: the original left of the line, the result right of it; drag to move the line.
                if (split && !original && shown != null) {
                    val before = remember(b) { b.asImageBitmap() }
                    Image(
                        before, null,
                        Modifier.fillMaxSize().drawWithContent { clipRect(right = size.width * splitAt) { this@drawWithContent.drawContent() } },
                        contentScale = ContentScale.Fit,
                    )
                    Box(
                        Modifier.fillMaxSize().pointerInput(Unit) {
                            detectDragGestures { change, _ -> splitAt = (change.position.x / size.width).coerceIn(0f, 1f) }
                        }.semantics {
                            // The line moves like a slider for those who can't drag it.
                            contentDescription = lineName
                            progressBarRangeInfo = ProgressBarRangeInfo(splitAt, 0f..1f)
                            setProgress { v -> splitAt = v.coerceIn(0f, 1f); true }
                        }.drawBehind {
                            val x = size.width * splitAt
                            drawLine(androidx.compose.ui.graphics.Color.White, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), strokeWidth = 2.dp.toPx())
                            drawCircle(androidx.compose.ui.graphics.Color.White, 12.dp.toPx(), androidx.compose.ui.geometry.Offset(x, size.height / 2))
                        },
                    )
                }
            }
        }
        val controls: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(if (split) R.string.recolour_split_note else R.string.recolour_hold), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(split, { split = !split; original = false; haptics.tick() }, label = { Text(stringResource(R.string.recolour_split)) })
            }
            ChipRow(Modifier.padding(vertical = 4.dp).coachTarget("recolour-modes")) {
                for (m in MODES) FilterChip(mode == m, { modeId = m.id; haptics.tick() }, label = { Text(stringResource(m.label())) })
            }
            ToolNote(stringResource(mode.about()))
            Column(Modifier.coachTarget("recolour-strength")) {
                ToolHeading(R.string.recolour_tone)
                if (mode == RecolourMode.MAP || mode == RecolourMode.DUOTONE || mode == RecolourMode.POSTER) SwitchRow(R.string.recolour_keep_light, R.string.recolour_keep_light_sum, keepLight) { keepLight = it; haptics.click() }
                if (mode != RecolourMode.POSTER) SwitchRow(R.string.recolour_reverse, 0, reverse) { reverse = it; haptics.click() }
                if (mode == RecolourMode.MAP || mode == RecolourMode.DUOTONE) TuneSlider(R.string.recolour_balance, balance, -1f..1f, R.string.recolour_balance_dark, R.string.recolour_balance_light) { balance = it }
                if (mode == RecolourMode.POSTER) TuneSlider(R.string.recolour_softness, softness, 0f..1f, R.string.recolour_hard, R.string.recolour_soft) { softness = it }
                ToolHeading(R.string.recolour_protect)
                SwitchRow(R.string.recolour_skin, R.string.recolour_skin_sum, skin) { skin = it; haptics.click() }
                TuneSlider(R.string.recolour_greys, greys, 0f..1f, R.string.recolour_greys_none, R.string.recolour_greys_all) { greys = it }
                ToolHeading(R.string.recolour_finish)
                TuneSlider(R.string.recolour_strength_label, strength, 0f..1f, R.string.recolour_original, R.string.recolour_full) { strength = it }
                TuneSlider(R.string.recolour_colourfulness, colourfulness, -1f..1f, R.string.recolour_muted, R.string.recolour_rich) { colourfulness = it }
                TuneSlider(R.string.recolour_contrast, contrast, -1f..1f, R.string.recolour_flat, R.string.recolour_punchy) { contrast = it }
                androidx.compose.material3.TextButton(onClick = { reset(); haptics.click() }, Modifier.padding(horizontal = 8.dp)) { Text(stringResource(R.string.recolour_reset)) }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).coachTarget("recolour-actions"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(onClick = { busyWith { jpeg()?.let { shareFile(context, it, title) } } }, enabled = !busy, shape = Corners.pill) { Text(stringResource(R.string.share)) }
                OutlinedButton(onClick = { busyWith { jpeg()?.let { saver(it) } } }, enabled = !busy, shape = Corners.pill) { Text(stringResource(R.string.save_file)) }
                OutlinedButton(onClick = { asking = true }, enabled = !busy, shape = Corners.pill) { Text(stringResource(R.string.wall_set)) }
            }
            // Empty until the photo is being made, so the buttons going dim is said, not only seen.
            Text(if (busy) working else "", Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (LocalRoom.current.split) {
            SidePanes(main = { picture(Modifier.align(Alignment.Center).padding(16.dp)) }) {
                Spacer(Modifier.height(8.dp))
                controls()
                Spacer(Modifier.height(32.dp))
            }
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            picture(Modifier.align(Alignment.CenterHorizontally).padding(16.dp).widthIn(max = 560.dp).heightIn(max = 440.dp))
            controls()
        }
    }
    if (asking) WallpaperTargetDialog({ asking = false }) { target ->
        busyWith {
            val ok = runCatching { full()?.let { withContext(Dispatchers.IO) { applyWallpaper(context.applicationContext, it, target) } } ?: false }.getOrDefault(false)
            Toast.makeText(context.applicationContext, if (ok) done else refused, Toast.LENGTH_SHORT).show()
        }
    }
}
