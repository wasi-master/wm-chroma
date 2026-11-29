package com.wasimaster.wmchroma.ui.lab

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.capture.ColourMeter
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.image.CameraMaths
import com.wasimaster.wmchroma.engine.image.Rolling
import com.wasimaster.wmchroma.settings.S
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.capture.MAX_PINS
import com.wasimaster.wmchroma.ui.capture.Reticle
import com.wasimaster.wmchroma.ui.capture.applyVision
import com.wasimaster.wmchroma.ui.capture.findPalette
import com.wasimaster.wmchroma.ui.capture.rememberProbe
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.spoken
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.LocalVision
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.Swatch
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.toCompose
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * The camera inside the colour chooser: a small viewfinder that reads the colour under its ring,
 * averaged over frames as the full camera does. Take shows the reading in the chooser's preview.
 * The full camera, with its locks and white balance, is a tap away. The camera runs only while
 * this is on screen, and asks for the permission the same way the full camera does.
 */
@Composable
internal fun InlineCamera(onTake: (Colour) -> Unit, onFull: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    if (granted) InlineMeter(onTake)
    else Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.camera_why), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { ask.launch(Manifest.permission.CAMERA) }, Modifier.padding(top = 12.dp), shape = Corners.pill) {
            Text(stringResource(if (asked) R.string.camera_ask_again else R.string.camera_allow))
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
        TextButton(onClick = onFull) { Text(stringResource(R.string.chooser_camera_full)) }
    }
}

@Composable
private fun InlineMeter(onTake: (Colour) -> Unit) {
    val host = LocalHost.current
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val window by rememberUpdatedState(host.prefs[S.sampleSize])
    val rolling = remember { Rolling(host.prefs[S.averaging]) }
    var reading by remember { mutableStateOf<DoubleArray?>(null) }
    var steady by remember { mutableDoubleStateOf(0.0) }
    val main = remember { ContextCompat.getMainExecutor(context) }
    val meter = remember {
        ColourMeter(
            window = { window },
            onReading = { lin -> main.execute { rolling.add(lin); reading = rolling.mean(); steady = rolling.steadiness() } },
            onFrozen = { },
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
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            exec.shutdown()
        }
    }
    val colour: Colour? = reading?.let { CameraMaths.colour(it) }
    // Preview and analysis share CameraX's default 4:3 framing, so the ring is where the reading is.
    Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().aspectRatio(4f / 3f).clip(SquircleShape(16.dp)).background(Color.Black)) {
        val vision = LocalVision.current
        // The sheet slides and its pages swipe, which the TextureView mode follows without tearing.
        key(vision) {
            AndroidView(
                factory = {
                    PreviewView(it).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        this.controller = controller
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        applyVision(this, vision)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Reticle(colour?.toCompose() ?: Color.White, steady.toFloat(), false, null, Modifier.align(Alignment.Center).size(96.dp))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (colour != null) {
            Swatch(colour, Modifier.size(40.dp), SquircleShape(12.dp), label = spoken(host.prefs, colour, nameOf(colour)))
            Text(Formats.Hex.write(colour), Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace))
        } else {
            Text(stringResource(R.string.chooser_camera_wait), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(enabled = colour != null, onClick = { colour?.let(onTake) }, shape = Corners.pill) { Text(stringResource(R.string.chooser_camera_take)) }
    }
}

/**
 * A photo inside the colour chooser. Tap it, or drag across it, to take the colour under the
 * finger, averaged over the sample window; its main colours sit in a row underneath.
 * [preview] follows a drag without a tick at every step; [choose] lands where the finger lifts.
 */
@Composable
internal fun InlinePhoto(bitmap: Bitmap, current: Colour, preview: (Colour) -> Unit, choose: (Colour) -> Unit, onAnother: () -> Unit, onClose: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val state = rememberProbe(bitmap)
    var finding by remember(bitmap) { mutableStateOf(true) }
    LaunchedEffect(bitmap) {
        findPalette(state, host.prefs[S.photoCount].coerceIn(1, MAX_PINS))
        finding = false
    }
    var at by remember(bitmap) { mutableStateOf<Offset?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf(IntSize.Zero) }
    val scale = if (view.width == 0) 1f else minOf(view.width.toFloat() / state.width, view.height.toFloat() / state.height)
    val dst = Size(state.width * scale, state.height * scale)
    val origin = Offset((view.width - dst.width) / 2, (view.height - dst.height) / 2)
    fun toView(p: Offset) = origin + p * scale
    fun toImage(v: Offset) = Offset(((v.x - origin.x) / scale).coerceIn(0f, state.width - 1f), ((v.y - origin.y) / scale).coerceIn(0f, state.height - 1f))
    fun inImage(v: Offset) = Rect(origin, dst).contains(v)
    val help = stringResource(R.string.chooser_photo_help)
    val takeCentre = stringResource(R.string.chooser_photo_centre)
    val working = stringResource(R.string.working)
    val marker = at?.let { state.colourAt(it) }
    val fill = marker?.toCompose() ?: Color.Transparent
    Text(help, Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Box(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(260.dp).clip(SquircleShape(16.dp)).background(LocalChromaColors.current.surround)
            .onSizeChanged { view = it }
            .pointerInput(state, scale, origin) {
                detectTapGestures { v -> if (inImage(v)) { val p = toImage(v); at = p; choose(state.colourAt(p)) } }
            }
            // A drag over the picture is the finger looking for a colour, never the page swiping.
            .pointerInput(state, scale, origin) {
                detectDragGestures(
                    onDragStart = { v -> dragging = inImage(v); if (dragging) { val p = toImage(v); at = p; haptics.lift(); preview(state.colourAt(p)) } },
                    onDragEnd = { if (dragging) at?.let { choose(state.colourAt(it)) }; dragging = false },
                    onDragCancel = { dragging = false },
                    onDrag = { change, amount ->
                        val p = at?.takeIf { dragging } ?: return@detectDragGestures
                        change.consume()
                        val next = toImage(toView(p) + amount)
                        at = next
                        preview(state.colourAt(next))
                    },
                )
            }
            .semantics {
                contentDescription = help
                customActions = listOf(CustomAccessibilityAction(takeCentre) {
                    val p = Offset(state.width / 2f, state.height / 2f)
                    at = p; choose(state.colourAt(p)); true
                })
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawImage(state.image, IntOffset.Zero, IntSize(state.width, state.height), IntOffset(origin.x.roundToInt(), origin.y.roundToInt()), IntSize(dst.width.roundToInt(), dst.height.roundToInt()), filterQuality = FilterQuality.Medium)
            val p = at ?: return@Canvas
            val c = toView(p)
            val r = 14.dp.toPx()
            drawCircle(Color.Black.copy(alpha = 0.45f), r + 2.dp.toPx(), c, style = Stroke(4.dp.toPx()))
            drawCircle(fill, r, c)
            drawCircle(Color.White, r, c, style = Stroke(2.dp.toPx()))
        }
        if (finding) CircularProgressIndicator(Modifier.align(Alignment.Center).size(32.dp).semantics { contentDescription = working })
    }
    if (state.pins.isNotEmpty()) ChoiceRow(stringResource(R.string.chooser_photo_found), state.colours, current, choose)
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
        TextButton(onClick = onAnother) { Text(stringResource(R.string.chooser_photo_another)) }
    }
}
