package com.wasimaster.wmchroma.ui.lab

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.mix.HuePath
import com.wasimaster.wmchroma.engine.mix.Stop
import com.wasimaster.wmchroma.engine.mix.sampleGradient
import com.wasimaster.wmchroma.formats.Backup
import com.wasimaster.wmchroma.formats.Json
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ToolScaffold
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.files.OutFile
import com.wasimaster.wmchroma.ui.files.shareFile
import com.wasimaster.wmchroma.ui.kit.LocalGamut
import com.wasimaster.wmchroma.ui.kit.LocalVision
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.dropTarget
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A gradient as the editor holds it and the store keeps it. */
data class GradientSpec(
    val stops: List<Stop>,
    val type: String = "linear",
    val angle: Double = 90.0,
    val space: Space = Space.OKLCH,
    val path: HuePath = HuePath.SHORTER,
) {
    fun json(): String = Json.write(
        mapOf(
            "type" to type, "angle" to angle, "space" to space.id, "path" to path.name,
            "stops" to stops.map { mapOf("c" to Backup.colourJson(it.colour), "at" to it.at) },
        ),
        0,
    )

    fun samples(n: Int): List<Colour> = sampleGradient(stops, n, space, path)

    companion object {
        fun parse(text: String): GradientSpec? {
            val m = Json.parseOrNull(text) as? Map<*, *> ?: return null
            val stops = (m["stops"] as? List<*>).orEmpty().mapNotNull { s ->
                val x = s as? Map<*, *> ?: return@mapNotNull null
                Stop(Backup.colourOf(x["c"]) ?: return@mapNotNull null, ((x["at"] as? Double) ?: 0.0).coerceIn(0.0, 1.0))
            }
            if (stops.size < 2) return null
            return GradientSpec(
                stops, m["type"] as? String ?: "linear", (m["angle"] as? Double) ?: 90.0,
                Space.of(m["space"] as? String ?: "oklch") ?: Space.OKLCH,
                runCatching { HuePath.valueOf(m["path"] as String) }.getOrDefault(HuePath.SHORTER),
            )
        }
    }
}

private val SPACES = listOf(Space.OKLCH, Space.OKLAB, Space.SRGB, Space.SRGB_LINEAR, Space.LCH, Space.LAB, Space.HSL)

private fun cssSpace(s: Space) = when (s) {
    Space.SRGB -> "srgb"; Space.SRGB_LINEAR -> "srgb-linear"; Space.OKLCH -> "oklch"; Space.OKLAB -> "oklab"
    Space.LCH -> "lch"; Space.LAB -> "lab"; Space.HSL -> "hsl"; else -> "oklab"
}

private fun f(v: Double) = "%.1f".format(Locale.ROOT, v).removeSuffix(".0")

/** CSS with the interpolation space named (CSS Color 4) and an sRGB-stops fallback before it. */
fun gradientCss(g: GradientSpec): String {
    val stops = g.stops.sortedBy { it.at }.joinToString(", ") { "${Formats.Oklch.write(it.colour)} ${f(it.at * 100)}%" }
    val hue = if (g.space.hueIndex >= 0 && g.path != HuePath.SHORTER) " ${g.path.name.lowercase(Locale.ROOT)} hue" else ""
    val inSpace = "in ${cssSpace(g.space)}$hue"
    val fallback = g.samples(12).mapIndexed { i, c -> "${Formats.Hex.write(c)} ${f(i * 100.0 / 11)}%" }.joinToString(", ")
    val head = when (g.type) { "radial" -> "radial-gradient(circle"; "sweep" -> "conic-gradient(from ${f(g.angle)}deg"; else -> "linear-gradient(${f(g.angle)}deg" }
    return "background: ${head}, $fallback);\nbackground: ${head} $inSpace, $stops);\n"
}

/** Compose code with enough stops that the chosen space survives Compose's sRGB interpolation. */
fun gradientCompose(g: GradientSpec): String {
    val s = g.samples(16)
    val stops = s.mapIndexed { i, c -> "    %.3ff to Color(0x%08X)".format(Locale.ROOT, i / 15.0, c.toArgb()) }.joinToString(",\n")
    val call = when (g.type) { "radial" -> "Brush.radialGradient"; "sweep" -> "Brush.sweepGradient"; else -> "Brush.linearGradient" }
    return "val gradient = $call(\n$stops,\n)\n"
}

/** SVG with 16 stops sampled in the chosen space. */
fun gradientSvg(g: GradientSpec): String {
    val s = g.samples(16)
    val stops = s.mapIndexed { i, c -> "      <stop offset=\"${f(i * 100.0 / 15)}%\" stop-color=\"${Formats.Hex.write(c)}\"/>" }.joinToString("\n")
    val a = Math.toRadians(g.angle - 90)
    val def = if (g.type == "radial") "<radialGradient id=\"g\">\n$stops\n    </radialGradient>"
    else "<linearGradient id=\"g\" x1=\"${f(50 - cos(a) * 50)}%\" y1=\"${f(50 - sin(a) * 50)}%\" x2=\"${f(50 + cos(a) * 50)}%\" y2=\"${f(50 + sin(a) * 50)}%\">\n$stops\n    </linearGradient>"
    return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1080\" height=\"1080\" viewBox=\"0 0 1080 1080\">\n  <defs>\n    $def\n  </defs>\n  <rect width=\"1080\" height=\"1080\" fill=\"url(#g)\"/>\n</svg>\n"
}

/** The gradient drawn into a square PNG, pixel by pixel in the chosen space. */
fun gradientPng(g: GradientSpec, size: Int = 1080): ByteArray {
    val n = 512
    val lut = g.samples(n).map { it.toArgb() }.toIntArray()
    val px = IntArray(size * size)
    val a = Math.toRadians(g.angle - 90)
    val dx = cos(a); val dy = sin(a)
    for (y in 0 until size) for (x in 0 until size) {
        val u = x / (size - 1.0) - 0.5; val v = y / (size - 1.0) - 0.5
        val t = when (g.type) {
            "radial" -> kotlin.math.sqrt(u * u + v * v) / 0.5
            "sweep" -> ((Math.toDegrees(kotlin.math.atan2(v, u)) - g.angle + 90 + 720) % 360) / 360
            else -> (u * dx + v * dy) / (kotlin.math.abs(dx) * 0.5 + kotlin.math.abs(dy) * 0.5) * 0.5 + 0.5
        }
        px[y * size + x] = lut[(t.coerceIn(0.0, 1.0) * (n - 1)).roundToInt()]
    }
    val b = Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    return java.io.ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}

/**
 * Gradients with any number of stops, mixed in the space you choose: OKLCH keeps a blue-to-
 * yellow gradient bright through the middle, where sRGB passes through grey. Stops drag along
 * the bar; a swatch from the tray can be dropped on a stop.
 */
@Composable
fun GradientScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val first = host.session.committed
    val stops = remember { mutableStateListOf(Stop(first, 0.0), Stop(com.wasimaster.wmchroma.engine.make.Harmony.of(first, com.wasimaster.wmchroma.engine.make.Rule.COMPLEMENTARY)[1], 1.0)) }
    var selected by remember { mutableIntStateOf(0) }
    var type by rememberSaveable { mutableStateOf("linear") }
    var angle by rememberSaveable { mutableFloatStateOf(90f) }
    var spaceId by rememberSaveable { mutableStateOf(Space.OKLCH.id) }
    var path by rememberSaveable { mutableStateOf(HuePath.SHORTER.name) }
    var savedId by remember { mutableStateOf<Long?>(null) }
    var output by rememberSaveable { mutableStateOf("css") }
    val saved by rememberQuery(emptyList<com.wasimaster.wmchroma.data.ChromaStore.GradientRow>()) { it.gradients() }
    val spec = GradientSpec(stops.toList(), type, angle.toDouble(), Space.of(spaceId) ?: Space.OKLCH, HuePath.valueOf(path))
    val gamut = LocalGamut.current
    val vision = LocalVision.current
    val brushColours = remember(spec, gamut, vision) { spec.samples(64).map { it.toCompose(gamut, vision) } }
    val savedWord = stringResource(R.string.gradient_saved)
    val copied = stringResource(R.string.copied)
    val name = stringResource(R.string.tool_gradient)
    ToolScaffold(name, onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            // The preview, drawn with 64 stops sampled in the chosen space.
            Canvas(Modifier.padding(16.dp).fillMaxWidth().aspectRatio(1.4f).clip(SquircleShape(24.dp)).semantics { contentDescription = name }) {
                val brush = when (type) {
                    "radial" -> Brush.radialGradient(brushColours, center, size.minDimension / 1.6f)
                    "sweep" -> Brush.sweepGradient(brushColours, center)
                    else -> {
                        val a = Math.toRadians(angle - 90.0)
                        val half = Offset((cos(a) * size.width / 2).toFloat(), (sin(a) * size.height / 2).toFloat())
                        Brush.linearGradient(brushColours, center - half, center + half)
                    }
                }
                drawRect(brush)
            }
            StopBar(stops, selected, brushColours, onSelect = { selected = it; haptics.tick() }, onAdd = { at ->
                if (stops.size < 12) {
                    val c = spec.samples(101)[(at * 100).roundToInt()]
                    stops += Stop(c, at); selected = stops.lastIndex; haptics.click()
                }
            })
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val s = stops.getOrNull(selected)
                if (s != null) {
                    Box(Modifier.size(36.dp).clip(SquircleShape(10.dp)).background(s.colour.shown()).clickable { host.openDetail(s.colour) })
                    Text("${Formats.Hex.write(s.colour)} · ${(s.at * 100).roundToInt()}%", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
                    TextButton(onClick = { stops[selected] = s.copy(colour = host.session.committed); haptics.click() }) { Text(stringResource(R.string.gradient_use_editor)) }
                    IconButton(enabled = stops.size > 2, onClick = { stops.removeAt(selected); selected = 0; haptics.confirm() }) { Icon(Icons.Outlined.Delete, stringResource(R.string.gradient_remove_stop)) }
                }
            }
            ToolNote(stringResource(R.string.gradient_help))
            ToolHeading(R.string.gradient_shape)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((id, label) in listOf("linear" to R.string.gradient_linear, "radial" to R.string.gradient_radial, "sweep" to R.string.gradient_sweep)) {
                    FilterChip(type == id, { type = id; haptics.tick() }, label = { Text(stringResource(label)) })
                }
            }
            if (type != "radial") {
                Text(stringResource(R.string.gradient_angle, angle.roundToInt()), Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge)
                Slider(angle, { v -> val snapped = (v / 15f).roundToInt() * 15f; if (snapped != angle) haptics.detent(); angle = snapped }, Modifier.padding(horizontal = 16.dp), valueRange = 0f..360f)
            }
            ToolHeading(R.string.gradient_space)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in SPACES) FilterChip(spaceId == s.id, { spaceId = s.id; haptics.tick() }, label = { Text(s.label) })
            }
            if ((Space.of(spaceId) ?: Space.OKLCH).hueIndex >= 0) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((p, label) in listOf(HuePath.SHORTER to R.string.hue_shorter, HuePath.LONGER to R.string.hue_longer, HuePath.INCREASING to R.string.hue_increasing, HuePath.DECREASING to R.string.hue_decreasing)) {
                        FilterChip(path == p.name, { path = p.name }, label = { Text(stringResource(label)) })
                    }
                }
            }
            ToolHeading(R.string.gradient_code)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((id, label) in listOf("css" to "CSS", "compose" to "Compose", "svg" to "SVG")) FilterChip(output == id, { output = id }, label = { Text(label) })
            }
            val code = when (output) { "compose" -> gradientCompose(spec); "svg" -> gradientSvg(spec); else -> gradientCss(spec) }
            Text(
                code, Modifier.padding(16.dp).fillMaxWidth().clip(SquircleShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).horizontalScroll(rememberScrollState()).padding(12.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), maxLines = 14,
            )
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { haptics.confirm(); host.copy(code, name); host.say(copied) }) { Text(stringResource(R.string.copy)) }
                FilledTonalButton(onClick = {
                    scope.launch {
                        val png = withContext(Dispatchers.Default) { gradientPng(spec) }
                        shareFile(context, OutFile("gradient.png", "image/png", png), name)
                    }
                }) { Text(stringResource(R.string.gradient_png)) }
                OutlinedButton(onClick = {
                    haptics.confirm()
                    val json = spec.json(); val id = savedId
                    val label = stops.joinToString(" → ") { Formats.Hex.write(it.colour) }.take(60)
                    host.write { savedId = host.store.saveGradient(id, label, json) }
                    host.say(savedWord)
                }) { Text(stringResource(R.string.save)) }
                OutlinedButton(onClick = { host.write { host.store.addSwatches(host.store.trayId, spec.samples(7)) }; host.say(context.getString(R.string.added_to_tray)) }) { Text(stringResource(R.string.gradient_to_tray)) }
            }
            if (saved.isNotEmpty()) {
                ToolHeading(R.string.gradient_saved_list)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (g in saved) {
                        val gs = remember(g.json) { GradientSpec.parse(g.json) } ?: continue
                        val cols = remember(gs) { gs.samples(16).map { it.toCompose() } }
                        Box(
                            Modifier.size(width = 96.dp, height = 56.dp).clip(SquircleShape(14.dp)).background(Brush.horizontalGradient(cols))
                                .border(if (savedId == g.id) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, SquircleShape(14.dp))
                                .clickable {
                                    haptics.click()
                                    stops.clear(); stops.addAll(gs.stops); selected = 0
                                    type = gs.type; angle = gs.angle.toFloat(); spaceId = gs.space.id; path = gs.path.name; savedId = g.id
                                }
                                .semantics { contentDescription = g.name },
                        )
                    }
                }
            }
        }
    }
}

/** The stops along a bar: drag to move, tap the bar to add, drop a swatch on a stop to recolour it. */
@Composable
private fun StopBar(stops: MutableList<Stop>, selected: Int, colours: List<Color>, onSelect: (Int) -> Unit, onAdd: (Double) -> Unit) {
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp).height(56.dp)) {
        val w = with(density) { maxWidth.toPx() }
        Box(
            Modifier.fillMaxWidth().height(24.dp).align(Alignment.Center).clip(SquircleShape(12.dp)).background(Brush.horizontalGradient(colours))
                .pointerInput(w) { detectTapGestures { p -> onAdd((p.x / w).toDouble().coerceIn(0.0, 1.0)) } },
        )
        stops.forEachIndexed { i, s ->
            val x = (s.at * w).toFloat()
            Box(
                Modifier.offset { IntOffset((x - with(density) { 18.dp.toPx() }).roundToInt(), 0) }
                    .align(Alignment.CenterStart).size(36.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                    .background(Color.White).padding(if (i == selected) 3.dp else 5.dp).clip(CircleShape).background(s.colour.shown())
                    .dropTarget("gradient-stop-$i") { o, _ -> stops[i] = stops[i].copy(colour = o.colour); haptics.click() }
                    .pointerInput(i, w) {
                        detectDragGestures(onDragStart = { onSelect(i); haptics.lift() }, onDragEnd = { haptics.click() }) { change, d ->
                            change.consume()
                            val now = stops.getOrNull(i) ?: return@detectDragGestures
                            stops[i] = now.copy(at = (now.at + d.x / w).coerceIn(0.0, 1.0))
                        }
                    }
                    .pointerInput(i) { detectTapGestures { onSelect(i) } }
                    .semantics { contentDescription = "Stop ${i + 1}, ${(s.at * 100).roundToInt()}%" },
            )
        }
    }
}
