package com.wasimaster.wmchroma.ui.capture

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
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
import com.wasimaster.wmchroma.engine.image.Rolling
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FlashlightOff
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FlashlightOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Lock
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LockOpen
import java.util.concurrent.Executors

/**
 * The camera as a colour meter. The colour under the reticle is averaged over frames in linear
 * light; a ring fills as the readings settle. Exposure and white balance can be held, and a
 * white card can balance the readings. Freeze keeps the frame for pins.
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
                Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text(stringResource(if (asked) R.string.camera_ask_again else R.string.camera_allow)) }
            }
        }
    }
}

@Composable
private fun Meter(onFrozen: (Bitmap) -> Unit, openPick: () -> Unit, onDelivered: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val motion = LocalMotion.current
    val window = host.prefs[S.sampleSize]
    val rolling = remember { Rolling(host.prefs[S.averaging]) }
    var reading by remember { mutableStateOf<DoubleArray?>(null) }
    var steady by remember { mutableDoubleStateOf(0.0) }
    var gains by remember { mutableStateOf<DoubleArray?>(null) }
    var locked by remember { mutableStateOf(false) }
    var torch by remember { mutableStateOf(host.prefs[S.torch]) }
    val main = remember { ContextCompat.getMainExecutor(context) }
    val meter = remember {
        ColourMeter(
            window = { window },
            onReading = { lin -> main.execute { rolling.add(lin); reading = rolling.mean(); steady = rolling.steadiness() } },
            onFrozen = { b -> main.execute { onFrozen(b) } },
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
        Box(sizing.background(Color.Black)) {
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
            Reticle(colour?.toCompose() ?: Color.White, steady.toFloat(), locked, Modifier.align(Alignment.Center).size(120.dp))
            Row(Modifier.align(Alignment.TopStart).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(locked, {
                    val want = !locked
                    if (CameraLocks.set(controller.cameraControl, want)) { locked = want; haptics.click(); rolling.clear() } else { haptics.reject(); host.say(cantLock) }
                }, label = { Text(stringResource(if (locked) R.string.camera_locked else R.string.camera_lock)) }, leadingIcon = { Icon(if (locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, null, Modifier.size(18.dp)) })
                AnimatedVisibility(gains != null, enter = fadeIn(motion.fadeIn()), exit = fadeOut(motion.fadeOut())) {
                    FilterChip(true, { gains = null; haptics.click() }, label = { Text(stringResource(R.string.camera_balanced_chip)) }, trailingIcon = { Icon(Icons.Outlined.Close, stringResource(R.string.camera_unbalance), Modifier.size(18.dp)) })
                }
            }
            IconButton(onClick = { torch = !torch; controller.enableTorch(torch); haptics.click() }, Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(if (torch) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff, stringResource(R.string.camera_torch), tint = Color.White)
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
        }) { Text(stringResource(R.string.camera_white)) }
        FilledTonalButton(onClick = { haptics.click(); meter.freeze() }) { Text(stringResource(R.string.camera_freeze)) }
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
        }) { Text(if (collect != null) stringResource(R.string.collect_use_for, collect.label) else stringResource(R.string.camera_use)) }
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

/** A ring around the sampled spot, filled with the reading, that closes as readings settle. */
@Composable
private fun Reticle(fill: Color, steady: Float, locked: Boolean, modifier: Modifier) {
    val motion = LocalMotion.current
    val shown by animateColorAsState(fill, motion.snap(), label = "reticle")
    val gap by animateFloatAsState(if (locked) 0.18f else 0.3f, motion.snap(), label = "lock")
    Canvas(modifier) {
        val r = size.minDimension / 2
        drawCircle(Color.Black.copy(alpha = 0.35f), r * gap + 3.dp.toPx(), style = Stroke(6.dp.toPx()))
        drawCircle(Color.White, r * gap, style = Stroke(2.dp.toPx()))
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
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(SquircleShape(18.dp)).background(fill)
            .clickable(enabled = c != null) { c?.let { host.openDetail(it) } }.padding(16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = listOfNotNull(hex, name).joinToString(", ") },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(hex, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = ink)
            if (name != null) Text(name, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f))
        }
        Text(stringResource(if (steady > 0.85) R.string.camera_steady else R.string.camera_settling), style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.8f))
        Spacer(Modifier.width(4.dp))
    }
}
