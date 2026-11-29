// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/GradientScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.engine.platform.hexDigits
import com.wasimaster.wmchroma.engine.platform.toDegrees
import com.wasimaster.wmchroma.engine.platform.toRadians
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.compat.Bitmap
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.wasimaster.wmchroma.compat.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import com.wasimaster.wmchroma.compat.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.focusable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.wasimaster.wmchroma.res.pluralStringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import com.wasimaster.wmchroma.ui.common.nameOf
import com.wasimaster.wmchroma.ui.common.rememberNames
import com.wasimaster.wmchroma.ui.common.spoken
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.make.Harmony
import com.wasimaster.wmchroma.engine.make.Rule
import com.wasimaster.wmchroma.engine.mix.Bezier
import com.wasimaster.wmchroma.engine.mix.CssGradient
import com.wasimaster.wmchroma.engine.mix.Ease
import com.wasimaster.wmchroma.engine.mix.EaseKind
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
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Save
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.hueOr
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.ui.files.BrandIcons
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Add
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronLeft
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ChevronRight
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ContentCopy
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DataUsage
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Gradient
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LinearScale
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.RadioButtonChecked
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.RestartAlt
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.SwapHoriz
import kotlin.math.atan2
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The gradient as the store keeps it, every CSS setting included. */
fun gradientJson(g: CssGradient): String = Json.write(
    mapOf(
        "kind" to g.kind.name, "repeating" to g.repeating, "repeatSize" to g.repeatSize, "angle" to g.angle,
        "shape" to g.shape.name, "size" to g.size.name, "cx" to g.cx, "cy" to g.cy, "space" to g.space.id, "path" to g.path.name,
        "stops" to g.stops.map { mapOf("c" to Backup.colourJson(it.colour), "at" to it.at, "hint" to it.hint) + easeJson(it.ease) },
    ),
    0,
)

/** A stop's easing: its name, or a custom curve's four numbers. A stop with none has no such field, as before there was easing. */
private fun easeJson(ease: Ease?): Map<String, Any?> = when {
    ease == null -> emptyMap()
    ease.kind == EaseKind.CUSTOM -> mapOf("ease" to ease.curve.let { listOf(it.x1, it.y1, it.x2, it.y2) })
    else -> mapOf("ease" to ease.kind.id)
}

/** Reads [easeJson]'s field; anything that is not an easing is none. */
private fun easeOf(v: Any?): Ease? = when (v) {
    is String -> EaseKind.of(v)?.takeIf { it != EaseKind.CUSTOM }?.let { Ease(it) }
    is List<*> -> Bezier.of(v.map { (it as? Number)?.toDouble() ?: Double.NaN })?.let { Ease(EaseKind.CUSTOM, it) }
    else -> null
}

/** Reads [gradientJson], and the older form (type linear, radial or sweep, mixed in OKLCH by default). */
fun parseGradient(text: String): CssGradient? {
    val m = Json.parseOrNull(text) as? Map<*, *> ?: return null
    val stops = (m["stops"] as? List<*>).orEmpty().mapNotNull { s ->
        val x = s as? Map<*, *> ?: return@mapNotNull null
        GradientStop(Backup.colourOf(x["c"]) ?: return@mapNotNull null, ((x["at"] as? Number)?.toDouble() ?: 0.0).coerceIn(0.0, 1.0), (x["hint"] as? Number)?.toDouble(), easeOf(x["ease"]))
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

private fun f(v: Double) = fixed(v, 1).removeSuffix(".0")

/**
 * The size of the tile an eased gradient's brush repeats, or null when it draws the whole line. A
 * sweep cannot repeat, so a conic gradient's tiles are written out instead.
 */
private fun brushTile(g: CssGradient): Double? = if (g.eased && g.kind != GradientKind.CONIC) g.tile else null

/** An eased gradient's plain stops, from 0 to 1 along what its brush draws: one tile, or the whole line. */
private fun brushStops(g: CssGradient): List<GradientStop> {
    val span = brushTile(g) ?: 1.0
    return g.line(span).map { it.copy(at = it.at / span) }
}

/** Compose code for an eased radial gradient round [c], as far as CSS's keywords reach, with its brush repeated every [tile]. */
private fun easedRadial(g: CssGradient, c: String, tile: Double?): String {
    val nearest = g.size == RadialSize.CLOSEST_SIDE || g.size == RadialSize.CLOSEST_CORNER
    val corner = g.size == RadialSize.CLOSEST_CORNER || g.size == RadialSize.FARTHEST_CORNER
    val pick = if (nearest) "minOf" else "maxOf"
    val (rx, ry) = when {
        g.shape == RadialShape.ELLIPSE -> if (corner) "x * sqrt(2f)" to "y * sqrt(2f)" else "x" to "y"
        corner -> "hypot(x, y)" to "rx"
        else -> "$pick(x, y)" to "rx"
    }
    val repeats = if (tile == null) "" else " * ${num(tile, 5)}f, tileMode = TileMode.Repeated"
    return """
        |Modifier.drawWithCache {
        |    // ${g.shape.css} ${g.size.css}, sized as CSS sizes it.
        |    val c = $c
        |    val x = $pick(c.x, size.width - c.x)
        |    val y = $pick(c.y, size.height - c.y)
        |    val rx = ($rx).coerceAtLeast(0.01f)
        |    val ry = ($ry).coerceAtLeast(0.01f)
        |    val brush = Brush.radialGradient(*stops, center = c, radius = rx$repeats)
        |    // Compose draws circles; an ellipse is the circle squashed, over a box stretched to match.
        |    val h = size.height * rx / ry
        |    onDrawBehind { scale(1f, ry / rx, c) { drawRect(brush, Offset(0f, c.y * (1 - rx / ry)), Size(size.width, h)) } }
        |}""".trimMargin()
}

/** Compose code that draws the gradient as CSS does, with enough stops to carry the blending. */
fun gradientCompose(g: CssGradient): String {
    val n = if (g.repeating) 64 else 16
    val stops = if (g.eased) brushStops(g).joinToString(",\n") { "    " + fixed(it.at, 5) + "f to Color(0x" + hexDigits(it.colour.toArgb(), 8, upper = true) + ")" }
    else g.samples(n).mapIndexed { i, c -> "    " + fixed(i / (n - 1.0), 3) + "f to Color(0x" + hexDigits(c.toArgb(), 8, upper = true) + ")" }.joinToString(",\n")
    val tile = brushTile(g)
    val end = if (tile == null) "center + d" else "center - d + d * ${num(tile * 2, 5)}f, tileMode = TileMode.Repeated"
    // The centre's two decimals matter to an eased gradient, which is written to match the preview.
    val c = if (g.eased) "Offset(size.width * ${num(g.cx, 4)}f, size.height * ${num(g.cy, 4)}f)" else "Offset(size.width * ${f(g.cx)}f, size.height * ${f(g.cy)}f)"
    val draw = when (g.kind) {
        GradientKind.LINEAR -> """
            |Modifier.drawWithCache {
            |    // ${f(g.angle)}deg, measured as CSS measures it: 0 points up, 90 to the right.
            |    val a = toRadians(${f(g.angle)})
            |    val half = (abs(size.width * sin(a)) + abs(size.height * cos(a))).toFloat() / 2
            |    val d = Offset((sin(a) * half).toFloat(), (-cos(a) * half).toFloat())
            |    val brush = Brush.linearGradient(*stops, start = center - d, end = $end)
            |    onDrawBehind { drawRect(brush) }
            |}""".trimMargin()
        GradientKind.RADIAL -> if (g.eased) easedRadial(g, c, tile) else """
            |Modifier.drawWithCache {
            |    // Compose draws circles; an ellipse is the circle stretched to the box.
            |    val c = $c
            |    val brush = Brush.radialGradient(*stops, center = c, radius = maxOf(size.width, size.height) * 0.75f)
            |    onDrawBehind { drawRect(brush) }
            |}""".trimMargin()
        GradientKind.CONIC -> """
            |Modifier.drawWithCache {
            |    // Compose sweeps start at three o'clock; CSS starts at twelve, so turn it.
            |    val c = $c
            |    val brush = Brush.sweepGradient(*stops, center = c)
            |    onDrawBehind { rotate(${f(g.angle - 90)}f, c) { drawRect(brush, topLeft = Offset(-size.width, -size.height), size = size * 3f) } }
            |}""".trimMargin()
    }
    return "val stops = arrayOf(\n$stops,\n)\n\n$draw\n"
}

/** SVG with sampled stops, as SVG has no CSS-style blending; it has no conic gradient at all. */
fun gradientSvg(g: CssGradient): String {
    val n = if (g.repeating) 64 else 16
    // SVG mixes colour and opacity apart; an eased gradient's stops are made to look the same that way.
    val stops = if (g.eased) brushStops(g).joinToString("\n") {
        val opacity = if (it.colour.alpha < 0.9995) " stop-opacity=\"${num(it.colour.alpha, 4)}\"" else ""
        "      <stop offset=\"${num(it.at * 100, 3)}%\" stop-color=\"${Formats.Hex.write(it.colour.copy(alpha = 1.0))}\"$opacity/>"
    } else g.samples(n).mapIndexed { i, c -> "      <stop offset=\"${f(i * 100.0 / (n - 1))}%\" stop-color=\"${Formats.Hex.write(c)}\"/>" }.joinToString("\n")
    val s = 1080.0
    val tile = brushTile(g)
    val spread = if (tile == null) "" else " spreadMethod=\"repeat\""
    val def = when (g.kind) {
        GradientKind.LINEAR -> {
            val a = toRadians(g.angle)
            val half = (abs(s * sin(a)) + abs(s * cos(a))) / 2
            val dx = sin(a) * half; val dy = -cos(a) * half
            // A short tile repeats many times over, so where it starts and ends is written more finely.
            val (x1, y1) = if (tile == null) f(s / 2 - dx) to f(s / 2 - dy) else num(s / 2 - dx, 4) to num(s / 2 - dy, 4)
            val (x2, y2) = if (tile == null) f(s / 2 + dx) to f(s / 2 + dy) else num(s / 2 - dx + 2 * dx * tile, 4) to num(s / 2 - dy + 2 * dy * tile, 4)
            "<linearGradient id=\"g\" gradientUnits=\"userSpaceOnUse\" x1=\"$x1\" y1=\"$y1\" x2=\"$x2\" y2=\"$y2\"$spread>\n$stops\n    </linearGradient>"
        }
        GradientKind.RADIAL -> {
            var reach = "r=\"${f(s * 0.75)}\""
            if (g.eased) {
                // As far as CSS's keywords reach; an ellipse is the circle squashed about its centre.
                val (rx, ry) = g.radii(s, s).let { (x, y) -> x.coerceAtLeast(0.01) to y.coerceAtLeast(0.01) }
                val squash = if (abs(rx - ry) < 1e-6) "" else " gradientTransform=\"translate(0 ${num(g.cy * s * (1 - ry / rx), 4)}) scale(1 ${num(ry / rx, 8)})\""
                reach = "r=\"${num(rx * (tile ?: 1.0), 4)}\"$squash$spread"
            }
            "<radialGradient id=\"g\" gradientUnits=\"userSpaceOnUse\" cx=\"${f(g.cx * s)}\" cy=\"${f(g.cy * s)}\" $reach>\n$stops\n    </radialGradient>"
        }
        GradientKind.CONIC -> return "<!-- SVG has no conic gradient. Share the PNG instead. -->\n"
    }
    return "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1080\" height=\"1080\" viewBox=\"0 0 1080 1080\">\n  <defs>\n    $def\n  </defs>\n  <rect width=\"1080\" height=\"1080\" fill=\"url(#g)\"/>\n</svg>\n"
}

/** The gradient as the code the [output] chip stands for. */
private fun gradientCode(g: CssGradient, output: String): String =
    when (output) { "tailwind" -> g.tailwind() + "\n"; "compose" -> gradientCompose(g); "svg" -> gradientSvg(g); else -> g.css() }

/** The gradient drawn into a PNG, pixel by pixel, as a browser would draw it. */
fun gradientPng(g: CssGradient, w: Int = 1080, h: Int = 1080): ByteArray {
    val b = Bitmap.createBitmap(g.render(w, h), w, h, Bitmap.Config.ARGB_8888)
    return b.png()
}

/** CSS allows any number of stops; past a dozen the bar has no room to hold them. */
private const val MAX_STOPS = 12

/** The lightest, in OKLCH, that the Scrim starting point goes: white text on it has well over 7:1. */
private const val SCRIM_LIGHTEST = 0.3

/** The stops' indices in the order they sit along the line; ties keep the order they were added in, as the engine does. */
private fun orderOf(stops: List<GradientStop>): List<Int> = stops.indices.sortedBy { stops[it].at }

/**
 * Starting points that show what a gradient can do, made from the colours already in it: a
 * plain blend, the Lab's colours, a hard edge, stripes, a glow with its midpoint pulled in, a
 * colour wheel, a fade to transparent and a scrim.
 */
private fun presets(g: CssGradient, lab: List<Colour>): List<Pair<Int, CssGradient>> {
    val cs = g.stops.sortedBy { it.at }.map { it.colour }
    val a = cs.first()
    val b = cs.lastOrNull { it != a && it.alpha > 0.99 } ?: Harmony.of(a, Rule.COMPLEMENTARY)[1]
    fun two(vararg s: Pair<Colour, Double>) = s.map { (c, at) -> GradientStop(c, at) }
    val hard = two(a to 0.0, a to 0.5, b to 0.5, b to 1.0)
    val h = a.oklch.hueOr(0.0)
    val wheel = (0..6).map { k -> GradientStop(Colour.oklch(0.72, 0.15, normHue(h + k * 60.0)).mapped(Gamut.SRGB), k / 6.0) }
    return buildList {
        add(R.string.gradient_preset_smooth to CssGradient(two(a to 0.0, b to 1.0)))
        if (lab.size >= 3) add(R.string.gradient_preset_lab to CssGradient(lab.take(MAX_STOPS).let { l -> l.mapIndexed { i, c -> GradientStop(c, i / (l.size - 1.0)) } }, space = Space.OKLAB))
        add(R.string.gradient_preset_hard to CssGradient(hard))
        add(R.string.gradient_preset_stripes to CssGradient(hard, repeating = true, repeatSize = 0.1, angle = 45.0))
        add(R.string.gradient_preset_glow to CssGradient(listOf(GradientStop(a, 0.0, hint = 0.3), GradientStop(b, 1.0)), GradientKind.RADIAL, shape = RadialShape.CIRCLE))
        add(R.string.gradient_preset_wheel to CssGradient(wheel, GradientKind.CONIC, angle = 0.0, space = Space.OKLCH))
        add(R.string.gradient_preset_fade to CssGradient(two(a to 0.0, a.copy(alpha = 0.0) to 1.0), angle = 180.0))
        // Solid at the bottom, where the words over a picture usually are, and eased at both ends
        // so no edge shows. Light text needs it dark, so a lighter colour is taken down in its own hue.
        val ok = a.oklch
        val deep = (if (ok.c1 <= SCRIM_LIGHTEST) a else Colour.oklch(SCRIM_LIGHTEST, ok.c2, ok.c3).mapped(Gamut.SRGB)).copy(alpha = 1.0)
        add(R.string.bl_preset_scrim to CssGradient(listOf(GradientStop(deep, 0.0, ease = Ease(EaseKind.IN_OUT)), GradientStop(deep.copy(alpha = 0.0), 1.0)), angle = 0.0))
    }
}

private fun iconOf(k: GradientKind): ImageVector = when (k) {
    GradientKind.LINEAR -> Icons.Outlined.Gradient
    GradientKind.RADIAL -> Icons.Outlined.RadioButtonChecked
    GradientKind.CONIC -> Icons.Outlined.DataUsage
}

/**
 * CSS gradients with every setting CSS has: linear, radial and conic, plain or repeating, any
 * number of stops with positions and midpoints, and the space the colours mix in, sRGB by
 * default as browsers do for hex colours. The spaces can be compared side by side. A gap can be
 * eased, which CSS cannot do, so the code and the picture are made from the same extra stops.
 * The preview is drawn as a browser draws it, and the samples show it on a button, a card and
 * text.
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
    // Whether the preview has the scene and its words behind a see-through gradient.
    var scene by rememberSaveable { mutableStateOf(false) }
    val saved by rememberQuery(emptyList<com.wasimaster.wmchroma.data.ChromaStore.GradientRow>()) { it.gradients() }
    val savedWord = stringResource(R.string.gradient_saved)
    val name = stringResource(R.string.tool_gradient)
    val full = stringResource(R.string.gradient_stops_full, MAX_STOPS)
    // The preview, drawn off the main thread whenever the gradient changes.
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(g) {
        image = withContext(Dispatchers.Default) {
            val w = 360; val h = (360 / 1.4).roundToInt()
            Bitmap.createBitmap(g.render(w, h), w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }
    val stopsSorted = g.stops.sortedBy { it.at }
    val seeThrough = g.stops.any { it.colour.alpha < 0.999 }
    fun setStops(s: List<GradientStop>) = update(latest.copy(stops = s))
    fun setStop(i: Int, f: (GradientStop) -> GradientStop) {
        val s = latest.stops.toMutableList()
        if (i in s.indices) { s[i] = f(s[i]); setStops(s) }
    }
    // A new stop takes the colour already there, and its share of the gap's easing, so adding one
    // changes nothing until it is moved or recoloured (an extreme custom curve can shift a little).
    fun addStop(at: Double? = null) {
        val cur = latest
        if (cur.stops.size >= MAX_STOPS) { host.say(full); return }
        val pos = at ?: run {
            val xs = cur.stops.map { it.at }.sorted()
            val k = (0 until xs.lastIndex).maxBy { xs[it + 1] - xs[it] }
            (xs[k] + xs[k + 1]) / 2
        }
        update(cur.withStop(pos))
        selected = cur.stops.size; haptics.click()
    }
    // The copy takes the stop's midpoint and easing and sits just after it, so dragging it away
    // opens a band of solid colour, and recolouring it makes a hard edge.
    fun duplicate() {
        val cur = latest
        val s = cur.stops.getOrNull(selected) ?: return
        if (cur.stops.size >= MAX_STOPS) { host.say(full); return }
        setStops(cur.stops.mapIndexed { i, st -> if (i == selected) st.copy(hint = null, ease = null) else st } + s)
        selected = cur.stops.size; haptics.click()
    }
    fun spread() {
        val cur = latest
        val o = orderOf(cur.stops)
        val s = cur.stops.toMutableList()
        o.forEachIndexed { k, i -> s[i] = s[i].copy(at = k / (o.size - 1.0)) }
        setStops(s); haptics.confirm()
    }
    // Mirrored end to end; each midpoint and easing moves to the stop now before its gap and flips within it.
    fun reverse() {
        val cur = latest
        val o = orderOf(cur.stops)
        val sorted = o.map { cur.stops[it] }
        val n = sorted.lastIndex
        setStops((0..n).map { i -> val src = sorted[n - i]; GradientStop(src.colour, 1 - src.at, if (i < n) sorted[n - i - 1].hint?.let { 1 - it } else null, if (i < n) sorted[n - i - 1].ease?.reversed() else null) })
        selected = n - o.indexOf(selected).coerceAtLeast(0); haptics.confirm()
    }
    fun removeSelected() {
        val cur = latest
        if (cur.stops.size > 2) {
            val o = orderOf(cur.stops); val rank = o.indexOf(selected)
            setStops(cur.stops.filterIndexed { i, _ -> i != selected })
            // Select the neighbour that took its place, in the list as it now is.
            val next = o.getOrNull(rank + 1) ?: o.getOrNull(rank - 1) ?: 0
            selected = if (next > selected) next - 1 else next
            haptics.confirm()
        }
    }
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
        com.wasimaster.wmchroma.ui.common.trayMenu({ g.samples(7) }, label = stringResource(R.string.gradient_to_tray)),
        MenuEntry.Item(stringResource(R.string.gradient_stops_to_lab), Icons.Outlined.Science) { lab.replaceAll(stopsSorted.map { it.colour }, host.context.getString(R.string.from_gradient)); host.say(host.context.getString(R.string.lab_set_loaded)) },
    )
    LabScaffold(name, onBack, guide = GRADIENT_GUIDE, tour = GRADIENT_TOUR, menu = menu) {
        // The gradient and its stops; with room beside them, the settings and code scroll at the side.
        val picture: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { previewMax ->
            Box(Modifier.fitHeight(previewMax, 1.4f).coachTarget("grad-preview")) {
                Preview(g, image, scene && seeThrough, onCentre = { x, y -> update(latest.copy(cx = x, cy = y)) }, onAngle = { a -> update(latest.copy(angle = a)) })
            }
            if (seeThrough) ChipRow(Modifier.padding(bottom = 4.dp)) {
                FilterChip(
                    scene, { scene = !scene; haptics.tick() }, label = { Text(stringResource(R.string.bl_scene)) },
                    leadingIcon = { Icon(if (scene) Icons.Outlined.Check else Icons.Outlined.Image, null, Modifier.size(FilterChipDefaults.IconSize)) },
                )
            }
            Column(Modifier.coachTarget("grad-stops")) {
                // Left to right in every language, as the colours on the bar are.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { StopBar(
                    g, selected, onSelect = { if (it != selected) haptics.tick(); selected = it },
                    onMove = { i, at -> setStop(i) { it.copy(at = at) } },
                    onAdd = { addStop(it) },
                    onHint = { i, h -> setStop(i) { it.copy(hint = h) } },
                    onDuplicate = { i -> selected = i; duplicate() },
                    onRemove = { i -> selected = i; removeSelected() },
                ) }
                ChipRow {
                    AssistChip({ addStop() }, { Text(stringResource(R.string.gradient_add_stop)) }, enabled = g.stops.size < MAX_STOPS,
                        leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.size(AssistChipDefaults.IconSize)) })
                    AssistChip({ spread() }, { Text(stringResource(R.string.gradient_spread)) },
                        leadingIcon = { Icon(Icons.Outlined.LinearScale, null, Modifier.size(AssistChipDefaults.IconSize)) })
                    AssistChip({ reverse() }, { Text(stringResource(R.string.gradient_reverse)) },
                        leadingIcon = { Icon(Icons.Outlined.SwapHoriz, null, Modifier.size(AssistChipDefaults.IconSize)) })
                }
                ToolNote(stringResource(R.string.gradient_stops_help))
            }
            Box(Modifier.padding(top = 8.dp).coachTarget("grad-stop")) {
                StopPanel(
                    g, selected, onSelect = { haptics.tick(); selected = it }, onChoose = { choosing = selected },
                    onChange = { setStops(it) }, onDuplicate = { duplicate() },
                    onRemove = { removeSelected() },
                )
            }
        }
        val settings: @Composable () -> Unit = {
            ToolHeading(R.string.gradient_start_from)
            val ideas = remember(g.stops, lab.set.toList()) { presets(g, lab.set.toList()) }
            ChipRow(Modifier.coachTarget("grad-presets")) {
                for ((label, p) in ideas) {
                    val cols = remember(p) { p.copy(repeating = false).samples(8).map { it.toCompose() } }
                    AssistChip(
                        { update(p); selected = 0; scene = label == R.string.bl_preset_scrim; haptics.click() }, { Text(stringResource(label)) },
                        leadingIcon = {
                            val brush = if (p.repeating) Brush.horizontalGradient(cols, tileMode = androidx.compose.ui.graphics.TileMode.Repeated, endX = 12f) else Brush.horizontalGradient(cols)
                            Box(Modifier.size(AssistChipDefaults.IconSize).clip(CircleShape).background(brush).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                        },
                    )
                }
            }
            ToolHeading(R.string.gradient_shape)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp).coachTarget("grad-kind")) {
                val kinds = listOf(GradientKind.LINEAR to R.string.gradient_linear, GradientKind.RADIAL to R.string.gradient_radial, GradientKind.CONIC to R.string.gradient_conic)
                kinds.forEachIndexed { i, (k, label) ->
                    SegmentedButton(
                        g.kind == k, { update(g.copy(kind = k)); haptics.tick() }, SegmentedButtonDefaults.itemShape(i, kinds.size),
                        icon = { Icon(iconOf(k), null, Modifier.size(SegmentedButtonDefaults.IconSize)) },
                    ) { Text(stringResource(label)) }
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
            ToolNote(stringResource(if (g.eased && g.space != Space.SRGB) R.string.bl_space_note_eased else if (g.space == Space.SRGB) R.string.gradient_space_note_srgb else R.string.gradient_space_note_other))
            ToolHeading(R.string.bl_compare_title)
            SpaceCompare(g, SPACES, Modifier.coachTarget("grad-compare")) { update(g.copy(space = it)) }
            ToolHeading(R.string.gradient_in_use)
            Box(Modifier.coachTarget("grad-samples")) { Samples(g, image) }
            ToolHeading(R.string.gradient_code)
            ChipRow(Modifier.coachTarget("grad-code")) {
                val outputs = listOf(
                    Triple("css", "CSS", BrandIcons.Css3), Triple("tailwind", "Tailwind", BrandIcons.Tailwind),
                    Triple("compose", "Compose", BrandIcons.Compose), Triple("svg", "SVG", BrandIcons.Svg),
                )
                for ((id, label, icon) in outputs) FilterChip(
                    output == id, { haptics.tick(); output = id }, label = { Text(label) },
                    leadingIcon = { Icon(icon, null, Modifier.size(FilterChipDefaults.IconSize)) },
                )
            }
            // Written off the main thread when a gap is eased: its stops take a moment to work out.
            val eased by produceState("", g, output) { value = if (g.eased) withContext(Dispatchers.Default) { gradientCode(g, output) } else "" }
            val code = if (g.eased) eased else gradientCode(g, output)
            CodeBlock(code, Modifier.padding(16.dp), onCopy = { haptics.confirm(); host.copy(code, name) })
            if (saved.isNotEmpty()) {
                ToolHeading(R.string.gradient_saved_list)
                val names = rememberNames()
                ChipRow(Modifier.selectableGroup()) {
                    for (row in saved) {
                        val gs = remember(row.json) { parseGradient(row.json) } ?: continue
                        val cols = remember(gs) { gs.copy(repeating = false).samples(16).map { it.toCompose() } }
                        // Its colours in words, rather than the hex codes it was saved under.
                        val said = remember(gs, names) { gs.stops.sortedBy { it.at }.joinToString(", ") { st -> spoken(host.prefs, st.colour, names?.nearest(st.colour)?.firstOrNull()?.name) } }
                        Box(
                            Modifier.size(width = 96.dp, height = 56.dp).clip(SquircleShape(14.dp)).background(Brush.horizontalGradient(cols))
                                .border(if (savedId == row.id) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, SquircleShape(14.dp))
                                .selectable(savedId == row.id, role = Role.RadioButton) { haptics.click(); json = gradientJson(gs); selected = 0; savedId = row.id }
                                .semantics { contentDescription = said },
                        )
                    }
                }
            }
        }
        if (com.wasimaster.wmchroma.ui.common.LocalRoom.current.split) {
            com.wasimaster.wmchroma.ui.common.SidePanes(main = {
                // The stop bar, its buttons and the stop's panel, with its easing, take ~450dp under
                // the preview; the column scrolls when they do not fit.
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val fit = (maxHeight - 450.dp).coerceAtLeast(160.dp)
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
            setStop(which) { it.copy(colour = c) }
        }
    }
    CollectedEffect("gradient-stop-") { key, c ->
        val i = key.removePrefix("gradient-stop-").toIntOrNull() ?: return@CollectedEffect
        setStop(i) { it.copy(colour = c) }
    }
}

/**
 * The gradient as a browser draws it, with a handle for what the shape lets you move: an arrow
 * to point a linear gradient, a ring for the centre of a radial or conic one. With [scene] there
 * is a landscape behind it and light text on top, as there would be with a scrim.
 */
@Composable
private fun Preview(g: CssGradient, image: ImageBitmap?, scene: Boolean, onCentre: (Double, Double) -> Unit, onAngle: (Double) -> Unit) {
    val haptics = rememberHaptics()
    // Without a finger: actions turn the arrow or move the centre, and so do the arrow keys.
    val kindWord = stringResource(when (g.kind) { GradientKind.LINEAR -> R.string.gradient_linear; GradientKind.RADIAL -> R.string.gradient_radial; GradientKind.CONIC -> R.string.gradient_conic })
    val name = pluralStringResource(R.plurals.gradient_preview_desc, g.stops.size, kindWord, g.stops.size)
    val linear = g.kind == GradientKind.LINEAR
    val state = if (linear) stringResource(R.string.gradient_angle, g.angle.roundToInt()) else stringResource(R.string.gradient_centre_at, (g.cx * 100).roundToInt(), (g.cy * 100).roundToInt())
    val turnBack = stringResource(R.string.gradient_turn_back); val turnOn = stringResource(R.string.gradient_turn_on)
    val toLeft = stringResource(R.string.gradient_centre_left); val toRight = stringResource(R.string.gradient_centre_right)
    val toUp = stringResource(R.string.gradient_centre_up); val toDown = stringResource(R.string.gradient_centre_down)
    val now by rememberUpdatedState(g)
    fun turn(by: Double) { onAngle(((now.angle + by) % 360 + 360) % 360); haptics.tick() }
    fun nudge(dx: Double, dy: Double) { onCentre((now.cx + dx).coerceIn(0.0, 1.0), (now.cy + dy).coerceIn(0.0, 1.0)); haptics.tick() }
    BoxWithConstraints(
        Modifier.padding(16.dp).fillMaxWidth().aspectRatio(1.4f).clip(SquircleShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .semantics {
                contentDescription = name
                stateDescription = state
                customActions = if (linear) listOf(
                    CustomAccessibilityAction(turnBack) { turn(-15.0); true },
                    CustomAccessibilityAction(turnOn) { turn(15.0); true },
                ) else listOf(
                    CustomAccessibilityAction(toLeft) { nudge(-0.05, 0.0); true },
                    CustomAccessibilityAction(toRight) { nudge(0.05, 0.0); true },
                    CustomAccessibilityAction(toUp) { nudge(0.0, -0.05); true },
                    CustomAccessibilityAction(toDown) { nudge(0.0, 0.05); true },
                )
            }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val step = if (e.isShiftPressed) 0.01 else 0.05
                when (e.key) {
                    Key.DirectionLeft -> if (now.kind == GradientKind.LINEAR) turn(if (e.isShiftPressed) -1.0 else -15.0) else nudge(-step, 0.0)
                    Key.DirectionRight -> if (now.kind == GradientKind.LINEAR) turn(if (e.isShiftPressed) 1.0 else 15.0) else nudge(step, 0.0)
                    Key.DirectionUp -> if (now.kind == GradientKind.LINEAR) return@onKeyEvent false else nudge(0.0, -step)
                    Key.DirectionDown -> if (now.kind == GradientKind.LINEAR) return@onKeyEvent false else nudge(0.0, step)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable(),
    ) {
        if (scene) Scenery(Modifier.fillMaxSize())
        if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        if (scene) SceneWords(g)
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }; val h = with(density) { maxHeight.toPx() }
        val latest by rememberUpdatedState(g)
        if (g.kind == GradientKind.LINEAR) {
            // The angle from the middle to the finger, CSS's way: 0 up, 90 right. It holds on the
            // eight compass points for a few degrees either side.
            fun point(p: Offset) {
                val dx = p.x - w / 2; val dy = p.y - h / 2
                if (hypot(dx, dy) < 12.dp.value * density.density) return
                val deg = (toDegrees(atan2(dx.toDouble(), -dy.toDouble())) + 360) % 360
                val near = (deg / 45).roundToInt() * 45.0
                val v = (if (abs(deg - near) < 4) near else deg.roundToInt().toDouble()) % 360
                if (v != latest.angle) { if (v % 45 == 0.0) haptics.detent(); onAngle(v) }
            }
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(w, h) { detectTapGestures { point(it) } }
                    .pointerInput(w, h) { detectDragGestures(onDragStart = { point(it) }) { change, _ -> change.consume(); point(change.position) } }
                    .drawBehind {
                        val a = toRadians(g.angle)
                        val c = Offset(w / 2, h / 2)
                        val len = minOf(w, h) * 0.3f
                        val dir = Offset(sin(a).toFloat(), -cos(a).toFloat())
                        val tip = c + dir * len
                        val back = Offset(-dir.x, -dir.y)
                        fun wing(t: Double) = Offset((back.x * cos(t) - back.y * sin(t)).toFloat(), (back.x * sin(t) + back.y * cos(t)).toFloat()) * 12.dp.toPx()
                        for ((col, width) in listOf(Color.Black.copy(alpha = 0.35f) to 5.dp.toPx(), Color.White to 3.dp.toPx())) {
                            drawLine(col, c, tip, width, StrokeCap.Round)
                            drawLine(col, tip, tip + wing(0.5), width, StrokeCap.Round)
                            drawLine(col, tip, tip + wing(-0.5), width, StrokeCap.Round)
                        }
                        drawCircle(Color.Black.copy(alpha = 0.35f), 6.dp.toPx(), c)
                        drawCircle(Color.White, 4.dp.toPx(), c)
                    },
            )
        } else {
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

/**
 * The stops along a bar, and under it a diamond between each pair for the point where the two
 * colours are mixed half and half. Drag a stop to move it, tap the bar to add one, drag a
 * diamond to move the midpoint, double-tap it to put it back in the middle. An eased gap has no
 * midpoint: its curve is drawn there instead, and is set in the stop's panel.
 */
@Composable
private fun StopBar(g: CssGradient, selected: Int, onSelect: (Int) -> Unit, onMove: (Int, Double) -> Unit, onAdd: (Double) -> Unit, onHint: (Int, Double?) -> Unit, onDuplicate: (Int) -> Unit, onRemove: (Int) -> Unit) {
    val density = LocalDensity.current
    val haptics = rememberHaptics()
    val prefs = LocalHost.current.prefs
    val selectLabel = stringResource(R.string.gradient_stop_select)
    val resetLabel = stringResource(R.string.gradient_midpoint_reset)
    val duplicateLabel = stringResource(R.string.gradient_duplicate_stop)
    val removeLabel = stringResource(R.string.gradient_remove_stop)
    val leftLabel = stringResource(R.string.move_left)
    val rightLabel = stringResource(R.string.move_right)
    val bar = remember(g) { g.copy(repeating = false).samples(48).map { it.toCompose() } }
    val order = remember(g.stops) { orderOf(g.stops) }
    val latestStops by rememberUpdatedState(g.stops)
    val latestOrder by rememberUpdatedState(order)
    val ring = MaterialTheme.colorScheme.primary
    val tick = MaterialTheme.colorScheme.outline
    fun px(d: androidx.compose.ui.unit.Dp) = with(density) { d.toPx() }
    // Stops on the bar's line (centre 22dp), midpoints in a lane of their own under it.
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 4.dp).height(80.dp)) {
        val w = with(density) { maxWidth.toPx() }
        Box(
            Modifier.padding(top = 8.dp).fillMaxWidth().height(28.dp).clip(SquircleShape(14.dp)).background(Brush.horizontalGradient(bar))
                .pointerInput(w) { detectTapGestures { p -> onAdd((p.x / w).toDouble().coerceIn(0.0, 1.0)) } },
        )
        for (k in 0 until order.lastIndex) {
            val i = order[k]
            key(i) {
                val a = g.stops[i]; val b = g.stops[order[k + 1]]
                val ease = a.ease
                // Too close together for a handle of its own: the blend is too short to shape.
                if ((b.at - a.at) * w >= px(28.dp) && ease != null) {
                    CurveGlyph(ease.curve, Modifier.offset { IntOffset(((a.at + b.at) / 2 * w - px(10.dp)).roundToInt(), px(50.dp).roundToInt()) }.size(20.dp))
                } else if ((b.at - a.at) * w >= px(28.dp)) {
                    val h = a.hint ?: 0.5
                    val at = a.at + h * (b.at - a.at)
                    val x = (at * w).toFloat()
                    val mid = remember(g, at) { g.copy(repeating = false).colourAt(at) }.shown()
                    val label = stringResource(R.string.gradient_midpoint_desc, k + 1, k + 2, (h * 100).roundToInt())
                    Box(Modifier.offset { IntOffset((x - px(1.dp)).roundToInt(), px(36.dp).roundToInt()) }.size(2.dp, 10.dp).background(tick))
                    Box(
                        Modifier.offset { IntOffset((x - px(16.dp)).roundToInt(), px(44.dp).roundToInt()) }.size(32.dp)
                            .pointerInput(i, w) {
                                var raw = 0.5
                                detectDragGestures(
                                    onDragStart = { raw = latestStops.getOrNull(i)?.hint ?: 0.5; onSelect(i); haptics.lift() },
                                    onDragEnd = { haptics.click() },
                                ) { change, d ->
                                    change.consume()
                                    val s = latestStops; val o = latestOrder
                                    val kk = o.indexOf(i)
                                    if (kk < 0 || kk >= o.lastIndex) return@detectDragGestures
                                    val span = (s[o[kk + 1]].at - s[i].at) * w
                                    if (span < 1) return@detectDragGestures
                                    raw = (raw + d.x / span).coerceIn(0.05, 0.95)
                                    // The middle holds for a little, so it is easy to put back.
                                    val v = if (abs(raw - 0.5) < 0.03) null else (raw * 100).roundToInt() / 100.0
                                    val was = s[i].hint
                                    if (v != was) { if (v == null) haptics.detent(); onHint(i, v) }
                                }
                            }
                            .pointerInput(i) { detectTapGestures(onDoubleTap = { onHint(i, null); haptics.confirm() }, onTap = { onSelect(i) }) }
                            .semantics {
                                contentDescription = label
                                onClick(selectLabel) { onSelect(i); true }
                                progressBarRangeInfo = ProgressBarRangeInfo(h.toFloat(), 0.05f..0.95f)
                                setProgress { t ->
                                    val v = ((t * 20).roundToInt() / 20.0).coerceIn(0.05, 0.95)
                                    onHint(i, v.takeIf { abs(it - 0.5) > 1e-6 }); true
                                }
                                customActions = listOf(CustomAccessibilityAction(resetLabel) { onHint(i, null); haptics.confirm(); true })
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(if (i == selected) 16.dp else 13.dp).graphicsLayer { rotationZ = 45f }
                                .shadow(2.dp, SquircleShape(3.dp)).background(if (i == selected) ring else Color.White).padding(2.dp)
                                .clip(SquircleShape(2.dp)).background(mid),
                        )
                    }
                }
            }
        }
        g.stops.forEachIndexed { i, s ->
            key(i) {
                val x = (s.at * w).toFloat()
                val on = i == selected
                val desc = stringResource(R.string.gradient_stop_desc, order.indexOf(i) + 1, order.size, spoken(prefs, s.colour, nameOf(s.colour)))
                val where = stringResource(R.string.gradient_position, (s.at * 100).roundToInt())
                // A screen reader moves the stop by its slider steps or a point at a time; so do the arrow keys.
                fun step(by: Double) { val now = latestStops.getOrNull(i) ?: return; onMove(i, ((now.at + by) * 100).roundToInt().coerceIn(0, 100) / 100.0); haptics.tick() }
                Box(
                    Modifier.offset { IntOffset((x - px(20.dp)).roundToInt(), px(2.dp).roundToInt()) }
                        .size(40.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                        .background(if (on) ring else Color.White).padding(if (on) 3.dp else 4.dp)
                        .then(if (on) Modifier.clip(CircleShape).background(Color.White).padding(2.dp) else Modifier)
                        .clip(CircleShape).background(s.colour.shown())
                        .pointerInput(i, w) {
                            detectDragGestures(onDragStart = { onSelect(i); haptics.lift() }, onDragEnd = { haptics.click() }) { change, d ->
                                change.consume()
                                val now = latestStops.getOrNull(i) ?: return@detectDragGestures
                                onMove(i, (now.at + d.x / w).coerceIn(0.0, 1.0))
                            }
                        }
                        .pointerInput(i) { detectTapGestures { onSelect(i) } }
                        .semantics {
                            contentDescription = desc
                            stateDescription = where
                            this.selected = on
                            onClick(selectLabel) { onSelect(i); true }
                            progressBarRangeInfo = ProgressBarRangeInfo(s.at.toFloat(), 0f..1f)
                            setProgress { t -> onMove(i, ((t * 100).roundToInt() / 100.0).coerceIn(0.0, 1.0)); true }
                            customActions = listOfNotNull(
                                CustomAccessibilityAction(leftLabel) { step(-0.01); true },
                                CustomAccessibilityAction(rightLabel) { step(0.01); true },
                                CustomAccessibilityAction(duplicateLabel) { onDuplicate(i); true },
                                if (g.stops.size > 2) CustomAccessibilityAction(removeLabel) { onRemove(i); true } else null,
                            )
                        }
                        .onKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                            when (e.key) {
                                Key.DirectionLeft -> step(if (e.isShiftPressed) -0.1 else -0.01)
                                Key.DirectionRight -> step(if (e.isShiftPressed) 0.1 else 0.01)
                                Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> onSelect(i)
                                else -> return@onKeyEvent false
                            }
                            true
                        }
                        .focusable(),
                )
            }
        }
    }
}

/**
 * The chosen stop: its colour (tap to change), stepping to the stops either side, where it sits,
 * its easing or midpoint to the next, and Duplicate and Remove.
 */
@Composable
private fun StopPanel(g: CssGradient, selected: Int, onSelect: (Int) -> Unit, onChoose: () -> Unit, onChange: (List<GradientStop>) -> Unit, onDuplicate: () -> Unit, onRemove: () -> Unit) {
    val s = g.stops.getOrNull(selected) ?: return
    val haptics = rememberHaptics()
    val order = orderOf(g.stops)
    val rank = order.indexOf(selected)
    val hasNext = rank in 0 until order.lastIndex
    fun set(f: (GradientStop) -> GradientStop) = onChange(g.stops.mapIndexed { i, st -> if (i == selected) f(st) else st })
    Column(Modifier.padding(horizontal = 16.dp).clip(SquircleShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(SquircleShape(12.dp)).clickable(onClickLabel = stringResource(R.string.gradient_stop_colour)) { haptics.click(); onChoose() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).clip(SquircleShape(12.dp)).background(s.colour.shown()).border(1.dp, Color.Black.copy(alpha = 0.12f), SquircleShape(12.dp)))
                Column(Modifier.padding(start = 12.dp)) {
                    Text(Formats.Hex.write(s.colour), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
                    Text(stringResource(R.string.gradient_stop_of, rank + 1, order.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(enabled = g.stops.size < MAX_STOPS, onClick = onDuplicate) { Icon(Icons.Outlined.ContentCopy, stringResource(R.string.gradient_duplicate_stop)) }
            IconButton(enabled = g.stops.size > 2, onClick = onRemove) { Icon(Icons.Outlined.Delete, stringResource(R.string.gradient_remove_stop)) }
        }
        // Each slider says its own label and value, so the label above it is left out for a screen reader.
        val position = stringResource(R.string.gradient_position, (s.at * 100).roundToInt())
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(position, Modifier.weight(1f).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
            IconButton(enabled = rank > 0, onClick = { onSelect(order[rank - 1]) }) { Icon(Icons.Outlined.ChevronLeft, stringResource(R.string.gradient_prev_stop)) }
            IconButton(enabled = hasNext, onClick = { onSelect(order[rank + 1]) }) { Icon(Icons.Outlined.ChevronRight, stringResource(R.string.gradient_next_stop)) }
        }
        val positionName = stringResource(R.string.bl_position)
        Slider(s.at.toFloat(), { v ->
            val snapped = (v * 100).roundToInt() / 100.0
            if (snapped != s.at) { if ((snapped * 100).roundToInt() % 10 == 0) haptics.detent(); set { it.copy(at = snapped) } }
        }, Modifier.semantics { contentDescription = positionName; stateDescription = position })
        if (hasNext) key(selected) { GapEase(s.ease) { e -> set { it.copy(ease = e) } } }
        if (hasNext && s.ease == null) {
            val h = s.hint ?: 0.5
            val midpoint = stringResource(R.string.gradient_midpoint, (h * 100).roundToInt())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(midpoint, Modifier.weight(1f).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
                IconButton(enabled = s.hint != null, onClick = { haptics.confirm(); set { it.copy(hint = null) } }) { Icon(Icons.Outlined.RestartAlt, stringResource(R.string.gradient_midpoint_reset)) }
            }
            val midpointName = stringResource(R.string.bl_midpoint)
            Slider(h.toFloat(), modifier = Modifier.semantics { contentDescription = midpointName; stateDescription = midpoint }, onValueChange = { v ->
                val snapped = ((v * 20).roundToInt() / 20.0).coerceIn(0.05, 0.95)
                if (abs(snapped - h) > 1e-6) haptics.detent()
                set { it.copy(hint = snapped.takeIf { x -> abs(x - 0.5) > 1e-6 }) }
            }, valueRange = 0.05f..0.95f)
        } else if (!hasNext) ToolNote(stringResource(R.string.gradient_last_stop))
    }
}

/** The settings for the chosen shape, CSS's own: angle, size and shape keywords, repeating. */
@Composable
private fun Shape(g: CssGradient, update: (CssGradient) -> Unit) {
    val haptics = rememberHaptics()
    when (g.kind) {
        GradientKind.LINEAR, GradientKind.CONIC -> {
            // The slider says the angle in degrees; left to itself it would read a percentage.
            val angle = stringResource(if (g.kind == GradientKind.LINEAR) R.string.gradient_angle else R.string.gradient_from, g.angle.roundToInt())
            Text(angle, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
            val angleName = stringResource(R.string.bl_angle)
            Slider(g.angle.toFloat(), { v -> val snapped = (v / 15f).roundToInt() * 15.0; if (snapped != g.angle) haptics.detent(); update(g.copy(angle = snapped)) }, Modifier.padding(horizontal = 16.dp).semantics { contentDescription = angleName; stateDescription = angle }, valueRange = 0f..360f)
            ToolNote(stringResource(if (g.kind == GradientKind.LINEAR) R.string.gradient_angle_note else R.string.gradient_centre_note))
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
    Row(
        Modifier.fillMaxWidth().toggleable(g.repeating, role = Role.Switch) { update(g.copy(repeating = it)); haptics.click() }
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.gradient_repeating), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.gradient_repeating_sum), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(g.repeating, onCheckedChange = null)
    }
    if (g.repeating) {
        val every = stringResource(R.string.gradient_repeat_every, (g.repeatSize * 100).roundToInt())
        Text(every, Modifier.padding(horizontal = 16.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge)
        val repeatName = stringResource(R.string.bl_repeat)
        Slider(
            g.repeatSize.toFloat(), { v -> update(g.copy(repeatSize = ((v * 20).roundToInt() / 20.0).coerceIn(0.05, 0.5))) },
            Modifier.padding(horizontal = 16.dp).semantics {
                contentDescription = repeatName
                stateDescription = every
                // A screen reader's step is smaller than the 5% the slider snaps to: always move a whole notch.
                setProgress { t ->
                    val cur = g.repeatSize
                    var next = ((t * 20).roundToInt() / 20.0).coerceIn(0.05, 0.5)
                    if (abs(next - cur) < 1e-6) next = (cur + if (t > cur) 0.05 else -0.05).coerceIn(0.05, 0.5)
                    update(g.copy(repeatSize = next)); true
                }
            },
            valueRange = 0.05f..0.5f,
        )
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
