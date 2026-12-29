package com.wasimaster.wmchroma.ui.capture

import com.wasimaster.wmchroma.ui.kit.flightName
import com.wasimaster.wmchroma.ui.kit.rememberFlightSpot
import com.wasimaster.wmchroma.ui.kit.flightPress
import com.wasimaster.wmchroma.ui.kit.flightLabel
import com.wasimaster.wmchroma.ui.kit.flightSwatch
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.RectF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.wasimaster.wmchroma.engine.measure.Difference
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.capture.CameraLocks
import com.wasimaster.wmchroma.capture.ColourMeter
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.image.CameraMaths
import com.wasimaster.wmchroma.engine.image.Cells
import com.wasimaster.wmchroma.engine.image.Rolling
import com.wasimaster.wmchroma.prefs.Control
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FlashlightOff
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FlashlightOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.GridOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Remove
import java.util.concurrent.Executors
import com.wasimaster.wmchroma.ui.kit.Corners

/**
 * The camera as a colour meter. The colour under the reticle is averaged over frames in linear
 * light; a ring fills as the readings settle, and a square at its centre marks, to scale, the
 * pixels read. The sample panel shows those pixels, the frames being averaged and the reading
 * they make, with the window and frame count to hand. Exposure and white balance can be held,
 * and a white card can balance the readings. Freeze keeps the frame for pins.
 */
@Composable
fun CameraScreen(onBack: () -> Unit, openPick: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    var frozen by remember { mutableStateOf<Bitmap?>(null) }
    ToolScaffold(stringResource(if (frozen != null) R.string.camera_frozen else R.string.capture_camera), onBack = { if (frozen != null) frozen = null else onBack() }) {
        when {
            frozen != null -> ProbeBody(frozen!!, Source.CAMERA, autoFind = false, onDelivered = onBack)
            granted -> Meter(onFrozen = { frozen = it }, openPick = openPick, onDelivered = onBack)
            else -> Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.camera_why), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { ask.launch(Manifest.permission.CAMERA) }, shape = Corners.pill) { Text(stringResource(if (asked) R.string.camera_ask_again else R.string.camera_allow)) }
            }
        }
    }
}

/** A copy of [frame] balanced to the white card, as the live reading is. */
private fun whiteBalanced(frame: Bitmap, gains: DoubleArray): Bitmap {
    val px = IntArray(frame.width * frame.height)
    frame.getPixels(px, 0, frame.width, 0, 0, frame.width, frame.height)
    CameraMaths.balance(px, gains)
    return Bitmap.createBitmap(px, frame.width, frame.height, Bitmap.Config.ARGB_8888)
}

@Composable
private fun Meter(onFrozen: (Bitmap) -> Unit, openPick: () -> Unit, onDelivered: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val motion = LocalMotion.current
    // Both can change while the camera runs (from the sample panel), so the meter reads them live.
    val window by rememberUpdatedState(host.prefs[S.sampleSize])
    val frames = host.prefs[S.averaging]
    val rolling = remember(frames) { Rolling(frames) }
    val current by rememberUpdatedState(rolling)
    var reading by remember { mutableStateOf<DoubleArray?>(null) }
    var held by remember { mutableStateOf<List<DoubleArray>>(emptyList()) }
    var sample by remember { mutableStateOf<ColourMeter.Sample?>(null) }
    var view by remember { mutableStateOf(IntSize.Zero) }
    val showSample = host.prefs[S.cameraSample]
    var steady by remember { mutableDoubleStateOf(0.0) }
    var gains by remember { mutableStateOf<DoubleArray?>(null) }
    var locked by remember { mutableStateOf(false) }
    var torch by remember { mutableStateOf(host.prefs[S.torch]) }
    // Whether the scene is light behind the controls over the viewfinder, start and end, so
    // their ink can stay readable on it.
    var lightStart by remember { mutableStateOf(false) }
    var lightEnd by remember { mutableStateOf(false) }
    var startRow by remember { mutableStateOf(Rect.Zero) }
    var endRow by remember { mutableStateOf(Rect.Zero) }
    val main = remember { ContextCompat.getMainExecutor(context) }
    val meter = remember {
        ColourMeter(
            window = { window },
            onReading = { lin -> main.execute { current.add(lin); reading = current.mean(); steady = current.steadiness(); held = current.readings() } },
            // The pins read the picture itself, so the white card's balance goes into it.
            onFrozen = { b -> val picture = gains?.let { whiteBalanced(b, it) } ?: b; main.execute { onFrozen(picture) } },
            onSample = { s -> main.execute { sample = s } },
            onBackdrop = { ys -> main.execute { lightStart = stillLight(lightStart, ys.getOrElse(0) { -1.0 }); lightEnd = stillLight(lightEnd, ys.getOrElse(1) { -1.0 }) } },
        )
    }
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
            imageAnalysisOutputImageFormat = ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888
            imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
        }
    }
    DisposableEffect(owner) {
        val exec = Executors.newSingleThreadExecutor()
        controller.setImageAnalysisAnalyzer(exec, meter)
        controller.bindToLifecycle(owner)
        controller.enableTorch(torch)
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            exec.shutdown()
        }
    }
    val colour: Colour? = reading?.let { CameraMaths.colour(it, gains) }
    val notWhite = stringResource(R.string.camera_not_white)
    val balanced = stringResource(R.string.camera_balanced)
    val cantLock = stringResource(R.string.camera_cant_lock)
    val viewfinder: @Composable (Modifier) -> Unit = { sizing ->
        Box(sizing.background(Color.Black).onSizeChanged { view = it }) {
            // The colour-vision preview reaches the viewfinder too. It needs the TextureView mode,
            // which a render effect can draw over; the faster SurfaceView mode is kept otherwise.
            val vision = com.wasimaster.wmchroma.ui.kit.LocalVision.current
            androidx.compose.runtime.key(vision) {
                AndroidView(
                    factory = {
                        PreviewView(it).apply {
                            if (vision != com.wasimaster.wmchroma.engine.vision.Kind.NONE) implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            this.controller = controller
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            applyVision(this, vision)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // The preview fills the box and crops (FILL_CENTER), so a frame pixel is drawn at the
            // larger of the two scales. Preview and analysis share CameraX's default 4:3 framing.
            val spot = sample?.takeIf { view.width > 0 && it.frameWidth > 0 && it.frameHeight > 0 }?.let {
                it.cells.pixels * maxOf(view.width.toFloat() / it.frameWidth, view.height.toFloat() / it.frameHeight)
            }
            Reticle(colour?.toCompose() ?: Color.White, steady.toFloat(), locked, spot, Modifier.align(Alignment.Center).size(120.dp))
            AnimatedVisibility(showSample, Modifier.align(Alignment.BottomCenter).padding(12.dp), enter = fadeIn(motion.fadeIn()), exit = fadeOut(motion.fadeOut())) {
                SamplePanel(sample?.cells, held.map { CameraMaths.colour(it, gains) }, frames, colour)
            }
            // Tell the meter where the controls sit in the frame, to read the scene behind them.
            val fw = sample?.frameWidth ?: 0; val fh = sample?.frameHeight ?: 0
            val behind = remember(startRow, endRow, view, fw, fh) {
                if (fw == 0 || fh == 0 || view.width == 0 || view.height == 0) emptyList() else listOf(inFrame(startRow, view, fw, fh), inFrame(endRow, view, fw, fh))
            }
            SideEffect { meter.backdrops = behind }
            // Light ink on a dark scene and dark on a light one, over a faint veil for busy ones.
            val startInk by animateColorAsState(if (lightStart) INK_DARK else Color.White, motion.glide(), label = "startInk")
            val startVeil by animateColorAsState(if (lightStart) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.3f), motion.glide(), label = "startVeil")
            val endInk by animateColorAsState(if (lightEnd) INK_DARK else Color.White, motion.glide(), label = "endInk")
            Row(Modifier.align(Alignment.TopStart).padding(12.dp).onGloballyPositioned { startRow = it.boundsInParent() }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(locked, {
                    val want = !locked
                    if (CameraLocks.set(controller.cameraControl, want)) { locked = want; haptics.click(); rolling.clear() } else { haptics.reject(); host.say(cantLock) }
                }, label = { Text(stringResource(if (locked) R.string.camera_locked else R.string.camera_lock)) }, leadingIcon = { Icon(if (locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, null, Modifier.size(18.dp)) },
                    colors = FilterChipDefaults.filterChipColors(containerColor = startVeil, labelColor = startInk, iconColor = startInk),
                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = locked, borderColor = startInk.copy(alpha = 0.6f)),
                )
                AnimatedVisibility(gains != null, enter = fadeIn(motion.fadeIn()), exit = fadeOut(motion.fadeOut())) {
                    FilterChip(true, { gains = null; haptics.click() }, label = { Text(stringResource(R.string.camera_balanced_chip)) }, trailingIcon = { Icon(Icons.Outlined.Close, stringResource(R.string.camera_unbalance), Modifier.size(18.dp)) })
                }
            }
            Row(Modifier.align(Alignment.TopEnd).padding(8.dp).onGloballyPositioned { endRow = it.boundsInParent() }) {
                androidx.compose.material3.IconToggleButton(
                    showSample, { host.prefs[S.cameraSample] = it; haptics.click() },
                    colors = androidx.compose.material3.IconButtonDefaults.iconToggleButtonColors(
                        contentColor = endInk, checkedContentColor = endInk, checkedContainerColor = endInk.copy(alpha = 0.25f),
                    ),
                ) {
                    Icon(Icons.Outlined.GridOn, stringResource(R.string.camera_sample_toggle), tint = endInk)
                }
                IconButton(onClick = { torch = !torch; controller.enableTorch(torch); haptics.click() }) {
                    Icon(if (torch) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff, stringResource(R.string.camera_torch), tint = endInk)
                }
            }
        }
    }
    val actions: @Composable androidx.compose.foundation.layout.RowScope.(Boolean) -> Unit = { side ->
        FilledTonalButton(onClick = {
            val g = reading?.let { CameraMaths.whiteGains(it) }
            if (g == null || steady < 0.5) { haptics.reject(); host.say(notWhite) } else {
                if (host.prefs[S.lockOnWhite] && !locked && CameraLocks.set(controller.cameraControl, true)) locked = true
                gains = g; rolling.clear(); haptics.confirm(); host.say(balanced)
            }
        }, shape = Corners.pill) { Text(stringResource(R.string.camera_white)) }
        FilledTonalButton(onClick = { haptics.click(); meter.freeze() }, shape = Corners.pill) { Text(stringResource(R.string.camera_freeze)) }
        if (!side) Spacer(Modifier.weight(1f))
        val collect = host.collecting
        Button(enabled = colour != null, onClick = {
            val c = colour ?: return@Button
            haptics.confirm()
            host.remember(c, Source.CAMERA)
            // Asked for by a Lab tool: the colour goes back there, not to Pick and the tray.
            if (host.deliver(c)) { onDelivered(); return@Button }
            host.addToTray(c)
            host.session.commit(c)
            openPick()
        }, shape = Corners.pill) { Text(if (collect != null) stringResource(R.string.collect_use_for, collect.label) else stringResource(R.string.camera_use)) }
    }
    // Turned on its side the viewfinder takes the height, the reading and buttons a column beside it.
    if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) Row(Modifier.fillMaxSize()) {
        viewfinder(Modifier.weight(1f).fillMaxHeight())
        Column(Modifier.width(320.dp).fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState()).navigationBarsPadding().padding(vertical = 8.dp)) {
            Reading(colour, steady)
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { actions(true) }
        }
    } else Column(Modifier.fillMaxSize()) {
        viewfinder(Modifier.weight(1f).fillMaxWidth())
        Reading(colour, steady)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions(false) }
    }
}

/** Ink over a light scene. */
private val INK_DARK = Color(0xFF111316)

/**
 * Whether a scene behind a control, of relative luminance [y], counts as light, given whether
 * it did. The two thresholds sit either side of where white and [INK_DARK] read equally well
 * (about 0.19), so the ink doesn't flicker over a scene near it. A negative [y] is no reading.
 */
private fun stillLight(was: Boolean, y: Double): Boolean = when {
    y < 0 -> was
    was -> y > 0.13
    else -> y > 0.24
}

/**
 * Where [r], in a preview of [view] that fills it and crops (FILL_CENTER), falls in the upright
 * [fw]×[fh] frame, as fractions of the frame.
 */
private fun inFrame(r: Rect, view: IntSize, fw: Int, fh: Int): RectF {
    val s = maxOf(view.width.toFloat() / fw, view.height.toFloat() / fh)
    val w = fw * s; val h = fh * s
    val dx = (view.width - w) / 2; val dy = (view.height - h) / 2
    return RectF((r.left - dx) / w, (r.top - dy) / h, (r.right - dx) / w, (r.bottom - dy) / h)
}

/**
 * A ring around the sampled spot, filled with the reading, that closes as readings settle. At
 * its centre, [spot] (pixels a side on screen, when known) draws the window read, to scale.
 */
@Composable
internal fun Reticle(fill: Color, steady: Float, locked: Boolean, spot: Float?, modifier: Modifier) {
    val motion = LocalMotion.current
    val shown by animateColorAsState(fill, motion.snap(), label = "reticle")
    val gap by animateFloatAsState(if (locked) 0.18f else 0.3f, motion.snap(), label = "lock")
    Canvas(modifier) {
        val r = size.minDimension / 2
        drawCircle(Color.Black.copy(alpha = 0.35f), r * gap + 3.dp.toPx(), style = Stroke(6.dp.toPx()))
        drawCircle(Color.White, r * gap, style = Stroke(2.dp.toPx()))
        if (spot != null) {
            // Never smaller than a few dp, so a one-pixel window still shows where it is.
            val side = spot.coerceIn(3.dp.toPx(), r * 1.5f)
            val tl = Offset(center.x - side / 2, center.y - side / 2)
            drawRect(Color.Black.copy(alpha = 0.5f), tl, Size(side, side), style = Stroke(3.dp.toPx()))
            drawRect(Color.White, tl, Size(side, side), style = Stroke(1.dp.toPx()))
        }
        drawCircle(shown, r * 0.8f, style = Stroke(14.dp.toPx()))
        drawArc(Color.White.copy(alpha = 0.35f), -90f, 360f, false, Offset(size.width / 2 - r * 0.96f, size.height / 2 - r * 0.96f), Size(r * 1.92f, r * 1.92f), style = Stroke(3.dp.toPx()))
        drawArc(Color.White, -90f, 360f * steady.coerceIn(0f, 1f), false, Offset(size.width / 2 - r * 0.96f, size.height / 2 - r * 0.96f), Size(r * 1.92f, r * 1.92f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Reading(c: Colour?, steady: Double) {
    val host = LocalHost.current
    val fill = c?.toCompose() ?: MaterialTheme.colorScheme.surfaceVariant
    val ink = contentOn(fill)
    val hex = c?.let { Formats.Hex.write(it) } ?: "—"
    val name = c?.let { nameOf(it) }
    // Spoken only once a reading holds still and has moved noticeably from the last one spoken:
    // read frame by frame, TalkBack would never stop talking.
    val isSteady = steady > 0.85
    var said by remember { mutableStateOf<Colour?>(null) }
    LaunchedEffect(c, isSteady) {
        if (c != null && isSteady && said.let { it == null || Difference.de2000(it, c) > 2.0 }) said = c
    }
    val description = said?.let { spoken(host.prefs, it, nameOf(it)) } ?: stringResource(R.string.camera_settling)
    val openLabel = stringResource(R.string.open_details)
    val spot = rememberFlightSpot()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).flightSwatch(spot, 18.dp).then(if (c != null) Modifier.flightPress(spot, c) else Modifier).clip(SquircleShape(18.dp)).background(fill)
            .clickable(enabled = c != null, role = Role.Button, onClickLabel = openLabel) { c?.let { host.openDetail(it) } }.padding(16.dp)
            .clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(hex, Modifier.flightLabel(spot, hex, ink), style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = ink)
            if (name != null) Text(name, Modifier.flightName(spot, name, ink.copy(alpha = 0.85f)), style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f))
        }
        Text(stringResource(if (steady > 0.85) R.string.camera_steady else R.string.camera_settling), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.8f))
        Spacer(Modifier.width(4.dp))
    }
}

/**
 * How a reading is made, left to right: the pixels in the window (each cell the mean of the
 * pixels it covers), the last frames' readings, oldest first, with room for the ones still to
 * come, and the reading they average to. The window and the frame count can be changed here;
 * the window is the same sample size every picker uses.
 */
@Composable
private fun SamplePanel(cells: Cells?, held: List<Colour>, frames: Int, reading: Colour?) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val px = cells?.pixels ?: host.prefs[S.sampleSize]
    val framesText = pluralStringResource(R.plurals.camera_sample_frames, frames, frames)
    val windowText = stringResource(R.string.camera_sample_px, px)
    val sampleSaid = stringResource(R.string.camera_sample_said, windowText, framesText)
    val ink = Color.White
    Column(
        Modifier.widthIn(max = 420.dp).clip(SquircleShape(18.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            // One description for the row: its labels and the arrow and equals signs between them would be read piece by piece.
            Modifier.clearAndSetSemantics { contentDescription = sampleSaid },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Labelled(windowText) {
                Canvas(Modifier.size(56.dp).clip(SquircleShape(8.dp))) {
                    val c = cells ?: return@Canvas drawRect(Color.White.copy(alpha = 0.12f))
                    val step = size.width / c.side
                    for (y in 0 until c.side) for (x in 0 until c.side) {
                        drawRect(Color(c.argb[y * c.side + x]), Offset(x * step, y * step), Size(step + 0.5f, step + 0.5f))
                    }
                }
            }
            Text("→", color = ink.copy(alpha = 0.7f))
            Labelled(framesText, Modifier.weight(1f)) {
                Canvas(Modifier.fillMaxWidth().height(56.dp)) {
                    val n = frames.coerceAtLeast(1)
                    val gap = if (n > 1) 2.dp.toPx() else 0f
                    val w = (size.width - gap * (n - 1)) / n
                    val corner = androidx.compose.ui.geometry.CornerRadius(minOf(w / 2, 4.dp.toPx()))
                    for (i in 0 until n) {
                        val at = Offset(i * (w + gap), 0f)
                        val f = held.getOrNull(i)
                        if (f != null) drawRoundRect(f.toCompose(), at, Size(w, size.height), corner)
                        else drawRoundRect(Color.White.copy(alpha = 0.3f), at, Size(w, size.height), corner, style = Stroke(1.dp.toPx()))
                    }
                }
            }
            Text("=", color = ink.copy(alpha = 0.7f))
            Labelled(stringResource(R.string.camera_sample_reading)) {
                Box(Modifier.size(56.dp).clip(SquircleShape(8.dp)).background(reading?.toCompose() ?: Color.White.copy(alpha = 0.12f)))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val sizes = (S.sampleSize.control as Control.Stepper).values
            val counts = (S.averaging.control as Control.Stepper).values
            fun step(list: List<Int>, now: Int, up: Boolean) = if (up) list.firstOrNull { it > now } else list.lastOrNull { it < now }
            val size = host.prefs[S.sampleSize]
            Nudge(stringResource(R.string.camera_sample_window), step(sizes, size, false), step(sizes, size, true)) { host.prefs[S.sampleSize] = it; haptics.tick() }
            Spacer(Modifier.weight(1f))
            Nudge(stringResource(R.string.camera_sample_average), step(counts, frames, false), step(counts, frames, true)) { host.prefs[S.averaging] = it; haptics.tick() }
        }
    }
}

@Composable
private fun Labelled(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        content()
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = Color.White.copy(alpha = 0.85f), maxLines = 1)
    }
}

/** A label between a smaller and a larger step; a side with nowhere to go is greyed. */
@Composable
private fun Nudge(label: String, less: Int?, more: Int?, set: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { less?.let(set) }, enabled = less != null, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Outlined.Remove, stringResource(R.string.camera_sample_less, label), tint = Color.White.copy(alpha = if (less != null) 1f else 0.35f), modifier = Modifier.size(18.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        IconButton(onClick = { more?.let(set) }, enabled = more != null, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Outlined.Add, stringResource(R.string.camera_sample_more, label), tint = Color.White.copy(alpha = if (more != null) 1f else 0.35f), modifier = Modifier.size(18.dp))
        }
    }
}
