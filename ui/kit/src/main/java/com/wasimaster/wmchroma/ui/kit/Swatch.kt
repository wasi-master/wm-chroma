package com.wasimaster.wmchroma.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
 * sees it; the swatch under the finger then knows where the press fell inside it, and so where
 * it is itself. A press the root did not see (inside a dialog) is left out.
 */
class FlightOrigin {
    private var downAt = -1L
    private var down = Offset.Zero
    private var bounds: Rect? = null
    private var argb = 0
    private var at = 0L

    /** A finger went down at [position] in the root's coordinates, at [uptime]. */
    fun press(uptime: Long, position: Offset) { downAt = uptime; down = position }

    internal fun swatch(uptime: Long, local: Offset, width: Int, height: Int, colour: Int) {
        if (uptime != downAt) return
        bounds = Rect(down - local, Size(width.toFloat(), height.toFloat()))
        argb = colour
        at = uptime
    }

    /** The bounds of the swatch of [colour] pressed within [withinMs] before [now], once: taking them clears them. */
    fun take(colour: Int, now: Long, withinMs: Long = 5000): Rect? {
        val b = bounds ?: return null
        bounds = null
        return if (colour == argb && now - at <= withinMs) b else null
    }
}

/** The window's [FlightOrigin], or null where nothing flies (a widget, a test without a root). */
val LocalFlightOrigin = staticCompositionLocalOf<FlightOrigin?> { null }

/**
 * A colour, drawn true to the screen, over a checkerboard when it is translucent. [label] is
 * what TalkBack reads.
 */
@Composable
fun Swatch(colour: Colour, modifier: Modifier = Modifier, shape: Shape = SquircleShape(12.dp), label: String? = null) {
    val fill = colour.shown()
    val cc = LocalChromaColors.current
    val origin = LocalFlightOrigin.current
    val current by rememberUpdatedState(colour)
    // Watches presses without taking them, so whatever the caller does with a tap still happens.
    val watch = if (origin == null) Modifier else Modifier.pointerInput(origin) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                val d = e.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: continue
                origin.swatch(d.uptimeMillis, d.position, size.width, size.height, current.toArgb())
            }
        }
    }
    Box(modifier.then(watch).clip(shape).then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)) {
        Canvas(Modifier.matchParentSize()) {
            if (colour.alpha < 0.999) checker(cc.checkerA, cc.checkerB, 6.dp.toPx())
            drawRect(fill)
        }
    }
}
