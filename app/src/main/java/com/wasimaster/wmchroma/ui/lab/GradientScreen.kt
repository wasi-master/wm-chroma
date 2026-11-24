package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.ui.common.coachTarget
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import com.wasimaster.wmchroma.ui.common.fitHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.mix.CssGradient
import com.wasimaster.wmchroma.engine.mix.GradientKind
import com.wasimaster.wmchroma.engine.mix.GradientStop
import com.wasimaster.wmchroma.engine.mix.HuePath
import com.wasimaster.wmchroma.engine.mix.RadialShape
import com.wasimaster.wmchroma.engine.mix.RadialSize
import com.wasimaster.wmchroma.formats.Backup
import com.wasimaster.wmchroma.formats.Json
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.ChipRow
import com.wasimaster.wmchroma.ui.common.CodeBlock
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.files.OutFile
import com.wasimaster.wmchroma.ui.files.shareFile
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmchroma.ui.kit.shown
import com.wasimaster.wmchroma.ui.kit.toCompose
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Image
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Inventory2
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Save
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The gradient as the store keeps it, every CSS setting included. */
fun gradientJson(g: CssGradient): String = Json.write(
    mapOf(
        "kind" to g.kind.name, "repeating" to g.repeating, "repeatSize" to g.repeatSize, "angle" to g.angle,
        "shape" to g.shape.name, "size" to g.size.name, "cx" to g.cx, "cy" to g.cy, "space" to g.space.id, "path" to g.path.name,
        "stops" to g.stops.map { mapOf("c" to Backup.colourJson(it.colour), "at" to it.at, "hint" to it.hint) },
    ),
    0,
)

/** Reads [gradientJson], and the older form (type linear, radial or sweep, mixed in OKLCH by default). */
fun parseGradient(text: String): CssGradient? {
    val m = Json.parseOrNull(text) as? Map<*, *> ?: return null
    val stops = (m["stops"] as? List<*>).orEmpty().mapNotNull { s ->
        val x = s as? Map<*, *> ?: return@mapNotNull null
        GradientStop(Backup.colourOf(x["c"]) ?: return@mapNotNull null, ((x["at"] as? Number)?.toDouble() ?: 0.0).coerceIn(0.0, 1.0), (x["hint"] as? Number)?.toDouble())
    }
    if (stops.size < 2) return null
    fun d(k: String, or: Double) = (m[k] as? Number)?.toDouble() ?: or
    val kind = (m["kind"] as? String)?.let { runCatching { GradientKind.valueOf(it) }.getOrNull() }
        ?: when (m["type"]) { "radial" -> GradientKind.RADIAL; "sweep" -> GradientKind.CONIC; else -> GradientKind.LINEAR }
    val old = m["kind"] == null
    return CssGradient(
        stops, kind, m["repeating"] == true, d("repeatSize", 0.25), d("angle", 90.0),
        runCatching { RadialShape.valueOf(m["shape"] as String) }.getOrDefault(if (old) RadialShape.CIRCLE else RadialShape.ELLIPSE),
        runCatching { RadialSize.valueOf(m["size"] as String) }.getOrDefault(RadialSize.FARTHEST_CORNER),
        d("cx", 0.5), d("cy", 0.5),
        Space.of(m["space"] as? String ?: if (old) "oklch" else "srgb") ?: Space.SRGB,
        runCatching { HuePath.valueOf(m["path"] as String) }.getOrDefault(HuePath.SHORTER),
    )
}

/** The spaces CSS can mix a gradient in, sRGB (what browsers use for hex colours) first. */
private val SPACES = listOf(Space.SRGB, Space.OKLAB, Space.OKLCH, Space.SRGB_LINEAR, Space.LAB, Space.LCH, Space.HSL, Space.HWB, Space.DISPLAY_P3)

private fun f(v: Double) = "%.1f".format(Locale.ROOT, v).removeSuffix(".0")

/** Compose code that draws the gradient as CSS does, with enough stops to carry the blending. */
fun gradientCompose(g: CssGradient): String {
    val n = if (g.repeating) 64 else 16
    val stops = g.samples(n).mapIndexed { i, c -> "    %.3ff to Color(0x%08X)".format(Locale.ROOT, i / (n - 1.0), c.toArgb()) }.joinToString(",\n")
    val draw = when (g.kind) {
        GradientKind.LINEAR -> """
            |Modifier.drawWithCache {
            |    // ${f(g.angle)}deg, measured as CSS measures it: 0 points up, 90 to the right.
            |    val a = Math.toRadians(${f(g.angle)})
            |    val half = (abs(size.width * sin(a)) + abs(size.height * cos(a))).toFloat() / 2
            |    val d = Offset((sin(a) * half).toFloat(), (-cos(a) * half).toFloat())
            |    val brush = Brush.linearGradient(*stops, start = center - d, end = center + d)
            |    onDrawBehind { drawRect(brush) }
            |}""".trimMargin()
        GradientKind.RADIAL -> """
            |Modifier.drawWithCache {
            |    // Compose draws circles; an ellipse is the circle stretched to the box.
            |    val c = Offset(size.width * ${f(g.cx)}f, size.height * ${f(g.cy)}f)
            |    val brush = Brush.radialGradient(*stops, center = c, radius = maxOf(size.width, size.height) * 0.75f)
            |    onDrawBehind { drawRect(brush) }
            |}""".trimMargin()
        GradientKind.CONIC -> """
            |Modifier.drawWithCache {
            |    // Compose sweeps start at three o'clock; CSS starts at twelve, so turn it.
            |    val c = Offset(size.width * ${f(g.cx)}f, size.height * ${f(g.cy)}f)
            |    val brush = Brush.sweepGradient(*stops, center = c)
            |    onDrawBehind { rotate(${f(g.angle - 90)}f, c) { drawRect(brush, topLeft = Offset(-size.width, -size.height), size = size * 3f) } }
            |}""".trimMargin()
    }
    return "val stops = arrayOf(\n$stops,\n)\n\n$draw\n"
}

/** SVG with sampled stops, as SVG has no CSS-style blending; it has no conic gradient at all. */
fun gradientSvg(g: CssGradient): String {
    val n = if (g.repeating) 64 else 16
    val stops = g.samples(n).mapIndexed { i, c -> "      <stop offset=\"${f(i * 100.0 / (n - 1))}%\" stop-color=\"${Formats.Hex.write(c)}\"/>" }.joinToString("\n")
    val s = 1080.0
    val def = when (g.kind) {
        GradientKind.LINEAR -> {
            val a = Math.toRadians(g.angle)
            val half = (abs(s * sin(a)) + abs(s * cos(a))) / 2
            val dx = sin(a) * half; val dy = -cos(a) * half
            "<linearGradient id=\"g\" gradientUnits=\"userSpaceOnUse\" x1=\"${f(s / 2 - dx)}\" y1=\"${f(s / 2 - dy)}\" x2=\"${f(s / 2 + dx)}\" y2=\"${f(s / 2 + dy)}\">\n$stops\n    </linearGradient>"
        }
        GradientKind.RADIAL -> "<radialGradient id=\"g\" gradientUnits=\"userSpaceOnUse\" cx=\"${f(g.cx * s)}\" cy=\"${f(g.cy * s)}\" r=\"${f(s * 0.75)}\">\n$stops\n    </radialGradient>"
        GradientKind.CONIC -> return "<!-- SVG has no conic gradient. Share the PNG instead. -->\n"
    }
    return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1080\" height=\"1080\" viewBox=\"0 0 1080 1080\">\n  <defs>\n    $def\n  </defs>\n  <rect width=\"1080\" height=\"1080\" fill=\"url(#g)\"/>\n</svg>\n"
}

/** The gradient drawn into a PNG, pixel by pixel, as a browser would draw it. */
fun gradientPng(g: CssGradient, w: Int = 1080, h: Int = 1080): ByteArray {
    val b = Bitmap.createBitmap(g.render(w, h), w, h, Bitmap.Config.ARGB_8888)
    return java.io.ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}

/**
 * CSS gradients with every setting CSS has: linear, radial and conic, plain or repeating, any
 * number of stops with positions and midpoints, and the space the colours mix in, sRGB by
 * default as browsers do for hex colours. The preview is drawn as a browser draws it, and the
 * samples show it on a button, a card and text.
 */
@Composable
fun GradientScreen(onBack: () -> Unit) {
    val host = LocalHost.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lab = host.lab
    val first = remember {
        val a = lab.set.getOrNull(0) ?: lab.base
        val b = lab.set.getOrNull(1) ?: Harmony.of(a, Rule.COMPLEMENTARY)[1]
        CssGradient(listOf(GradientStop(a, 0.0), GradientStop(b, 1.0)))
    }
    var json by rememberSaveable { mutableStateOf(gradientJson(first)) }
    val g = remember(json) { parseGradient(json) ?: first }
    val latest by rememberUpdatedState(g)
    fun update(next: CssGradient) { json = gradientJson(next) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf<Int?>(null) }
    var savedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var output by rememberSaveable { mutableStateOf("css") }
    val saved by rememberQuery(emptyList<com.wasimaster.wmchroma.data.ChromaStore.GradientRow>()) { it.gradients() }
    val savedWord = stringResource(R.string.gradient_saved)
    val name = stringResource(R.string.tool_gradient)
    val added = stringResource(R.string.added_to_tray)
    // The preview, drawn off the main thread whenever the gradient changes.
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(g) {
        image = withContext(Dispatchers.Default) {
            val w = 360; val h = (360 / 1.4).roundToInt()
            Bitmap.createBitmap(g.render(w, h), w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
    val stopsSorted = g.stops.sortedBy { it.at }
    fun setStops(s: List<GradientStop>) = update(g.copy(stops = s))
    val menu = listOf(
        MenuEntry.Item(stringResource(R.string.save), Icons.Outlined.Save) {
            val id = savedId
            val label = g.stops.joinToString(" → ") { Formats.Hex.write(it.colour) }.take(60)
            val text = gradientJson(g)
            host.write { savedId = host.store.saveGradient(id, label, text) }
            host.say(savedWord)
        },
        MenuEntry.Item(stringResource(R.string.gradient_png), Icons.Outlined.Image) {
            scope.launch {
                val png = withContext(Dispatchers.Default) { gradientPng(g) }
                shareFile(context, OutFile("gradient.png", "image/png", png), name)
            }
        },
        MenuEntry.Divider,
        MenuEntry.Item(stringResource(R.string.gradient_to_tray), Icons.Outlined.Inventory2) { host.write { host.store.addSwatches(host.store.trayId, g.samples(7)) }; host.say(added) },
        MenuEntry.Item(stringResource(R.string.gradient_stops_to_lab), Icons.Outlined.Science) { lab.replaceAll(stopsSorted.map { it.colour }, host.context.getString(R.string.from_gradient)); host.say(host.context.getString(R.string.lab_set_loaded)) },
    )
    LabScaffold(name, onBack, guide = GRADIENT_GUIDE, tour = GRADIENT_TOUR, menu = menu) {
        // The gradient and its stops; with room beside them, the settings and code scroll at the side.
        val picture: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { previewMax ->
            Box(Modifier.fitHeight(previewMax, 1.4f).coachTarget("grad-preview")) { Preview(g, image, onCentre = { x, y -> update(latest.copy(cx = x, cy = y)) }) }
            Box(Modifier.coachTarget("grad-stops")) { StopBar(g, selected, onSelect = { selected = it; haptics.tick() },
                onMove = { i, at -> val s = latest.stops.toMutableList(); if (i in s.indices) { s[i] = s[i].copy(at = at); update(latest.copy(stops = s)) } },
                onAdd = { at ->
                    if (g.stops.size < 12) {
                        val c = g.copy(repeating = false).colourAt(at)
                        setStops(g.stops + GradientStop(c, at)); selected = g.stops.size; haptics.click()
                    }
                }) }
            Box(Modifier.coachTarget("grad-stop")) { StopPanel(g, selected, onChoose = { choosing = selected }, onChange = { setStops(it) }, onRemove = {
                if (g.stops.size > 2) { setStops(g.stops.filterIndexed { i, _ -> i != selected }); selected = 0; haptics.confirm() }
            }) }
        }
        val settings: @Composable () -> Unit = {
            ToolHeading(R.string.gradient_shape)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).coachTarget("grad-kind")) {
                val kinds = listOf(GradientKind.LINEAR to R.string.gradient_linear, GradientKind.RADIAL to R.string.gradient_radial, GradientKind.CONIC to R.string.gradient_conic)
                kinds.forEachIndexed { i, (k, label) ->
                    SegmentedButton(g.kind == k, { update(g.copy(kind = k)); haptics.tick() }, SegmentedButtonDefaults.itemShape(i, kinds.size)) { Text(stringResource(label)) }
                }
            }
            Column(Modifier.coachTarget("grad-shape")) { Shape(g, ::update) }
            ToolHeading(R.string.gradient_space)
            ChipRow(Modifier.coachTarget("grad-space")) {
                for (s in SPACES) FilterChip(g.space == s, { update(g.copy(space = s)); haptics.tick() }, label = { Text(if (s == Space.SRGB) stringResource(R.string.gradient_srgb_default) else s.label) })
            }
            if (g.space.hueIndex >= 0) ChipRow(Modifier.padding(top = 4.dp)) {
                for ((p, label) in listOf(HuePath.SHORTER to R.string.hue_shorter, HuePath.LONGER to R.string.hue_longer, HuePath.INCREASING to R.string.hue_increasing, HuePath.DECREASING to R.string.hue_decreasing)) {
                    FilterChip(g.path == p, { update(g.copy(path = p)) }, label = { Text(stringResource(label)) })
                }
            }
            ToolNote(stringResource(if (g.space == Space.SRGB) R.string.gradient_space_note_srgb else R.string.gradient_space_note_other))
            ToolHeading(R.string.gradient_in_use)
            Box(Modifier.coachTarget("grad-samples")) { Samples(g, image) }
            ToolHeading(R.string.gradient_code)
            ChipRow(Modifier.coachTarget("grad-code")) {
                for ((id, label) in listOf("css" to "CSS", "tailwind" to "Tailwind", "compose" to "Compose", "svg" to "SVG")) FilterChip(output == id, { output = id }, label = { Text(label) })
            }
            val code = when (output) { "tailwind" -> g.tailwind() + "\n"; "compose" -> gradientCompose(g); "svg" -> gradientSvg(g); else -> g.css() }
            CodeBlock(code, Modifier.padding(16.dp), onCopy = { haptics.confirm(); host.copy(code, name) })
            if (saved.isNotEmpty()) {
                ToolHeading(R.string.gradient_saved_list)
                ChipRow {
                    for (row in saved) {
                        val gs = remember(row.json) { parseGradient(row.json) } ?: continue
                        val cols = remember(gs) { gs.copy(repeating = false).samples(16).map { it.toCompose() } }
                        Box(
                            Modifier.size(width = 96.dp, height = 56.dp).clip(SquircleShape(14.dp)).background(Brush.horizontalGradient(cols))
                                .border(if (savedId == row.id) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, SquircleShape(14.dp))
                                .clickable { haptics.click(); json = gradientJson(gs); selected = 0; savedId = row.id }
                                .semantics { contentDescription = row.name },
                        )
                    }
                }
            }
        }
        if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
            com.wasimaster.wmchroma.ui.common.SidePanes(main = {
                // The stop bar and the stop's own row take ~150dp under the preview.
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val fit = (maxHeight - 150.dp).coerceAtLeast(120.dp)
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { picture(fit) }
                }
            }) {
                settings()
                Spacer(Modifier.height(32.dp))
            }
        } else Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            picture(if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.wide) 480.dp else androidx.compose.ui.unit.Dp.Unspecified)
            com.wasimaster.wmchroma.ui.common.Centred(max = 720.dp) { Column { settings() } }
        }
    }
    val which = choosing
    if (which != null && which in g.stops.indices) {
        ColourChooser(stringResource(R.string.gradient_stop_colour), g.stops[which].colour, "gradient-stop-$which", { choosing = null }) { c ->
            val s = latest.stops.toMutableList(); if (which in s.indices) { s[which] = s[which].copy(colour = c); update(latest.copy(stops = s)) }
        }
    }
    CollectedEffect("gradient-stop-") { key, c ->
        val i = key.removePrefix("gradient-stop-").toIntOrNull() ?: return@CollectedEffect
        val s = latest.stops.toMutableList(); if (i in s.indices) { s[i] = s[i].copy(colour = c); update(latest.copy(stops = s)) }
    }
}

/** The gradient as a browser draws it; radial and conic gradients have a handle for their centre. */
@Composable
private fun Preview(g: CssGradient, image: ImageBitmap?, onCentre: (Double, Double) -> Unit) {
    val name = stringResource(R.string.tool_gradient)
    BoxWithConstraints(Modifier.padding(16.dp).fillMaxWidth().aspectRatio(1.4f).clip(SquircleShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).semantics { contentDescription = name }) {
        if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        if (g.kind != GradientKind.LINEAR) {
            val density = LocalDensity.current
            val w = with(density) { maxWidth.toPx() }; val h = with(density) { maxHeight.toPx() }
            val latest by rememberUpdatedState(g)
            val r = with(density) { 14.dp.toPx() }
            Box(
                Modifier.fillMaxSize().pointerInput(w, h) {
                    detectDragGestures { change, d ->
                        change.consume()
                        onCentre(((latest.cx * w + d.x) / w).coerceIn(0.0, 1.0), ((latest.cy * h + d.y) / h).coerceIn(0.0, 1.0))
                    }
                }.drawBehind {
                    val p = Offset((g.cx * w).toFloat(), (g.cy * h).toFloat())
                    drawCircle(Color.Black.copy(alpha = 0.4f), r + 2.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                    drawCircle(Color.White, r, p, style = Stroke(3.dp.toPx()))
                },
            )
        }
    }
}

/** The stops along a bar: drag to move, tap the bar to add, tap a stop to choose it. */
@Composable
private fun StopBar(g: CssGradient, selected: Int, onSelect: (Int) -> Unit, onMove: (Int, Double) -> Unit, onAdd: (Double) -> Unit) {
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val bar = remember(g) { g.copy(repeating = false).samples(48).map { it.toCompose() } }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 8.dp).height(56.dp)) {
        val w = with(density) { maxWidth.toPx() }
        Box(
            Modifier.fillMaxWidth().height(24.dp).align(Alignment.Center).clip(SquircleShape(12.dp)).background(Brush.horizontalGradient(bar))
                .pointerInput(w) { detectTapGestures { p -> onAdd((p.x / w).toDouble().coerceIn(0.0, 1.0)) } },
        )
        // Midpoint hints as small diamonds between their stops.
        val sorted = g.stops.sortedBy { it.at }
        for (k in 0 until sorted.lastIndex) {
            val h = sorted[k].hint ?: continue
            val x = ((sorted[k].at + h * (sorted[k + 1].at - sorted[k].at)) * w).toFloat()
            Box(Modifier.offset { IntOffset((x - with(density) { 5.dp.toPx() }).roundToInt(), with(density) { 4.dp.toPx() }.roundToInt()) }.size(10.dp).clip(SquircleShape(2.dp)).background(MaterialTheme.colorScheme.onSurface))
        }
        val latestStops by rememberUpdatedState(g.stops)
        g.stops.forEachIndexed { i, s ->
            val x = (s.at * w).toFloat()
            Box(
                Modifier.offset { IntOffset((x - with(density) { 18.dp.toPx() }).roundToInt(), 0) }
                    .align(Alignment.CenterStart).size(36.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                    .background(Color.White).padding(if (i == selected) 3.dp else 5.dp).clip(CircleShape).background(s.colour.shown())
                    .pointerInput(i, w) {
                        detectDragGestures(onDragStart = { onSelect(i); haptics.lift() }, onDragEnd = { haptics.click() }) { change, d ->
                            change.consume()
                            val now = latestStops.getOrNull(i) ?: return@detectDragGestures
                            onMove(i, (now.at + d.x / w).coerceIn(0.0, 1.0))
                        }
                    }
                    .pointerInput(i) { detectTapGestures { onSelect(i) } }
                    .semantics { contentDescription = "Stop ${i + 1}, ${Formats.Hex.write(s.colour)}, ${(s.at * 100).roundToInt()}%" },
            )
        }
    }
}

/** The chosen stop: its colour (tap to change), where it sits, its midpoint to the next, and Remove. */
@Composable
private fun StopPanel(g: CssGradient, selected: Int, onChoose: () -> Unit, onChange: (List<GradientStop>) -> Unit, onRemove: () -> Unit) {
    val s = g.stops.getOrNull(selected) ?: return
    val haptics = rememberHaptics()
    val next = g.stops.filter { it.at > s.at }.minByOrNull { it.at }
    Column(Modifier.padding(horizontal = 16.dp).clip(SquircleShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(SquircleShape(12.dp)).background(s.colour.shown()).border(1.dp, Color.Black.copy(alpha = 0.12f), SquircleShape(12.dp))
                    .clickable(onClickLabel = stringResource(R.string.gradient_stop_colour)) { haptics.click(); onChoose() },
            )
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(Formats.Hex.write(s.colour), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
                Text(stringResource(R.string.gradient_stop_at, (s.at * 100).roundToInt()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(enabled = g.stops.size > 2, onClick = onRemove) { Icon(Icons.Outlined.Delete, stringResource(R.string.gradient_remove_stop)) }
        }
        if (next != null) {
            val h = s.hint ?: 0.5
            Text(stringResource(R.string.gradient_midpoint, (h * 100).roundToInt()), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge)
            Slider(h.toFloat(), { v ->
                val snapped = ((v * 20).roundToInt() / 20.0).coerceIn(0.05, 0.95)
                if (abs(snapped - h) > 1e-6) haptics.detent()
                onChange(g.stops.mapIndexed { i, st -> if (i == selected) st.copy(hint = snapped.takeIf { abs(it - 0.5) > 1e-6 }) else st })
            }, valueRange = 0.05f..0.95f)
        }
    }
}

/** The settings for the chosen shape, CSS's own: angle, size and shape keywords, repeating. */
@Composable
private fun Shape(g: CssGradient, update: (CssGradient) -> Unit) {
    val haptics = rememberHaptics()
    when (g.kind) {
        GradientKind.LINEAR, GradientKind.CONIC -> {
            Text(stringResource(if (g.kind == GradientKind.LINEAR) R.string.gradient_angle else R.string.gradient_from, g.angle.roundToInt()), Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), style = MaterialTheme.typography.labelLarge)
            Slider(g.angle.toFloat(), { v -> val snapped = (v / 15f).roundToInt() * 15.0; if (snapped != g.angle) haptics.detent(); update(g.copy(angle = snapped)) }, Modifier.padding(horizontal = 16.dp), valueRange = 0f..360f)
            if (g.kind == GradientKind.CONIC) ToolNote(stringResource(R.string.gradient_centre_note))
        }
        GradientKind.RADIAL -> {
            ChipRow(Modifier.padding(top = 12.dp)) {
                for (s in RadialShape.entries) FilterChip(g.shape == s, { update(g.copy(shape = s)) }, label = { Text(s.css) })
                VerticalDivider(Modifier.height(24.dp))
                for (s in RadialSize.entries) FilterChip(g.size == s, { update(g.copy(size = s)) }, label = { Text(s.css) })
            }
            ToolNote(stringResource(R.string.gradient_centre_note))
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.gradient_repeating), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.gradient_repeating_sum), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(g.repeating, { update(g.copy(repeating = it)); haptics.click() })
    }
    if (g.repeating) {
        Text(stringResource(R.string.gradient_repeat_every, (g.repeatSize * 100).roundToInt()), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelLarge)
        Slider(g.repeatSize.toFloat(), { v -> update(g.copy(repeatSize = ((v * 20).roundToInt() / 20.0).coerceIn(0.05, 0.5))) }, Modifier.padding(horizontal = 16.dp), valueRange = 0.05f..0.5f)
    }
}

/** The gradient where it is used: a button, a card's header, and a heading in gradient text. */
@Composable
private fun Samples(g: CssGradient, image: ImageBitmap?) {
    val cols = remember(g) { g.copy(repeating = false).samples(24).map { it.toCompose() } }
    val mid = g.colourAt(0.5)
    val ink = contentOn(mid.shown())
    val fill: Modifier = if (image != null) Modifier.drawBehind { drawImage(image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())) } else Modifier.background(Brush.horizontalGradient(cols))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.height(48.dp).clip(CircleShape).then(fill).padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.gradient_sample_button), color = ink, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            }
            Box(Modifier.size(48.dp).clip(CircleShape).then(fill))
            Box(Modifier.width(96.dp).height(8.dp).clip(CircleShape).then(fill))
        }
        Card(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(72.dp).then(fill))
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.theme_sample_card), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.theme_sample_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            stringResource(R.string.gradient_sample_text),
            style = MaterialTheme.typography.headlineMedium.merge(TextStyle(brush = Brush.horizontalGradient(cols), fontWeight = FontWeight.Black)),
        )
    }
}
