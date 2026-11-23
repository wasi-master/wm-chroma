package com.wasimaster.wmchroma.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * A colour, drawn true to the screen, over a checkerboard when it is translucent. [label] is
 * what TalkBack reads.
 */
@Composable
fun Swatch(colour: Colour, modifier: Modifier = Modifier, shape: Shape = SquircleShape(12.dp), label: String? = null) {
    val fill = colour.shown()
    val cc = LocalChromaColors.current
    Box(modifier.clip(shape).then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)) {
        Canvas(Modifier.matchParentSize()) {
            if (colour.alpha < 0.999) checker(cc.checkerA, cc.checkerB, 6.dp.toPx())
            drawRect(fill)
        }
    }
}
