package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.ui.common.coachTarget
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.ui.common.ChipRow
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Colorize
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.mix.Mesh
import com.wasimaster.wmchroma.engine.mix.Tessellation
import com.wasimaster.wmchroma.engine.mix.tessellate
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.files.OutFile
import com.wasimaster.wmchroma.ui.files.shareFile
import com.wasimaster.wmchroma.ui.kit.LocalChromaColors
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.hypot

private const val SESSION_KEY = "mesh"

/** Draws [t] into an Android canvas [w] by [h] pixels; the colours blend along each small triangle. */
private fun AndroidCanvas.drawMesh(t: Tessellation, w: Float, h: Float) {
    val verts = FloatArray(t.xs.size * 2) { if (it % 2 == 0) t.xs[it / 2] * w else t.ys[it / 2] * h }
    drawVertices(AndroidCanvas.VertexMode.TRIANGLES, verts.size, verts, 0, null, 0, t.argb, 0, t.indices, 0, t.indices.size, AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG))
}

/** The mesh as a square PNG, [size] pixels a side, drawn more finely than on screen. */
fun meshPng(m: Mesh, size: Int = 1080): ByteArray {
    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(b)
    // Points dragged inward leave the edges uncovered; the nearest corner colour fills behind.
    c.drawColor(m.colours[0].toArgb())
    c.drawMesh(m.tessellate(32), size.toFloat(), size.toFloat())
    return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}

/**
 * A mesh gradient: a grid of points, each with its own colour, that can be dragged to bend the
 * colour between them. Tap a point to choose it, then a colour below to give it that colour.
 */
@Composable
fun MeshScreen(onBack: () -> Unit, fresh: Boolean = false) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = host.lab.set.toList().ifEmpty { fallbackColours(host.lab.base) }
    var mesh by remember { mutableStateOf<Mesh?>(null) }
    var selected by remember { mutableIntStateOf(4) }
    var choosing by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        val saved = withContext(Dispatchers.IO) { host.store.sessionGet(SESSION_KEY) }?.let { Mesh.parse(it) }
        // Sent from another tool: start from the colours sent, not the mesh kept from last time.
        mesh = if (fresh) Mesh.grid(3, 3, palette) else saved ?: Mesh.grid(3, 3, palette)
    }
    val m = mesh
    if (m == null) { LabScaffold(stringResource(R.string.tool_mesh), onBack) {}; return }
    fun keep(next: Mesh) { mesh = next; val text = next.text(); host.write { host.store.sessionPut(SESSION_KEY, text) } }
    val tess = remember(m) { m.tessellate(12) }
    val latest by rememberUpdatedState(m)
    val name = stringResource(R.string.tool_mesh)
    val touch = with(LocalDensity.current) { 28.dp.toPx() }
    val inset = with(LocalDensity.current) { 18.dp.toPx() }

    LabScaffold(name, onBack, guide = MESH_GUIDE, tour = MESH_TOUR, set = true) {
        val grid: @Composable () -> Unit = {
            Row(Modifier.padding(horizontal = 16.dp).coachTarget("mesh-grid"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (n in 3..4) FilterChip(m.cols == n, {
                    if (m.cols != n) { keep(Mesh.grid(n, n, palette)); selected = 0; haptics.click() }
                }, label = { Text("$n × $n") })
            }
        }
        val canvas: @Composable (Modifier) -> Unit = { sizing ->
            val ring = LocalChromaColors.current.surround
            Canvas(
                sizing.coachTarget("mesh-canvas").clip(SquircleShape(24.dp)).background(ring)
                    .semantics { contentDescription = name }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            // A hold on a point picks any colour for it.
                            onLongPress = { p -> nearestPoint(latest, p, size.width.toFloat(), size.height.toFloat(), inset, touch)?.let { selected = it; choosing = it; haptics.lift() } },
                        ) { p -> nearestPoint(latest, p, size.width.toFloat(), size.height.toFloat(), inset, touch)?.let { selected = it; haptics.tick() } }
                    }
                    .pointerInput(Unit) {
                        var dragging: Int? = null
                        detectDragGestures(
                            onDragStart = { p ->
                                dragging = nearestPoint(latest, p, size.width.toFloat(), size.height.toFloat(), inset, touch)
                                dragging?.let { selected = it; haptics.lift() }
                            },
                            onDrag = { change, delta ->
                                val i = dragging ?: return@detectDragGestures
                                change.consume()
                                val mm = latest
                                mesh = mm.moved(i, mm.xs[i] + delta.x / (size.width - 2 * inset), mm.ys[i] + delta.y / (size.height - 2 * inset))
                            },
                            onDragEnd = { dragging?.let { keep(latest); haptics.click() }; dragging = null },
                            onDragCancel = { dragging = null },
                        )
                    },
            ) {
                // The mesh sits inside a margin, so points on its edges can be seen and grabbed whole.
                val w = size.width - 2 * inset; val h = size.height - 2 * inset
                drawIntoCanvas { c ->
                    val nc = c.nativeCanvas
                    nc.save(); nc.translate(inset, inset)
                    nc.clipRect(0f, 0f, w, h)
                    nc.drawColor(m.colours[0].toArgb())
                    nc.drawMesh(tess, w, h)
                    nc.restore()
                }
                for (i in 0 until m.size) {
                    val at = Offset(inset + m.xs[i].toFloat() * w, inset + m.ys[i].toFloat() * h)
                    val r = if (i == selected) 14.dp.toPx() else 10.dp.toPx()
                    drawCircle(Color.Black.copy(alpha = 0.35f), r + 3.dp.toPx(), at)
                    drawCircle(Color.White, r, at, style = Stroke(if (i == selected) 4.dp.toPx() else 2.dp.toPx()))
                }
            }
        }
        val rest: @Composable () -> Unit = {
            ToolNote(stringResource(R.string.mesh_help))
            ChipRow(Modifier.padding(vertical = 8.dp).coachTarget("mesh-colours")) {
                Box(
                    Modifier.size(44.dp).clip(SquircleShape(12.dp)).border(1.5.dp, MaterialTheme.colorScheme.outline, SquircleShape(12.dp))
                        .clickable(onClickLabel = stringResource(R.string.mesh_any_colour)) { choosing = selected; haptics.click() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Colorize, stringResource(R.string.mesh_any_colour), Modifier.size(20.dp)) }
                for (c in (listOf(host.lab.base) + palette).distinctBy { Formats.Hex.write(it) }) {
                    Swatch44(c, isCurrent = c == m.colours.getOrNull(selected)) { keep(m.recoloured(selected, c)); haptics.click() }
                }
            }
            Row(Modifier.fillMaxWidth().coachTarget("mesh-actions").horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    scope.launch {
                        val png = withContext(Dispatchers.Default) { meshPng(m) }
                        shareFile(context, OutFile("mesh-gradient.png", "image/png", png), name)
                    }
                }) { Text(stringResource(R.string.gradient_png)) }
                OutlinedButton(onClick = { keep(m.shuffled()); haptics.click() }) { Text(stringResource(R.string.mesh_shuffle)) }
                OutlinedButton(onClick = { keep(Mesh.grid(m.cols, m.rows, m.colours)); haptics.click() }) { Text(stringResource(R.string.mesh_straighten)) }
                OutlinedButton(onClick = { keep(Mesh.grid(m.cols, m.rows, palette)); haptics.click() }) { Text(stringResource(R.string.mesh_from_lab)) }
            }
        }
        // With room beside it, the mesh fills the height on one side, out of any scroll so a drag
        // on it is never taken for one, and its colours and actions sit beside it.
        if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
            com.wasimaster.wmchroma.ui.common.SidePanes(main = { canvas(Modifier.align(Alignment.Center).padding(16.dp).aspectRatio(1f)) }) {
                Spacer(Modifier.height(8.dp))
                grid()
                rest()
                Spacer(Modifier.height(32.dp))
            }
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            grid()
            canvas(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 560.dp).padding(16.dp).fillMaxWidth().aspectRatio(1f))
            rest()
        }
    }
    val which = choosing
    if (which != null) ColourChooser(stringResource(R.string.mesh_point_colour), m.colours.getOrNull(which) ?: host.lab.base, "mesh-point-$which", { choosing = null }) { c ->
        mesh?.let { keep(it.recoloured(which, c)) }
    }
    CollectedEffect("mesh-point-") { key, c ->
        val i = key.removePrefix("mesh-point-").toIntOrNull() ?: return@CollectedEffect
        mesh?.let { if (i < it.size) keep(it.recoloured(i, c)) }
    }
}

/** The point nearest [p] on a canvas [w] by [h] with the mesh [inset] from its edges, if one is within reach. */
private fun nearestPoint(m: Mesh, p: Offset, w: Float, h: Float, inset: Float, reach: Float): Int? {
    fun dist(i: Int) = hypot(inset + m.xs[i] * (w - 2 * inset) - p.x, inset + m.ys[i] * (h - 2 * inset) - p.y)
    val i = (0 until m.size).minBy { dist(it) }
    return i.takeIf { dist(it) < reach * 1.6 }
}

@Composable
private fun Swatch44(c: Colour, isCurrent: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(SquircleShape(12.dp)).background(c.shown())
            .border(if (isCurrent) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, SquircleShape(12.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = Formats.Hex.write(c) },
    )
}
