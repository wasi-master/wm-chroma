package com.wasimaster.wmchroma.ui.files

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.Source
import com.wasimaster.wmchroma.engine.parse.Parse
import com.wasimaster.wmchroma.formats.ShareCode
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import java.util.concurrent.Executors
import com.wasimaster.wmchroma.ui.kit.Corners

/** Reads QR codes from camera frames, from the luminance plane, with zxing. */
private class QrAnalyzer(private val onText: (String) -> Unit) : ImageAnalysis.Analyzer {
    // QRCodeReader, not MultiFormatReader: the latter names every format's reader, so R8 keeps
    // the 1D, PDF417, Aztec, Data Matrix and MaxiCode decoders a palette code never needs.
    private val reader = QRCodeReader()
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true)

    override fun analyze(image: ImageProxy) {
        image.use { img ->
            val y = img.planes.firstOrNull() ?: return
            val buf = y.buffer
            val data = ByteArray(buf.remaining()).also { buf.get(it) }
            val rows = data.size / y.rowStride
            val src = runCatching { PlanarYUVLuminanceSource(data, y.rowStride, rows.coerceAtMost(img.height), 0, 0, img.width, img.height.coerceAtMost(rows), false) }.getOrNull() ?: return
            val text = runCatching { reader.decode(BinaryBitmap(HybridBinarizer(src)), hints).text }.getOrNull()
            reader.reset()
            if (text != null) onText(text)
        }
    }
}

/**
 * Scans a WM Chroma QR code (a palette) or any QR code that holds a colour. A palette is
 * saved to the library and opened; a single colour goes to the editor.
 */
@Composable
fun ScanScreen(open: (String) -> Unit, onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var done by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val notOurs = stringResource(R.string.scan_not_ours)
    val main = remember { ContextCompat.getMainExecutor(context) }
    ToolScaffold(stringResource(R.string.scan_title), onBack) {
        if (!granted) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.scan_why), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { ask.launch(Manifest.permission.CAMERA) }, Modifier.padding(top = 16.dp), shape = Corners.pill) { Text(stringResource(R.string.camera_allow)) }
            }
            return@ToolScaffold
        }
        val controller = remember {
            LifecycleCameraController(context).apply {
                setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
                imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
            }
        }
        DisposableEffect(owner) {
            val exec = Executors.newSingleThreadExecutor()
            controller.setImageAnalysisAnalyzer(exec, QrAnalyzer { text ->
                main.execute {
                    if (done) return@execute
                    val pal = ShareCode.decode(text)
                    val single = if (pal == null) Parse.colour(text.trim()) else null
                    when {
                        pal != null -> {
                            done = true; haptics.confirm()
                            host.write {
                                val id = host.store.createPalette(pal.name, pal.colours)
                                main.execute { open("palette/$id") }
                            }
                        }
                        single != null -> {
                            done = true; haptics.confirm()
                            host.session.commit(single); host.remember(single, Source.SHARED)
                            open("pick")
                        }
                        else -> note = notOurs
                    }
                }
            })
            controller.bindToLifecycle(owner)
            onDispose { controller.clearImageAnalysisAnalyzer(); controller.unbind(); exec.shutdown() }
        }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(factory = { PreviewView(it).apply { this.controller = controller } }, modifier = Modifier.fillMaxSize())
            Canvas(Modifier.align(Alignment.Center).size(240.dp)) {
                drawRoundRect(Color.White, Offset.Zero, Size(size.width, size.height), CornerRadius(24.dp.toPx()), style = Stroke(3.dp.toPx()))
            }
            Text(
                note ?: stringResource(R.string.scan_hint),
                // Said when a code that is not ours takes the hint's place.
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(20.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = Color.White, style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}
