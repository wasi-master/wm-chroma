// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/GradientScreen.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import com.wasimaster.wmchroma.engine.platform.fixed
import com.wasimaster.wmchroma.engine.platform.hexDigits
import com.wasimaster.wmchroma.engine.platform.toRadians
import com.wasimaster.wmchroma.compat.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.wasimaster.wmchroma.compat.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.format.Formats
import com.wasimaster.wmchroma.engine.format.num
import com.wasimaster.wmchroma.engine.hueOr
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
import com.wasimaster.wmchroma.engine.normHue
import com.wasimaster.wmchroma.formats.Backup
import com.wasimaster.wmchroma.formats.Json
import com.wasimaster.wmchroma.ui.LocalHost
import com.wasimaster.wmchroma.ui.common.Centred
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.common.MenuEntry
import com.wasimaster.wmchroma.ui.common.coachTarget
import com.wasimaster.wmchroma.ui.common.rememberQuery
import com.wasimaster.wmchroma.ui.common.trayMenu
import com.wasimaster.wmchroma.ui.files.OutFile
import com.wasimaster.wmchroma.ui.files.shareFile
import com.wasimaster.wmchroma.ui.kit.Corners
import com.wasimaster.wmchroma.ui.kit.LocalMotion
import com.wasimaster.wmchroma.ui.kit.SquircleShape
import com.wasimaster.wmchroma.ui.kit.rememberHaptics
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Check
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Code
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.DataUsage
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Gradient
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Image
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Preview
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.RadioButtonChecked
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Save
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Science
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

/** The gradient as the code the [output] tab stands for. */
internal fun gradientCode(g: CssGradient, output: String): String =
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

/** The sheets the editor's rows and buttons open, one at a time. */
private enum class GradientSheet { STOPS, SHAPE, BLENDING, EASING, START, CODE }

/** What was being edited when Start from was opened, for its first tile to bring back. */
private class Earlier(val json: String, val selected: Int, val scene: Boolean, val savedId: Long?)

private val EarlierSaver = listSaver<Earlier?, Any?>(
    save = { e -> if (e == null) emptyList() else listOf(e.json, e.selected, e.scene, e.savedId) },
    restore = { kept -> Earlier(kept[0] as String, kept[1] as Int, kept[2] as Boolean, kept[3] as Long?) },
)

/**
 * CSS gradients with every setting CSS has: linear, radial and conic, plain or repeating, any
 * number of stops with positions and midpoints, and the space the colours mix in, sRGB by
 * default as browsers do for hex colours. The spaces can be compared side by side. A gap can be
 * eased, which CSS cannot do, so the code and the picture are made from the same extra stops.
 *
 * The picture and its stops stay on the stage, drawn as a browser draws them, or tried on a
 * button, a card and text. Under them are the chosen stop and the kind of gradient; everything
 * else is a row that opens a sheet, where the picture or the stops show each change as it is made.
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
    var saving by remember { mutableStateOf(false) }
    var output by rememberSaveable { mutableStateOf("css") }
    // Whether the preview has the scene and its words behind a see-through gradient.
    var scene by rememberSaveable { mutableStateOf(false) }
    // Whether the stage shows the gradient tried on, in place of the preview.
    var tried by rememberSaveable { mutableStateOf(false) }
    // The name of the sheet that is open, or null.
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var earlier by rememberSaveable(stateSaver = EarlierSaver) { mutableStateOf<Earlier?>(null) }
    var startPicked by rememberSaveable { mutableIntStateOf(0) }
    // How the spaces are compared, kept while their sheet is closed.
    var compareSteps by rememberSaveable { mutableIntStateOf(SMOOTH_STRIP) }
    var compareExample by rememberSaveable { mutableStateOf(false) }
    val saved by rememberQuery(emptyList<ChromaStore.GradientRow>()) { it.gradients() }
    val savedWord = stringResource(R.string.gradient_saved)
    val name = stringResource(R.string.tool_gradient)
    val full = stringResource(R.string.gradient_stops_full, MAX_STOPS)
    val canAdd = g.stops.size < MAX_STOPS
    val seeThrough = g.stops.any { it.colour.alpha < 0.999 }
    val over = scene && seeThrough
    fun setStops(s: List<GradientStop>) = update(latest.copy(stops = s))
    fun setStop(i: Int, f: (GradientStop) -> GradientStop) {
        val s = latest.stops.toMutableList()
        if (i in s.indices) { s[i] = f(s[i]); setStops(s) }
    }
    // A new stop takes the colour already there, and its share of the gap's easing, so adding one
    // changes nothing until it is moved or recoloured (an extreme custom curve can shift a little).
    fun addStop(at: Double? = null) {
        val cur = latest
        if (cur.stops.size >= MAX_STOPS) { haptics.reject(); host.say(full); return }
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
        if (cur.stops.size >= MAX_STOPS) { haptics.reject(); host.say(full); return }
        setStops(cur.stops.mapIndexed { i, st -> if (i == selected) st.copy(hint = null, ease = null) else st } + s)
        selected = cur.stops.size; haptics.click()
    }
    fun spread() {
        val cur = latest
        val o = stopOrder(cur.stops)
        val s = cur.stops.toMutableList()
        o.forEachIndexed { k, i -> s[i] = s[i].copy(at = k / (o.size - 1.0)) }
        setStops(s); haptics.confirm()
    }
    // Mirrored end to end; each midpoint and easing moves to the stop now before its gap and flips within it.
    fun reverse() {
        val cur = latest
        val o = stopOrder(cur.stops)
        val sorted = o.map { cur.stops[it] }
        val n = sorted.lastIndex
        setStops((0..n).map { i -> val src = sorted[n - i]; GradientStop(src.colour, 1 - src.at, if (i < n) sorted[n - i - 1].hint?.let { 1 - it } else null, if (i < n) sorted[n - i - 1].ease?.reversed() else null) })
        selected = n - o.indexOf(selected).coerceAtLeast(0); haptics.confirm()
    }
    fun removeSelected() {
        val cur = latest
        if (cur.stops.size > 2) {
            val o = stopOrder(cur.stops); val rank = o.indexOf(selected)
            setStops(cur.stops.filterIndexed { i, _ -> i != selected })
            // Select the neighbour that took its place, in the list as it now is.
            val next = o.getOrNull(rank + 1) ?: o.getOrNull(rank - 1) ?: 0
            selected = if (next > selected) next - 1 else next
            haptics.confirm()
        }
    }
    fun select(i: Int) { if (i != selected) haptics.tick(); selected = i }
    fun save() {
        // A second tap before the first is stored would save the gradient twice.
        if (saving) return
        saving = true
        val id = savedId
        val label = g.stops.joinToString(" → ") { Formats.Hex.write(it.colour) }.take(60)
        val text = gradientJson(g)
        host.write { try { savedId = host.store.saveGradient(id, label, text) } finally { saving = false } }
        haptics.confirm(); host.say(savedWord)
    }
    fun sharePng() {
        scope.launch {
            val png = withContext(Dispatchers.Default) { gradientPng(g) }
            shareFile(context, OutFile("gradient.png", "image/png", png), name)
        }
    }
    fun open(next: GradientSheet) { haptics.click(); sheet = next.name }
    val menu = listOf(
        MenuEntry.Item(stringResource(R.string.gradient_png), Icons.Outlined.Image) { sharePng() },
        MenuEntry.Divider,
        trayMenu({ g.samples(7) }, label = stringResource(R.string.gradient_to_tray)),
        MenuEntry.Item(stringResource(R.string.gradient_stops_to_lab), Icons.Outlined.Science) {
            lab.replaceAll(g.stops.sortedBy { it.at }.map { it.colour }, host.context.getString(R.string.from_gradient))
            host.say(host.context.getString(R.string.lab_set_loaded))
        },
    )
    // On the stage, and over the sheets about stops, which cover it.
    val bar: @Composable () -> Unit = {
        StopBar(
            g, selected, onSelect = { select(it) },
            onMove = { i, at -> setStop(i) { it.copy(at = at) } },
            onAdd = { addStop(it) },
            onHint = { i, h -> setStop(i) { it.copy(hint = h) } },
            onDuplicate = { i -> selected = i; duplicate() },
            onRemove = { i -> selected = i; removeSelected() },
        )
    }
    val preview: @Composable (Modifier) -> Unit = { sizing ->
        GradientPreview(g, over, sizing, onCentre = { x, y -> update(latest.copy(cx = x, cy = y)) }, onAngle = { a -> update(latest.copy(angle = a)) })
    }
    LabScaffold(name, onBack, guide = GRADIENT_GUIDE, tour = GRADIENT_TOUR, menu = menu) {
        EditorStage(
            stage = { sizing ->
                Column(sizing) {
                    Crossfade(tried, Modifier.weight(1f).fillMaxWidth().coachTarget("grad-preview"), LocalMotion.current.fadeIn(), label = "stage") { on ->
                        if (on) GradientSamples(g, Modifier.fillMaxSize())
                        else preview(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp))
                    }
                    Box(Modifier.coachTarget("grad-stops")) { bar() }
                }
            },
            actions = {
                val room = LocalRoom.current
                val scale = LocalDensity.current.fontScale
                // The filled button keeps its name; the others have theirs where it fits.
                val foot = if (room.beside) room.side else minOf(room.width, 720.dp)
                Button(onClick = { open(GradientSheet.CODE) }, Modifier.weight(1f).coachTarget("grad-code"), shape = Corners.pill) {
                    Icon(Icons.Outlined.Code, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.gradient_code), Modifier.padding(start = 6.dp))
                }
                FootButton(
                    // Ticked while it is on.
                    if (tried) Icons.Outlined.Check else Icons.Outlined.Preview, stringResource(R.string.bl_try_on), named = foot >= 260.dp + 100.dp * scale,
                    Modifier.coachTarget("grad-samples").semantics { toggleableState = ToggleableState(tried) },
                ) { haptics.tick(); tried = !tried }
                FootButton(Icons.Outlined.Save, stringResource(R.string.save), named = foot >= 280.dp + 135.dp * scale, Modifier) { save() }
            },
        ) {
            StopRow(
                g, selected, canAdd, Modifier.coachTarget("grad-stop"),
                onColour = { haptics.click(); choosing = selected }, onOpen = { open(GradientSheet.STOPS) },
                onAdd = { addStop() }, onRemove = { removeSelected() },
            )
            KindButtons(g.kind) { if (it != g.kind) { haptics.tick(); update(g.copy(kind = it)) } }
            // Turning it on leaves the samples, which have no scene, so it can be seen.
            if (seeThrough) GradientSwitch(stringResource(R.string.bl_scene), scene) { haptics.tick(); scene = it; if (it) tried = false }
            OptionRow(stringResource(R.string.gradient_shape), shapeWords(g), Modifier.coachTarget("grad-shape")) { open(GradientSheet.SHAPE) }
            OptionRow(
                stringResource(R.string.bl_blending),
                if (g.space.hueIndex < 0) spaceName(g.space) else spaceName(g.space) + " · " + stringResource(huePathName(g.path)),
                Modifier.coachTarget("grad-space"),
            ) { open(GradientSheet.BLENDING) }
            OptionRow(stringResource(R.string.bl_easing), easeWords(g, selected)) { open(GradientSheet.EASING) }
            OptionRow(stringResource(R.string.gradient_start_from), stringResource(R.string.bl_start_sum), Modifier.coachTarget("grad-presets")) {
                earlier = Earlier(json, selected, scene, savedId)
                startPicked = 0
                open(GradientSheet.START)
            }
        }
    }
    val close = { sheet = null }
    // The picture over a sheet, out of the way where there is little height.
    val above = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth().height(if (LocalRoom.current.height < 600.dp) 72.dp else 120.dp)
    val picture: @Composable () -> Unit = { GradientPicture(g, above.clip(SquircleShape(20.dp)), over) }
    when (GradientSheet.entries.firstOrNull { it.name == sheet }) {
        GradientSheet.STOPS -> OptionSheet(stringResource(R.string.bl_stops), close, preview = bar) {
            StopOptions(
                g, selected, canAdd, onSelect = { select(it) }, onMove = { i, at -> setStop(i) { it.copy(at = at) } },
                onDuplicate = { duplicate() }, onSpread = { spread() }, onReverse = { reverse() },
            )
        }
        GradientSheet.SHAPE -> OptionSheet(stringResource(R.string.gradient_shape), close, preview = { preview(above) }) { ShapeOptions(g) { update(it) } }
        GradientSheet.BLENDING -> OptionSheet(stringResource(R.string.bl_blending), close, preview = picture) {
            SpaceCompare(
                g, SPACES, compareSteps, compareExample, onCount = { compareSteps = it }, onExample = { compareExample = it },
                onPath = { update(g.copy(path = it)) }, onPick = { update(g.copy(space = it)) },
            )
        }
        GradientSheet.EASING -> OptionSheet(stringResource(R.string.bl_easing), close, preview = bar) {
            EaseOptions(g, selected, canAdd, onSelect = { select(it) }, onStop = { i, f -> setStop(i, f) })
        }
        GradientSheet.START -> OptionSheet(stringResource(R.string.gradient_start_from), close, preview = picture) {
            val was = earlier ?: Earlier(json, selected, scene, savedId)
            val before = remember(was.json) { parseGradient(was.json) ?: first }
            // Made from the gradient there was, so going through them does not wear its colours away.
            val ideas = remember(before, lab.set.toList()) { presets(before, lab.set.toList()) }
            StartOptions(
                before, ideas, saved, savedId, startPicked, onPicked = { startPicked = it },
                onBefore = { json = was.json; selected = was.selected; scene = was.scene; savedId = was.savedId },
                onIdea = { label, p ->
                    update(p); selected = 0
                    scene = label == R.string.bl_preset_scrim
                    if (scene) tried = false
                },
                onSaved = { id, gs -> update(gs); selected = 0; savedId = id },
            )
        }
        GradientSheet.CODE -> OptionSheet(stringResource(R.string.gradient_code), close) {
            CodeOptions(g, output, onOutput = { output = it }, onPng = { sharePng() })
        }
        null -> {}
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
 * [ToolStage], except that upright the stage keeps its place in a shorter window and with large
 * text too. What is on it is dragged, which would fight a scroll, and a stop has to stay in
 * sight while it is edited. Only a window too short for anything else scrolls it.
 */
@Composable
private fun EditorStage(stage: @Composable (Modifier) -> Unit, actions: @Composable RowScope.() -> Unit, controls: @Composable ColumnScope.() -> Unit) {
    val room = LocalRoom.current
    if (room.apart || room.height < (if (LocalDensity.current.fontScale < 1.3f) 400.dp else 520.dp)) {
        ToolStage(stage, actions = actions, controls = controls)
        return
    }
    // Clear of the navigation bar, which a tool's screen reaches under.
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        stage(Modifier.fillMaxWidth().height((room.height * room.stageShare(0.38f)).coerceAtLeast(168.dp)))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
            Centred(max = 720.dp) { Column(Modifier.fillMaxWidth(), content = controls) }
        }
        Centred(max = 720.dp) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions,
            )
        }
    }
}

/** A button beside the filled one: its icon, and its name where there is room. A screen reader is always told the name. */
@Composable
private fun FootButton(icon: ImageVector, name: String, named: Boolean, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick, modifier, shape = Corners.pill,
        contentPadding = if (named) ButtonDefaults.ContentPadding else PaddingValues(horizontal = 12.dp),
    ) {
        Icon(icon, if (named) null else name, Modifier.size(18.dp))
        if (named) Text(name, Modifier.padding(start = 6.dp))
    }
}

/** Linear, radial or conic. Large text leaves no room for the icons, so the one in force is also bold. */
@Composable
private fun KindButtons(kind: GradientKind, onPick: (GradientKind) -> Unit) {
    val icons = LocalDensity.current.fontScale < 1.3f
    val kinds = GradientKind.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).coachTarget("grad-kind")) {
        kinds.forEachIndexed { i, k ->
            val on = k == kind
            SegmentedButton(
                on, { onPick(k) }, SegmentedButtonDefaults.itemShape(i, kinds.size),
                icon = { if (icons) Icon(if (on) Icons.Outlined.Check else iconOf(k), null, Modifier.size(SegmentedButtonDefaults.IconSize)) },
            ) { Text(stringResource(gradientKindName(k)), fontWeight = if (on) FontWeight.Bold else null, maxLines = 1) }
        }
    }
}
