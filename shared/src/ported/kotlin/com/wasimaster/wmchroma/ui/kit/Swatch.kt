// Copied from ui/kit/src/main/java/com/wasimaster/wmchroma/ui/kit/Swatch.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.kit

import com.wasimaster.wmchroma.engine.platform.nowMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wasimaster.wmchroma.engine.Colour
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Vision

/**
 * The gamut this window shows: Display P3 when the screen and the window are wide, sRGB
 * otherwise. Everything drawn from a [Colour] goes through [toCompose] with it.
 */
val LocalGamut = staticCompositionLocalOf { Gamut.SRGB }

/** The colour-vision preview in force, applied to every swatch. */
val LocalVision = staticCompositionLocalOf { Kind.NONE }

/** [this] as Compose draws it in [gamut]: mapped into it, then tagged with its colour space. */
fun Colour.toCompose(gamut: Gamut = Gamut.SRGB, vision: Kind = Kind.NONE): Color {
    val c = if (vision == Kind.NONE) this else Vision.simulate(this, vision)
    return if (gamut == Gamut.DISPLAY_P3 && !c.inGamut(Gamut.SRGB)) {
        val p = c.mapped(Gamut.DISPLAY_P3)
        Color(p.c1.toFloat().coerceIn(0f, 1f), p.c2.toFloat().coerceIn(0f, 1f), p.c3.toFloat().coerceIn(0f, 1f), c.alpha.toFloat().coerceIn(0f, 1f), ColorSpaces.DisplayP3)
    } else {
        Color(c.toArgb())
    }
}

/** The swatch colour for this window and preview. */
@Composable
fun Colour.shown(): Color = toCompose(LocalGamut.current, LocalVision.current)

/** A checkerboard under translucent colour, so alpha can be seen. */
fun DrawScope.checker(a: Color, b: Color, cell: Float) {
    drawRect(a)
    val cols = (size.width / cell).toInt() + 1
    val rows = (size.height / cell).toInt() + 1
    clipRect {
        for (y in 0 until rows) for (x in 0 until cols) {
            if ((x + y) % 2 == 1) drawRect(b, Offset(x * cell, y * cell), Size(cell, cell))
        }
    }
}

/**
 * Where the swatch last pressed sat, so a sheet opening on its colour can fly it up from there.
 * The window's root reports every press ([press]), in its own coordinates, before any swatch
 * sees it; the swatch under the finger then says where it is. A press the root did not see
 * (inside a dialog) is left out.
 *
 * While a sheet holds the colour, the swatch it came from is [lift]ed: hidden where it was, so
 * the one in flight is the only one, and shown again once it has flown home ([land]).
 */
class FlightOrigin {
    private var downAt = -1L
    private var bounds: Rect? = null
    private var label: FlightLabel? = null
    private var name: FlightLabel? = null
    private var shape: Shape? = null
    private var spot: FlightSpot? = null
    private var argb = 0
    private var at = 0L
    private var lifted: FlightSpot? = null

    /** The root's layout, which [press] positions are in; set by the root, needed by [FlightSpot]. */
    var root: LayoutCoordinates? = null

    /** A finger went down at [position] in the root's coordinates, at [uptime]. */
    @Suppress("UNUSED_PARAMETER")
    fun press(uptime: Long, position: Offset) { downAt = uptime }

    internal fun spot(uptime: Long, spot: FlightSpot, colour: Int) {
        if (uptime != downAt) return
        val r = root?.takeIf { it.isAttached } ?: return
        val s = spot.swatch?.takeIf { it.isAttached } ?: return
        bounds = r.localBoundingBoxOf(s, clipBounds = false)
        label = spot.hex.seenFrom(r)
        name = spot.name.seenFrom(r)
        shape = spot.shape
        this.spot = spot
        argb = colour
        at = nowMillis()
    }

    /** What was pressed on [colour] within [withinMs] before [now], once: taking it clears it. */
    fun take(colour: Int, now: Long, withinMs: Long = 5000): Departure? {
        val b = bounds ?: return null
        val l = label
        val n = name
        val s = spot
        bounds = null
        label = null
        name = null
        spot = null
        return if (colour == argb && now - at <= withinMs) Departure(b, l, n, shape, s) else null
    }

    /** Hides where [d] set off from, its hex too when [label] and its name when [name]: the sheet shows them now. */
    fun lift(d: Departure, label: Boolean, name: Boolean) {
        land()
        val s = d.spot ?: return
        s.away = true
        s.hex.away = label
        s.name.away = name
        lifted = s
    }

    /** Shows again whatever was lifted. */
    fun land() {
        lifted?.let { it.away = false; it.hex.away = false; it.name.away = false }
        lifted = null
    }
}

/**
 * Where a pressed colour set off from: its [swatch], the hex ([label]) and the [name] with it
 * when they were marked, and the [shape] it was drawn in when it said one (null: a swatch's own
 * squircle).
 */
data class Departure(val swatch: Rect, val label: FlightLabel?, val name: FlightLabel?, val shape: Shape? = null, internal val spot: FlightSpot? = null)

/** A line of text that can fly with its swatch: where it sat, what it said and in what [ink]. */
data class FlightLabel(val bounds: Rect, val words: String, val ink: Color)

/**
 * One colour's flight parts where the press, the colour and its text are not one [Swatch]: a
 * band or tile painted in the colour, or a row whose swatch is only a part of what a finger hits.
 * Mark the coloured shape with [flightSwatch], its hex with [flightLabel], its name with
 * [flightName] and the area a press lands in with [flightPress]; a sheet opening on that colour
 * then flies them all from there.
 */
@Stable
class FlightSpot {
    internal var swatch: LayoutCoordinates? = null
    internal val hex = FlightText()
    internal val name = FlightText()
    internal var shape: Shape? = null

    /** While a sheet holds this colour, the swatch is not drawn here. */
    internal var away by mutableStateOf(false)
}

/** One of a spot's lines of text. While a sheet holds it ([away]), it is not drawn here. */
internal class FlightText {
    var at: LayoutCoordinates? = null
    var words = ""
    var ink = Color.Unspecified
    var away by mutableStateOf(false)

    /** This line where [root] sees it, or null when the spot has none in view. */
    fun seenFrom(root: LayoutCoordinates): FlightLabel? =
        at?.takeIf { it.isAttached }?.let { FlightLabel(root.localBoundingBoxOf(it, clipBounds = false), words, ink) }
}

@Composable
fun rememberFlightSpot(): FlightSpot = remember { FlightSpot() }

/**
 * The shape that flies, as a block of its colour with [corner]s (null: a swatch's own squircle),
 * drawn at the person's corner size as the app's own squircles are.
 */
fun Modifier.flightSwatch(spot: FlightSpot, corner: Dp? = null): Modifier = flightSwatch(spot, corner?.let { SquircleShape(it) })

/**
 * The shape that flies, in the [shape] it is drawn in here (null: a swatch's own squircle).
 * Hidden, with everything drawn inside it, while a sheet holds its colour.
 */
fun Modifier.flightSwatch(spot: FlightSpot, shape: Shape?): Modifier =
    onPlaced { spot.swatch = it; spot.shape = shape }
        .drawWithContent { if (!spot.away) drawContent() }

/** The hex that flies with it: [words] as it shows, in [ink]. It flies only when the sheet's own reads the same. */
fun Modifier.flightLabel(spot: FlightSpot, words: String, ink: Color): Modifier = flightText(spot.hex, words, ink)

/** The colour's name, which flies with it as its hex does: only when the sheet's own reads the same. */
fun Modifier.flightName(spot: FlightSpot, words: String, ink: Color): Modifier = flightText(spot.name, words, ink)

private fun Modifier.flightText(text: FlightText, words: String, ink: Color): Modifier {
    // Kept at once, not when it is next placed: new words the same size may not be placed again.
    text.words = words
    text.ink = ink
    return onPlaced { text.at = it }.drawWithContent { if (!text.away) drawContent() }
}

/** Where a press on [colour] counts as a press on [spot]: watched, never taken. */
fun Modifier.flightPress(spot: FlightSpot, colour: Colour): Modifier = composed {
    val origin = LocalFlightOrigin.current ?: return@composed this
    val current by rememberUpdatedState(colour)
    pointerInput(origin, spot) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                val d = e.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: continue
                origin.spot(d.uptimeMillis, spot, current.toArgb())
            }
        }
    }
}

/** The window's [FlightOrigin], or null where nothing flies (a widget, a test without a root). */
val LocalFlightOrigin = staticCompositionLocalOf<FlightOrigin?> { null }

/**
 * A colour, drawn true to the screen, over a checkerboard when it is translucent. [label] is
 * what TalkBack reads. Given a [spot], it is that spot's swatch, and a press on it flies its label
 * too. [flightShape] is the shape a flight from it sets off as, when that is not [shape]: one of
 * a pair clipped as one, say, which is rounded only on the pair's outer side.
 */
@Composable
fun Swatch(colour: Colour, modifier: Modifier = Modifier, shape: Shape = SquircleShape(12.dp), label: String? = null, spot: FlightSpot? = null, flightShape: Shape? = null) {
    val fill = colour.shown()
    val cc = LocalChromaColors.current
    val origin = LocalFlightOrigin.current
    val own = remember { FlightSpot() }
    val at = spot ?: own
    // Watches presses without taking them, so whatever the caller does with a tap still happens.
    val watch = if (origin == null) Modifier else Modifier.flightSwatch(at, flightShape ?: shape).flightPress(at, colour)
    Box(modifier.then(watch).clip(shape).then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)) {
        Canvas(Modifier.matchParentSize()) {
            if (colour.alpha < 0.999) checker(cc.checkerA, cc.checkerB, 6.dp.toPx())
            drawRect(fill)
        }
    }
}
