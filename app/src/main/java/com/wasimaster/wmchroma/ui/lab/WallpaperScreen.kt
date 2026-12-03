package com.wasimaster.wmchroma.ui.lab

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.art.Ground
import com.wasimaster.wmchroma.engine.art.PixelSize
import com.wasimaster.wmchroma.engine.art.SizeChoice
import com.wasimaster.wmchroma.engine.art.Template
import com.wasimaster.wmchroma.engine.art.Wallpaper
import com.wasimaster.wmchroma.engine.art.WallpaperSpec
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.SidePanes
import com.wasimaster.wmchroma.ui.common.WallpaperTargetDialog
import com.wasimaster.wmchroma.ui.common.applyWallpaper
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.deviceSize
import com.wasimaster.wmchroma.ui.common.drawScene
import com.wasimaster.wmchroma.ui.common.png
import com.wasimaster.wmchroma.ui.common.screenPixels
import com.wasimaster.wmchroma.ui.files.OutFile
import com.wasimaster.wmchroma.ui.files.rememberSaver
import com.wasimaster.wmchroma.ui.files.shareFile
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random
import com.wasimaster.wmchroma.ui.kit.Corners

private fun Template.label(): Int = when (this) {
    Template.BLOBS -> R.string.wall_t_blobs
    Template.WAVES -> R.string.wall_t_waves
    Template.HILLS -> R.string.wall_t_hills
    Template.STRIPES -> R.string.wall_t_stripes
    Template.ARCS -> R.string.wall_t_arcs
    Template.TILES -> R.string.wall_t_tiles
    Template.FACETS -> R.string.wall_t_facets
    Template.MESH -> R.string.wall_t_mesh
    Template.SUNSET -> R.string.wall_t_sunset
    Template.CONTOURS -> R.string.wall_t_contours
    Template.TERRAZZO -> R.string.wall_t_terrazzo
    Template.RIBBONS -> R.string.wall_t_ribbons
    Template.RAYS -> R.string.wall_t_rays
    Template.DOTS -> R.string.wall_t_dots
}

/** What each template's second slider changes. */
private fun Template.shapeLabel(): Int = when (this) {
    Template.BLOBS -> R.string.wall_shape_blobs
    Template.WAVES -> R.string.wall_shape_waves
    Template.HILLS -> R.string.wall_shape_hills
    Template.STRIPES -> R.string.wall_shape_stripes
    Template.ARCS -> R.string.wall_shape_arcs
    Template.TILES -> R.string.wall_shape_tiles
    Template.FACETS -> R.string.wall_shape_facets
    Template.MESH -> R.string.wall_shape_mesh
    Template.SUNSET -> R.string.wall_shape_sunset
    Template.CONTOURS -> R.string.wall_shape_contours
    Template.TERRAZZO -> R.string.wall_shape_terrazzo
    Template.RIBBONS -> R.string.wall_shape_ribbons
    Template.RAYS -> R.string.wall_shape_rays
    Template.DOTS -> R.string.wall_shape_dots
}

private fun Ground.label(): Int = when (this) {
    Ground.DARK -> R.string.wall_ground_dark
    Ground.LIGHT -> R.string.wall_ground_light
    Ground.COLOUR -> R.string.wall_ground_colour
}

/**
 * A wallpaper maker: fourteen templates drawn from the Lab's colours, each with a new layout a tap
 * away and two sliders of its own. It is made at the size of this device's screen, or at another
 * shape and size to share or save. Set as the home or lock screen's wallpaper (or both) without
 * leaving the app, it is always drawn to fill this phone's screen. The preview can wear this
 * phone's own home screen (its apps, in its dock and grid) or lock screen (its clock, date and
 * time), laid out at the screen's real size and scaled down, or open full screen to see it as
 * it will be.
 */
@Composable
fun WallpaperScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val lab = host.lab
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = lab.set.toList().ifEmpty { fallbackColours(lab.base) }
    var templateId by rememberSaveable { mutableStateOf(Template.BLOBS.id) }
    val template = Template.of(templateId)
    var seed by rememberSaveable { mutableLongStateOf(Random.nextLong(1, Long.MAX_VALUE)) }
    var detail by rememberSaveable { mutableFloatStateOf(template.detail.toFloat()) }
    var shape by rememberSaveable { mutableFloatStateOf(template.shape.toFloat()) }
    var groundId by rememberSaveable { mutableStateOf(Ground.DARK.id) }
    var order by rememberSaveable { mutableIntStateOf(0) }
    var grain by rememberSaveable { mutableStateOf(true) }
    var asking by remember { mutableStateOf(false) }
    var setting by remember { mutableStateOf(false) }
    var viewId by rememberSaveable { mutableStateOf(WallView.PLAIN.name) }
    val view = WallView.valueOf(viewId)
    var themedIcons by rememberSaveable { mutableStateOf(false) }
    var bigClock by rememberSaveable { mutableStateOf(true) }
    var fullScreen by remember { mutableStateOf(false) }
    // Read again when the window changes: a foldable opens onto a screen of another size.
    val room = LocalRoom.current
    val (sw, sh) = remember(room) { screenPixels(context) }
    val device = remember(room) { deviceSize(context) }
    var sizeChoice by rememberSaveable(stateSaver = SizeChoiceSaver) { mutableStateOf(SizeChoice(wide = device.wide)) }
    var sizing by remember { mutableStateOf(false) }
    var making by remember { mutableStateOf(false) }
    val size = sizeChoice.size(device)
    val screen = PixelSize(sw, sh)
    val fillsScreen = size.sameShape(screen)
    // As many app columns as a launcher puts across a screen this wide.
    val columns = if (sw / context.resources.displayMetrics.density >= 400) 5 else 4
    val aspect = size.aspect
    val spec = WallpaperSpec(template, seed, detail.toDouble(), shape.toDouble(), Ground.of(groundId), order)
    // Under a home or lock screen, the part of the picture a phone's screen shows.
    val shown = if (view == WallView.PLAIN) size else screen
    val small = shown.within(480, 1600)
    // Drawn small for the screen, off the main thread; a burst of slider steps draws once.
    val preview by produceState<ImageBitmap?>(null, spec, palette, grain, aspect, small) {
        delay(24)
        value = withContext(Dispatchers.Default) { drawScene(Wallpaper.scene(spec, palette, aspect), small.w, grain, small.h).asImageBitmap() }
    }
    // The templates' cards, in dp: upright, on their side or square, like the picture.
    val card = if (aspect > 1.2) PixelSize(56, 96) else if (aspect < 0.83) PixelSize(96, 56) else PixelSize(76, 76)
    // Each template in the colours and ground chosen, for its card.
    val thumbs by produceState<Map<Template, ImageBitmap>>(emptyMap(), palette, groundId, order, aspect, card) {
        value = withContext(Dispatchers.Default) {
            Template.entries.associateWith { t -> drawScene(Wallpaper.scene(WallpaperSpec(t, 7, ground = Ground.of(groundId), order = order), palette, aspect), card.w * 2, h = card.h * 2).asImageBitmap() }
        }
    }
    val title = stringResource(R.string.tool_wall)
    val done = stringResource(R.string.wall_set_done)
    val refused = stringResource(R.string.wall_set_failed)
    val saved = stringResource(R.string.file_saved)
    val failed = stringResource(R.string.save_failed)
    val saver = rememberSaver { ok -> host.say(if (ok) saved else failed) }
    val working = stringResource(R.string.working)
    suspend fun full(at: PixelSize) = withContext(Dispatchers.Default) { drawScene(Wallpaper.scene(spec, palette, aspect), at.w, grain, at.h) }
    // The picture as a file at the size chosen, which may be more than this device has memory for.
    fun make(use: (OutFile) -> Unit) {
        val name = "wallpaper-${template.id}-${size.w}x${size.h}.png"
        making = true
        scope.launch {
            val file = try {
                // The full-size picture can be tens of megabytes: let it go as soon as it is written.
                OutFile(name, "image/png", withContext(Dispatchers.Default) { full(size).let { b -> try { b.png() } finally { b.recycle() } } })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                null
            } finally {
                making = false
            }
            if (file != null) use(file) else host.say(failed)
        }
    }
    fun shuffle() { seed = Random.nextLong(1, Long.MAX_VALUE); haptics.click() }

    LabScaffold(title, onBack, guide = WALL_GUIDE, tour = WALL_TOUR, set = true) {
        val picture: @Composable (Modifier) -> Unit = { m ->
            val said = stringResource(R.string.wall_preview, stringResource(template.label()))
            Box(
                m.aspectRatio(shown.w.toFloat() / shown.h).clip(SquircleShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, SquircleShape(24.dp))
                    .clickable(onClickLabel = stringResource(R.string.wall_shuffle), role = Role.Button) { shuffle() }
                    .semantics { contentDescription = said }
                    .coachTarget("wall-preview"),
                contentAlignment = Alignment.Center,
            ) {
                val img = preview
                if (img == null) CircularProgressIndicator(Modifier.semantics { contentDescription = working })
                else Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (img != null && view != WallView.PLAIN) Box(Modifier.fillMaxSize().phoneScale(sw, sh)) {
                    if (view == WallView.HOME) HomeOverlay(img, palette, themedIcons, columns) else LockOverlay(img, palette, bigClock)
                }
            }
        }
        val controls: @Composable () -> Unit = {
            ToolNote(stringResource(R.string.wall_tap_note))
            LazyRow(
                Modifier.coachTarget("wall-templates").selectableGroup(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(Template.entries, key = { it.id }) { t ->
                    val on = t == template
                    // At least 64dp, wider where a large font needs it.
                    Column(
                        Modifier.widthIn(min = 64.dp).clip(SquircleShape(12.dp)).selectable(on, role = Role.RadioButton) {
                            if (!on) { templateId = t.id; detail = t.detail.toFloat(); shape = t.shape.toFloat(); haptics.tick() }
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(width = card.w.dp, height = card.h.dp).clip(SquircleShape(10.dp))
                                .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, SquircleShape(10.dp)),
                        ) {
                            thumbs[t]?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        }
                        Text(stringResource(t.label()), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            OptionRow(stringResource(R.string.wall_size), sizeWords(sizeChoice, size)) { sizing = true }
            Text(stringResource(R.string.wall_view), Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val views = WallView.entries
                views.forEachIndexed { i, v ->
                    SegmentedButton(
                        view == v, { viewId = v.name; haptics.tick() }, androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, views.size), icon = {},
                        label = { Text(stringResource(when (v) { WallView.PLAIN -> R.string.wall_view_plain; WallView.HOME -> R.string.wall_view_home; WallView.LOCK -> R.string.wall_view_lock }), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                    )
                }
            }
            when (view) {
                // One switch, label and all, here and for grain below.
                WallView.HOME -> Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(themedIcons, role = Role.Switch) { themedIcons = it; haptics.click() }.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.wall_themed), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.wall_themed_sum), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(themedIcons, null)
                }
                WallView.LOCK -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.wall_clock), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    FilterChip(bigClock, { bigClock = true; haptics.tick() }, label = { Text(stringResource(R.string.wall_clock_big)) })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(!bigClock, { bigClock = false; haptics.tick() }, label = { Text(stringResource(R.string.wall_clock_small)) })
                }
                WallView.PLAIN -> Unit
            }
            if (view != WallView.PLAIN) ToolNote(stringResource(if (fillsScreen) R.string.wall_lock_note else R.string.wall_size_cut))
            Column(Modifier.coachTarget("wall-controls")) {
                if (template.usesGround) {
                    Text(stringResource(R.string.wall_ground), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChipRow(Modifier.padding(vertical = 4.dp)) {
                        for (g in Ground.entries) FilterChip(groundId == g.id, { groundId = g.id; haptics.tick() }, label = { Text(stringResource(g.label())) })
                    }
                }
                LabelledSlider(stringResource(R.string.wall_detail), detail) { detail = it }
                LabelledSlider(stringResource(template.shapeLabel()), shape) { shape = it }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(grain, role = Role.Switch) { grain = it; haptics.click() }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.wall_grain), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.wall_grain_sum), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(grain, null)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).coachTarget("wall-actions"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { asking = true }, enabled = !setting, shape = Corners.pill) { Text(stringResource(if (setting) R.string.wall_setting else R.string.wall_set)) }
                FilledTonalButton(onClick = { shuffle() }, shape = Corners.pill) { Text(stringResource(R.string.wall_shuffle)) }
                OutlinedButton(onClick = { fullScreen = true; haptics.click() }, shape = Corners.pill) { Text(stringResource(R.string.wall_full)) }
                OutlinedButton(onClick = { order++; haptics.click() }, shape = Corners.pill) { Text(stringResource(R.string.wall_turn)) }
                OutlinedButton(onClick = { make { shareFile(context, it, title) } }, enabled = !making, shape = Corners.pill) { Text(stringResource(R.string.gradient_png)) }
                OutlinedButton(onClick = { make { saver(it) } }, enabled = !making, shape = Corners.pill) { Text(stringResource(R.string.save_file)) }
            }
            // A large picture takes a few seconds to write.
            Text(if (making) working else "", Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // The button's "Setting…" said aloud; empty the rest of the time.
            Text(if (setting) stringResource(R.string.wall_setting) else "", Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (LocalRoom.current.split) {
            SidePanes(main = { picture(Modifier.align(Alignment.Center).padding(16.dp)) }, sideFraction = 0.55f) {
                Spacer(Modifier.height(8.dp))
                controls()
                Spacer(Modifier.height(32.dp))
            }
        } else PinnedResult(
            // As tall as 380dp, or as wide as the screen: whichever the picture's shape meets first.
            result = { picture(Modifier.padding(16.dp).heightIn(max = 380.dp)) },
        ) { controls() }
    }
    if (sizing) OptionSheet(
        stringResource(R.string.wall_size), { sizing = false },
        preview = {
            preview?.let { Image(it, null, Modifier.fillMaxWidth().height(120.dp).padding(horizontal = 16.dp), contentScale = ContentScale.Fit) }
        },
        // The picture holds to the top of one column here, and is not kept above a fold.
        foldStage = false,
    ) { SizeOptions(sizeChoice, device) { sizeChoice = it } }
    if (fullScreen) {
        // The picture at the screen's full size, with the home or lock screen chosen over it. On
        // its own, one of another shape is shown whole.
        val whole = view == WallView.PLAIN && !fillsScreen
        val at = if (whole) size.within(sw, sh) else screen
        val big by produceState<ImageBitmap?>(null, spec, palette, grain, aspect, at) { value = full(at).asImageBitmap() }
        val closeLabel = stringResource(R.string.wall_full_close)
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { fullScreen = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).clickable(onClickLabel = closeLabel) { fullScreen = false }) {
                val img = big ?: preview
                if (img != null) {
                    Image(img, null, Modifier.fillMaxSize(), contentScale = if (whole) ContentScale.Fit else ContentScale.Crop)
                    if (view != WallView.PLAIN) Box(Modifier.fillMaxSize().phoneScale(sw, sh)) {
                        if (view == WallView.HOME) HomeOverlay(img, palette, themedIcons, columns) else LockOverlay(img, palette, bigClock)
                    }
                }
            }
        }
    }
    if (asking) WallpaperTargetDialog({ asking = false }, if (fillsScreen) null else stringResource(R.string.wall_size_cut)) { target ->
        setting = true
        scope.launch {
            val ok = runCatching {
                val bmp = full(screen)
                withContext(Dispatchers.IO) { applyWallpaper(context.applicationContext, bmp, target) }
            }.getOrDefault(false)
            setting = false
            // A toast, since a new wallpaper can bring new system colours and with them a new activity.
            Toast.makeText(context.applicationContext, if (ok) done else refused, Toast.LENGTH_SHORT).show()
            if (ok) haptics.confirm()
        }
    }
}

/** A slider from 0 to 1 with its name above it. */
@Composable
private fun LabelledSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(value, onChange, Modifier.semantics { contentDescription = label })
    }
}
