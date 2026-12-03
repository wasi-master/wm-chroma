// Copied from app/src/main/java/com/wasimaster/wmchroma/ui/lab/ChartSamples.kt by shared/tools/port_ui.py. Do not edit.
package com.wasimaster.wmchroma.ui.lab

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import com.wasimaster.wmchroma.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmchroma.R
import com.wasimaster.wmchroma.ui.common.LocalRoom
import com.wasimaster.wmchroma.ui.kit.contentOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.BarChart
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.GridOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Timeline
import kotlin.math.abs
import kotlin.math.exp

/** What a chart's colours stand for, which decides the sample data they are drawn on. */
internal enum class ChartLook { ORDERED, TWO_SIDED, CATEGORIES }

/** The kinds of chart the colours are shown on. */
internal enum class ChartType(val label: Int) {
    BARS(R.string.chart_bars),
    LINES(R.string.chart_lines),
    HEATMAP(R.string.chart_heatmap),
}

internal val ChartType.icon: ImageVector
    get() = when (this) {
        ChartType.BARS -> Icons.Outlined.BarChart
        ChartType.LINES -> Icons.Outlined.Timeline
        ChartType.HEATMAP -> Icons.Outlined.GridOn
    }

/**
 * The chart each look opens on. A ramp is mostly used to fill areas. Bars show the two sides go
 * opposite ways, and give each category a block of its colour.
 */
internal val ChartLook.opensOn: ChartType
    get() = if (this == ChartLook.ORDERED) ChartType.HEATMAP else ChartType.BARS

/** How tall each category's bar is, uneven so neighbours differ in more than colour. */
private val BAR_HEIGHTS = floatArrayOf(0.72f, 0.5f, 0.9f, 0.62f, 0.8f, 0.42f, 0.68f, 0.95f, 0.55f, 0.76f, 0.47f, 0.86f)

private const val HEAT_COLUMNS = 8
private const val HEAT_ROWS = 5

/**
 * Each heatmap cell's place from the lowest value to the highest. The values dip on one side and
 * rise on the other, and ranking them gives every colour about as many cells as the next.
 */
private val HEAT_RANKS: IntArray = run {
    fun hill(c: Int, r: Int, atC: Double, atR: Double) = exp(-((c - atC) * (c - atC) + (r - atR) * (r - atR)) / 7)
    val values = DoubleArray(HEAT_COLUMNS * HEAT_ROWS) { k ->
        val c = k % HEAT_COLUMNS; val r = k / HEAT_COLUMNS
        hill(c, r, 5.6, 1.2) - hill(c, r, 1.3, 3.1)
    }
    val ranks = IntArray(values.size)
    values.indices.sortedBy { values[it] }.forEachIndexed { rank, k -> ranks[k] = rank }
    ranks
}

/**
 * [fills] as a chart of sample data, its lines in [ink], for a [dark] ground or a light one. With
 * [numbers], each colour's place is on its bar, line and cells. The lines of categories also
 * differ in their markers and dashes. The colours are read only as it draws, so one on its way
 * to its new value does not lay the chart out again.
 */
@Composable
internal fun SampleChart(type: ChartType, fills: List<State<Color>>, look: ChartLook, dark: Boolean, ink: Color, numbers: Boolean, modifier: Modifier) {
    val said = stringResource(R.string.chart_sample_said, stringResource(type.label), stringResource(if (dark) R.string.chart_on_dark else R.string.chart_on_light), fills.size)
    val textSize = if (LocalRoom.current.wide) 14.sp else 11.sp
    // The numbers are marks in a picture, sized to its bars and cells, so they do not grow with
    // the text around it. The colours under it say the same at any size.
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
        val measurer = rememberTextMeasurer()
        val labels = remember(measurer, fills.size, numbers, textSize) {
            PlaceNumbers(if (numbers) List(fills.size) { measurer.measure("${it + 1}", TextStyle(fontSize = textSize, fontWeight = FontWeight.Bold)) } else emptyList())
        }
        Canvas(modifier.clearAndSetSemantics { contentDescription = said }) {
            val colours = fills.map { it.value }
            when (type) {
                ChartType.BARS -> bars(colours, look, ink, labels)
                ChartType.LINES -> lines(colours, look, ink, labels)
                ChartType.HEATMAP -> heatmap(colours, look, labels)
            }
        }
    }
}

/** The numbers on a chart, ready to draw: none when they are hidden. */
private class PlaceNumbers(private val texts: List<TextLayoutResult>) {
    val wide = texts.maxOfOrNull { it.size.width } ?: 0
    val tall = texts.maxOfOrNull { it.size.height } ?: 0

    /** Draws the number of colour [i] centred on [at]. */
    fun draw(scope: DrawScope, i: Int, at: Offset, ink: Color) {
        val text = texts.getOrNull(i) ?: return
        scope.drawText(text, color = ink, topLeft = Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f))
    }
}

/** [x] from the edge reading starts at. */
private fun DrawScope.fromStart(x: Float): Float = if (layoutDirection == LayoutDirection.Rtl) size.width - x else x

/** Faint lines across the plot, which is [tall], to read values by. */
private fun DrawScope.guides(tall: Float, ink: Color) {
    for (k in 0..3) drawLine(ink.copy(alpha = 0.12f), Offset(0f, tall * k / 4), Offset(size.width, tall * k / 4), 1.dp.toPx())
}

/** A bar for each colour: rising for amounts, up and down from a line in the middle for two sides. */
private fun DrawScope.bars(colours: List<Color>, look: ChartLook, ink: Color, labels: PlaceNumbers) {
    val n = colours.size
    val foot = if (labels.tall > 0) labels.tall + 4.dp.toPx() else 0f
    val plot = size.height - foot
    val slot = size.width / n
    val wide = slot * 0.74f
    val zero = if (look == ChartLook.TWO_SIDED) plot / 2 else plot
    guides(plot, ink)
    colours.forEachIndexed { i, c ->
        val centre = fromStart((i + 0.5f) * slot)
        val value = when (look) {
            ChartLook.ORDERED -> 0.25f + 0.75f * i / (n - 1)
            ChartLook.TWO_SIDED -> 2f * i / (n - 1) - 1
            ChartLook.CATEGORIES -> BAR_HEIGHTS[i % BAR_HEIGHTS.size]
        }
        // The middle bar of two sides is nothing tall, so it keeps enough height to be seen.
        val tall = maxOf(abs(value) * zero, 3.dp.toPx())
        val top = when {
            value == 0f -> zero - tall / 2
            value < 0f -> zero
            else -> zero - tall
        }
        drawRect(c, Offset(centre - wide / 2, top), Size(wide, tall))
        labels.draw(this, i, Offset(centre, size.height - labels.tall / 2f), ink)
    }
    drawLine(ink.copy(alpha = 0.5f), Offset(0f, zero), Offset(size.width, zero), 1.dp.toPx())
}

/** A line for each colour. Ramps fan out, and categories cross over, so each is seen against the others. */
private fun DrawScope.lines(colours: List<Color>, look: ChartLook, ink: Color, labels: PlaceNumbers) {
    val n = colours.size
    val points = 6
    val inset = 6.dp.toPx()
    val plot = size.height - inset * 2
    // The numbers stand at the ends of the lines, in two columns when one would run them together.
    val columns = if (labels.tall * 0.8f > plot / (n - 1)) 2 else 1
    val column = if (labels.wide > 0) labels.wide + 4.dp.toPx() else 0f
    val end = size.width - columns * column - inset
    guides(size.height, ink)
    drawLine(ink.copy(alpha = 0.25f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    colours.forEachIndexed { i, c ->
        val to = i / (n - 1f)
        val from = when (look) {
            ChartLook.ORDERED -> 0.1f * to
            ChartLook.TWO_SIDED -> 0.5f
            // Every other line starts from the far side, so no two start together.
            ChartLook.CATEGORIES -> (if (i % 2 == 0) i / 2 else n - 1 - i / 2) / (n - 1f)
        }
        val at = List(points) { p ->
            val x = p / (points - 1f)
            val ease = x * x * (3 - 2 * x)
            Offset(fromStart(inset + x * (end - inset)), inset + plot * (1 - (from + (to - from) * ease)))
        }
        val path = Path()
        at.forEachIndexed { p, o -> if (p == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        // Four markers and three kinds of line tell twelve categories apart without their colours.
        val dash = when (if (look == ChartLook.CATEGORIES) i / 4 else 0) {
            0 -> null
            1 -> PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 3.dp.toPx()))
            else -> PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))
        }
        drawPath(path, c, style = Stroke(2.5.dp.toPx(), pathEffect = dash))
        if (look == ChartLook.CATEGORIES) for (o in at) marker(i % 4, o, c)
        labels.draw(this, i, Offset(fromStart(size.width - column * (if (columns == 2 && i % 2 == 0) 1.5f else 0.5f)), at.last().y), ink)
    }
}

/** A circle, square, triangle or diamond centred on [at]. */
private fun DrawScope.marker(shape: Int, at: Offset, colour: Color) {
    val r = 3.5.dp.toPx()
    when (shape) {
        0 -> drawCircle(colour, r, at)
        1 -> drawRect(colour, Offset(at.x - r, at.y - r), Size(r * 2, r * 2))
        else -> {
            val path = Path()
            val tall = r * 1.4f
            path.moveTo(at.x, at.y - tall)
            path.lineTo(at.x + tall, if (shape == 2) at.y + tall else at.y)
            if (shape == 3) path.lineTo(at.x, at.y + tall)
            path.lineTo(at.x - tall, if (shape == 2) at.y + tall else at.y)
            path.close()
            drawPath(path, colour)
        }
    }
}

/** A grid of cells: low to high for ramps, and for categories a pattern that puts different ones side by side. */
private fun DrawScope.heatmap(colours: List<Color>, look: ChartLook, labels: PlaceNumbers) {
    val n = colours.size
    val gap = 1.dp.toPx()
    val w = size.width / HEAT_COLUMNS
    val h = size.height / HEAT_ROWS
    for (r in 0 until HEAT_ROWS) for (c in 0 until HEAT_COLUMNS) {
        val i = if (look == ChartLook.CATEGORIES) (c + 2 * r) % n else HEAT_RANKS[r * HEAT_COLUMNS + c] * n / HEAT_RANKS.size
        val centre = Offset(fromStart((c + 0.5f) * w), (r + 0.5f) * h)
        drawRect(colours[i], Offset(centre.x - w / 2 + gap / 2, centre.y - h / 2 + gap / 2), Size(w - gap, h - gap))
        labels.draw(this, i, centre, contentOn(colours[i]))
    }
}
